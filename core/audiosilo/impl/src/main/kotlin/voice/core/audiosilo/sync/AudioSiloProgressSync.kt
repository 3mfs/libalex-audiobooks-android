package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import kotlin.math.abs
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.HttpException
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloSyncedProgress
import voice.core.audiosilo.account.AudioSiloSyncedProgressStore
import voice.core.audiosilo.api.AudioSiloProgress
import voice.core.audiosilo.api.AudioSiloProgressPutRequest
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookRepository
import voice.core.logging.api.Logger
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.core.playback.playstate.PlayStateManager

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloProgressSync(
  private val http: AudioSiloHttp,
  private val bookRepository: BookRepository,
  private val syncedProgressStore: AudioSiloSyncedProgressStore,
  private val playStateManager: PlayStateManager,
  private val playerController: PlayerController,
) {

  private val mutex = Mutex()

  suspend fun syncAll(
    account: AudioSiloAccountData,
    serverProgress: List<AudioSiloProgress>,
  ) = mutex.withLock {
    val byBookId = serverProgress.associateBy { audioSiloBookId(it.libraryId, it.path).value }
    val syncedMap = syncedProgressStore.data.first()
    val updatedSynced = syncedMap.toMutableMap()
    val books = bookRepository.all().filter { it.id.isAudioSilo }
    for (stale in books) {
      val book = bookRepository.get(stale.id) ?: continue
      val ref = book.id.audioSiloRef ?: continue
      val remote = byBookId[book.id.value]
      val synced = syncedMap[book.id.value]
      val localWithOverlay =
        playerController.livePlaybackStateFlow(book.id).first()?.let(book::overlay) ?: book
      val localPosMs = localWithOverlay.position
      val localUpdatedMs = localWithOverlay.content.lastPlayedAt.toEpochMilliseconds()
      val remoteUpdatedMs =
        remote?.updatedAt?.let {
          runCatching { Instant.parse(it).toEpochMilliseconds() }.getOrNull()
        } ?: 0L
      val remotePosMs = ((remote?.position ?: 0.0) * 1000.0).toLong().coerceAtLeast(0L)

      val localChanged = synced == null || abs(localPosMs - synced.positionMs) > 2_000L
      val remoteNewer =
        remote != null &&
          remoteUpdatedMs > localUpdatedMs &&
          remoteUpdatedMs > (synced?.updatedAtEpochMs ?: 0L)

      if (remoteNewer && !localChanged) {
        applyRemotePosition(book, remotePosMs, remote.finished, remoteUpdatedMs)
        updatedSynced[book.id.value] =
          AudioSiloSyncedProgress(remotePosMs, remote.finished, remoteUpdatedMs)
      } else if (localPosMs > 0L && (remote == null || localUpdatedMs >= remoteUpdatedMs)) {
        val sent = putProgress(account, ref.libraryId, ref.relPath, localWithOverlay)
        if (sent) {
          updatedSynced[book.id.value] =
            AudioSiloSyncedProgress(
              positionMs = localPosMs,
              finished = localWithOverlay.position >= localWithOverlay.duration - 1000L,
              updatedAtEpochMs = localUpdatedMs,
            )
        }
      }
    }
    syncedProgressStore.updateData { updatedSynced }
  }

  suspend fun push(
    account: AudioSiloAccountData,
    bookId: BookId,
  ): Boolean = mutex.withLock {
    if (!bookId.isAudioSilo) return@withLock true
    val ref = bookId.audioSiloRef ?: return@withLock true
    val book = bookRepository.get(bookId) ?: return@withLock true
    if (playStateManager.playState == PlayStateManager.PlayState.Playing(bookId)) {
      // still playing; push current overlay position
    }
    val withOverlay =
      playerController.livePlaybackStateFlow(bookId).first()?.let(book::overlay) ?: book
    val ok = putProgress(account, ref.libraryId, ref.relPath, withOverlay)
    if (ok) {
      syncedProgressStore.updateData {
        it +
          (bookId.value to
            AudioSiloSyncedProgress(
              positionMs = withOverlay.position,
              finished = withOverlay.position >= withOverlay.duration - 1000L,
              updatedAtEpochMs = withOverlay.content.lastPlayedAt.toEpochMilliseconds(),
            ))
      }
    }
    ok
  }

  private suspend fun putProgress(
    account: AudioSiloAccountData,
    libraryId: Long,
    relPath: String,
    book: Book,
  ): Boolean {
    return try {
      val response =
        http
          .authenticatedApi(account.serverUrl)
          .putProgress(
            libraryId = libraryId,
            path = relPath,
            body =
              AudioSiloProgressPutRequest(
                position = book.position / 1000.0,
                duration = book.duration / 1000.0,
                finished =
                  book.content.markedCompletedAt != null || book.position >= book.duration - 1000L,
                playbackSpeed = book.content.playbackSpeed.toDouble(),
                updatedAt =
                  Instant.fromEpochMilliseconds(book.content.lastPlayedAt.toEpochMilliseconds())
                    .toString(),
              ),
          )
      response.isSuccessful
    } catch (_: IOException) {
      false
    } catch (e: HttpException) {
      Logger.w(e, "AudioSilo progress push failed: HTTP ${e.code()}")
      false
    }
  }

  private suspend fun applyRemotePosition(
    book: Book,
    positionMs: Long,
    finished: Boolean,
    updatedAtMs: Long,
  ) {
    var remaining = positionMs.coerceIn(0L, book.duration)
    var targetChapter = book.chapters.first()
    for (chapter in book.chapters) {
      if (remaining < chapter.duration || chapter == book.chapters.last()) {
        targetChapter = chapter
        remaining = remaining.coerceAtMost(chapter.duration)
        break
      }
      remaining -= chapter.duration
    }
    bookRepository.updateBook(book.id) { content ->
      content.copy(
        currentChapter = targetChapter.id,
        positionInChapter = remaining,
        lastPlayedAt = Instant.fromEpochMilliseconds(updatedAtMs),
        markedCompletedAt = if (finished) Instant.fromEpochMilliseconds(updatedAtMs) else null,
      )
    }
  }
}
