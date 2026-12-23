package voice.core.audiosilo.sync

import android.os.SystemClock
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.milliseconds
import kotlin.time.Duration.Companion.seconds
import kotlin.uuid.Uuid
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.collectLatest
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.api.AudioSiloListeningSyncEvent
import voice.core.audiosilo.api.AudioSiloListeningSyncRequest
import voice.core.audiosilo.audioSiloRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.BookId
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.core.playback.playstate.PlayStateManager

private val REPORT_INTERVAL = 30.seconds

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloListeningReporter(
  private val http: AudioSiloHttp,
  private val accountStore: AudioSiloAccountStore,
  private val currentBookStore: CurrentBookStore,
  private val bookRepository: BookRepository,
  private val playStateManager: PlayStateManager,
  private val playerController: PlayerController,
) {

  private val mutex = Mutex()
  private val deviceId = "voice-android"

  fun start(scope: CoroutineScope) {
    scope.launch {
      combine(playStateManager.playStateFlow, currentBookStore.data) { playState, bookId ->
          playState to bookId
        }
        .distinctUntilChanged()
        .collectLatest { (playState, bookId) ->
          if (bookId == null || !bookId.isAudioSilo) return@collectLatest
          if (playState != PlayStateManager.PlayState.Playing(bookId)) return@collectLatest

          var startedAt = Clock.System.now()
          var reportedElapsedMs = SystemClock.elapsedRealtime()
          var fromPosSec = currentPositionSec(bookId)
          try {
            while (true) {
              delay(REPORT_INTERVAL)
              val nowElapsedMs = SystemClock.elapsedRealtime()
              val now = Clock.System.now()
              val toPosSec = currentPositionSec(bookId)
              report(
                bookId = bookId,
                fromPosSec = fromPosSec,
                toPosSec = toPosSec,
                listenedMs = nowElapsedMs - reportedElapsedMs,
                startedAt = startedAt.toString(),
                endedAt = now.toString(),
              )
              startedAt = now
              reportedElapsedMs = nowElapsedMs
              fromPosSec = toPosSec
            }
          } finally {
            withContext(NonCancellable) {
              val listenedMs = SystemClock.elapsedRealtime() - reportedElapsedMs
              delay(500.milliseconds)
              val toPosSec = currentPositionSec(bookId)
              report(
                bookId = bookId,
                fromPosSec = fromPosSec,
                toPosSec = toPosSec,
                listenedMs = listenedMs,
                startedAt = startedAt.toString(),
                endedAt = Clock.System.now().toString(),
              )
            }
          }
        }
    }
  }

  private suspend fun currentPositionSec(bookId: BookId): Double {
    val book = bookRepository.get(bookId) ?: return 0.0
    val live = playerController.livePlaybackState(bookId)
    val overlaid = if (live != null) book.overlay(live) else book
    return overlaid.position / 1000.0
  }

  internal suspend fun report(
    bookId: BookId,
    fromPosSec: Double,
    toPosSec: Double,
    listenedMs: Long,
    startedAt: String,
    endedAt: String,
  ) = mutex.withLock {
    if (listenedMs <= 0L) return@withLock
    val account = accountStore.data.first() ?: return@withLock
    if (account.needsLogin) return@withLock
    val ref = bookId.audioSiloRef ?: return@withLock
    val book = bookRepository.get(bookId) ?: return@withLock
    val event =
      AudioSiloListeningSyncEvent(
        id = Uuid.random().toString(),
        libraryId = ref.libraryId,
        path = ref.relPath,
        fromPos = fromPosSec,
        toPos = toPosSec,
        duration = listenedMs / 1000.0,
        playbackSpeed = book.content.playbackSpeed.toDouble(),
        startedAt = startedAt,
        endedAt = endedAt,
      )
    val request =
      AudioSiloListeningSyncRequest(
        deviceId = deviceId,
        sentAt = endedAt,
        events = listOf(event),
      )
    try {
      val response = http.authenticatedApi(account.serverUrl).syncListening(request)
      if (response.code() == 401) {
        accountStore.updateData { it?.copy(needsLogin = true) }
      }
    } catch (_: IOException) {}
  }
}
