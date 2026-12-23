package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import java.time.ZoneId
import kotlin.time.Clock
import kotlin.time.Instant
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloSyncedHistoryStore
import voice.core.audiosilo.api.AudioSiloApi
import voice.core.audiosilo.api.AudioSiloHistoryEntry
import voice.core.audiosilo.api.AudioSiloListeningSyncEvent
import voice.core.audiosilo.api.AudioSiloListeningSyncRequest
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.ListeningSession
import voice.core.data.isAudioSilo
import voice.core.data.repo.ListeningStatsRepo

private const val OVERLAP_TOLERANCE_MS = 5_000L
private const val MAX_SYNC_BATCH = 200

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloHistorySync(
  private val http: AudioSiloHttp,
  private val listeningStatsRepo: ListeningStatsRepo,
  private val syncedHistoryStore: AudioSiloSyncedHistoryStore,
) {

  private val mutex = Mutex()

  suspend fun sync(account: AudioSiloAccountData) = mutex.withLock {
    val api = http.authenticatedApi(account.serverUrl)
    val state = syncedHistoryStore.data.first()
    val localSessions = listeningStatsRepo.sessions().first()

    val newLastPushed = pushUnsynced(api, localSessions, state.lastPushedEndedAtMillis)
    val updatedImportedIds = pullRemote(api, localSessions, state.importedServerIds)

    syncedHistoryStore.updateData { current ->
      current.copy(
        lastPushedEndedAtMillis = maxOf(current.lastPushedEndedAtMillis, newLastPushed),
        importedServerIds = current.importedServerIds + updatedImportedIds,
      )
    }
  }

  private suspend fun pushUnsynced(
    api: AudioSiloApi,
    localSessions: List<ListeningSession>,
    lastPushedEndedAtMillis: Long,
  ): Long {
    val unsynced =
      localSessions
        .filter {
          it.bookId.isAudioSilo &&
            it.endedAtMillis > lastPushedEndedAtMillis &&
            it.listenedMillis > 0L
        }
        .sortedBy { it.endedAtMillis }
    if (unsynced.isEmpty()) return lastPushedEndedAtMillis

    var maxPushed = lastPushedEndedAtMillis
    for (batch in unsynced.chunked(MAX_SYNC_BATCH)) {
      val events =
        batch.mapNotNull { session ->
          val ref = session.bookId.audioSiloRef ?: return@mapNotNull null
          val speed =
            if (session.listenedMillis > 0L && session.audioMillis > 0L) {
              (session.audioMillis.toDouble() / session.listenedMillis).coerceIn(0.5, 4.0)
            } else {
              1.0
            }
          AudioSiloListeningSyncEvent(
            id = "session-${session.id}-${session.startedAtMillis}",
            libraryId = ref.libraryId,
            path = ref.relPath,
            fromPos = 0.0,
            toPos = session.audioMillis / 1000.0,
            duration = session.listenedMillis / 1000.0,
            playbackSpeed = speed,
            startedAt = Instant.fromEpochMilliseconds(session.startedAtMillis).toString(),
            endedAt = Instant.fromEpochMilliseconds(session.endedAtMillis).toString(),
          )
        }
      if (events.isEmpty()) continue
      val request =
        AudioSiloListeningSyncRequest(
          deviceId = "voice-android",
          sentAt = Clock.System.now().toString(),
          events = events,
        )
      try {
        if (api.syncListening(request).isSuccessful) {
          maxPushed = maxOf(maxPushed, batch.maxOf { it.endedAtMillis })
        } else {
          break
        }
      } catch (_: IOException) {
        break
      }
    }
    return maxPushed
  }

  private suspend fun pullRemote(
    api: AudioSiloApi,
    localSessions: List<ListeningSession>,
    importedIds: Set<Long>,
  ): Set<Long> {
    val entries =
      try {
        fetchAllHistory(api)
      } catch (_: IOException) {
        return emptySet()
      }
    val newlyImported = mutableSetOf<Long>()
    val byBook = localSessions.groupBy { it.bookId }
    val zone = ZoneId.systemDefault()

    for (entry in entries) {
      if (entry.id in importedIds) continue
      val startedAt = runCatching { Instant.parse(entry.startedAt) }.getOrNull() ?: continue
      val endedAt = runCatching { Instant.parse(entry.endedAt) }.getOrNull() ?: continue
      val startMs = startedAt.toEpochMilliseconds()
      val endMs = endedAt.toEpochMilliseconds()
      if (endMs <= startMs) {
        newlyImported += entry.id
        continue
      }
      val bookId = audioSiloBookId(entry.libraryId, entry.path)
      val overlapsLocal =
        byBook[bookId].orEmpty().any { local ->
          local.startedAtMillis <= endMs + OVERLAP_TOLERANCE_MS &&
            local.endedAtMillis >= startMs - OVERLAP_TOLERANCE_MS
        }
      if (!overlapsLocal) {
        val offsetSeconds =
          zone.rules.getOffset(java.time.Instant.ofEpochMilli(startMs)).totalSeconds
        val audioMs = ((entry.toPos - entry.fromPos) * 1000.0).toLong().coerceAtLeast(0L)
        val _ =
          listeningStatsRepo.save(
            ListeningSession(
              bookId = bookId,
              startedAtMillis = startMs,
              endedAtMillis = endMs,
              listenedMillis = endMs - startMs,
              audioMillis = audioMs,
              utcOffsetSeconds = offsetSeconds,
              reachedEnd = false,
            ),
          )
      }
      newlyImported += entry.id
    }
    return newlyImported
  }

  private suspend fun fetchAllHistory(api: AudioSiloApi): List<AudioSiloHistoryEntry> {
    val result = mutableListOf<AudioSiloHistoryEntry>()
    var cursor: String? = null
    do {
      val page = api.allHistory(limit = 200, cursor = cursor)
      result.addAll(page.history)
      cursor = page.nextCursor?.takeIf { it.isNotEmpty() }
    } while (cursor != null)
    return result
  }
}
