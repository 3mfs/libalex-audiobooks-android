package voice.features.audiosilo.settings

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.launch
import voice.core.audiosilo.AudioSiloAccount
import voice.core.audiosilo.AudioSiloConnection
import voice.core.audiosilo.AudioSiloDownloads
import voice.core.audiosilo.AudioSiloLibrariesPreview
import voice.core.audiosilo.AudioSiloLibrary
import voice.core.audiosilo.AudioSiloReachability
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.navigation.Destination
import voice.navigation.Navigator
import voice.navigation.Origin

internal data class AudioSiloSettingsState(
  val connection: AudioSiloConnection,
  val syncing: Boolean,
  val reachability: AudioSiloReachability,
  val libraries: AudioSiloLibrariesPreview?,
  val usedBytes: Long,
  val downloadOverMobileData: Boolean,
)

@SingleIn(AppScope::class)
@Inject
class AudioSiloSettingsViewModel(
  private val account: AudioSiloAccount,
  private val library: AudioSiloLibrary,
  private val downloads: AudioSiloDownloads,
  private val navigator: Navigator,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = MainScope(dispatcherProvider)
  private var loadedLibraries by mutableStateOf<AudioSiloLibrariesPreview?>(null)

  @Composable
  internal fun state(): AudioSiloSettingsState? {
    val connection =
      remember { account.connection }.collectAsState(initial = null).value ?: return null
    val syncing = remember { library.syncing }.collectAsState().value
    val reachability = remember { library.reachability }.collectAsState().value
    val usedBytes = remember { downloads.usedBytes }.collectAsState(initial = 0L).value
    val mobileData = remember {
      downloads.downloadOverMobileData
    }
      .collectAsState(initial = false)
      .value
    androidx.compose.runtime.LaunchedEffect(connection.serverName) {
      loadedLibraries = account.libraries()
    }
    return AudioSiloSettingsState(
      connection = connection,
      syncing = syncing,
      reachability = reachability,
      libraries = loadedLibraries,
      usedBytes = usedBytes,
      downloadOverMobileData = mobileData,
    )
  }

  fun onBack() {
    navigator.goBack()
  }

  fun onRetrySync() {
    library.sync(force = true)
  }

  fun onSignInAgain() {
    navigator.goTo(Destination.AudioSiloLogin(Origin.Default, renew = true))
  }

  fun onToggleLibrary(
    id: Long,
    currentIds: List<Long>,
  ) {
    val next =
      if (id in currentIds) {
        if (currentIds.size <= 1) return
        currentIds - id
      } else {
        currentIds + id
      }
    scope.launch {
      account.setLibraries(next)
    }
  }

  fun onDownloadOverMobileDataChange(enabled: Boolean) {
    scope.launch {
      downloads.setDownloadOverMobileData(enabled)
    }
  }

  fun onRemoveAllDownloads() {
    scope.launch {
      downloads.removeAll()
    }
  }

  fun onSignOut() {
    scope.launch {
      account.signOut()
      navigator.goBack()
    }
  }
}
