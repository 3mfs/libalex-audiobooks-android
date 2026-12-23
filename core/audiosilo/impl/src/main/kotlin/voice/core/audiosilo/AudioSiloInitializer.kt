package voice.core.audiosilo

import android.app.Application
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filterNotNull
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.sync.AudioSiloListeningReporter
import voice.core.audiosilo.sync.AudioSiloProgressSync
import voice.core.audiosilo.sync.AudioSiloSync
import voice.core.common.DispatcherProvider
import voice.core.data.BookId
import voice.core.data.isAudioSilo
import voice.core.initializer.AppInitializer
import voice.core.playback.playstate.PlayStateManager

@ContributesIntoSet(AppScope::class)
@Inject
class AudioSiloInitializer
internal constructor(
  private val accountStore: AudioSiloAccountStore,
  private val sync: AudioSiloSync,
  private val progressSync: AudioSiloProgressSync,
  private val listeningReporter: AudioSiloListeningReporter,
  private val playStateManager: PlayStateManager,
  dispatcherProvider: DispatcherProvider,
) : AppInitializer {

  private val scope = CoroutineScope(dispatcherProvider.io)
  private var lastPlayingBook: BookId? = null

  override fun onAppStart(application: Application) {
    listeningReporter.start(scope)
    scope.launch {
      accountStore.data.filterNotNull().distinctUntilChanged().collect {
        sync.sync()
      }
    }
    scope.launch {
      playStateManager.playStateFlow.collect { state ->
        when (state) {
          is PlayStateManager.PlayState.Playing -> {
            lastPlayingBook = state.bookId.takeIf { it.isAudioSilo }
          }
          PlayStateManager.PlayState.Paused -> {
            val bookId = lastPlayingBook ?: return@collect
            lastPlayingBook = null
            val account = accountStore.data.first() ?: return@collect
            if (!account.needsLogin) {
              val _ = progressSync.push(account, bookId)
            }
          }
        }
      }
    }
  }
}
