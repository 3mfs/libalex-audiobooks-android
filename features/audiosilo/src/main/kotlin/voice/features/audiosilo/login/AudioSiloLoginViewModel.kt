package voice.features.audiosilo.login

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import kotlinx.coroutines.launch
import voice.core.audiosilo.AudioSiloLibrariesPreview
import voice.core.audiosilo.AudioSiloLogin
import voice.core.audiosilo.AudioSiloLoginResult
import voice.core.audiosilo.AudioSiloServer
import voice.core.audiosilo.FindAudioSiloResult
import voice.core.audiosilo.PendingAudioSiloLogin
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.navigation.Destination
import voice.navigation.Navigator
import voice.navigation.Origin

internal sealed interface AudioSiloLoginStep {
  data class Address(
    val address: String = "",
    val checking: Boolean = false,
    val error: AddressError? = null,
  ) : AudioSiloLoginStep {
    enum class AddressError {
      NotFound,
      CertificateNotTrusted,
    }
  }

  data class Credentials(
    val server: AudioSiloServer,
    val username: String = "",
    val password: String = "",
    val signingIn: Boolean = false,
    val error: CredentialsError? = null,
  ) : AudioSiloLoginStep {
    enum class CredentialsError {
      WrongCredentials,
      Unreachable,
      Failed,
    }
  }

  data class Libraries(
    val pending: PendingAudioSiloLogin,
    val preview: AudioSiloLibrariesPreview?,
    val selectedIds: Set<Long> = emptySet(),
    val connecting: Boolean = false,
  ) : AudioSiloLoginStep
}

@AssistedInject
class AudioSiloLoginViewModel(
  private val login: AudioSiloLogin,
  private val navigator: Navigator,
  dispatcherProvider: DispatcherProvider,
  @Assisted private val origin: Origin,
  @Assisted private val renew: Boolean,
) {

  private val scope = MainScope(dispatcherProvider)
  private val _step = mutableStateOf<AudioSiloLoginStep>(AudioSiloLoginStep.Address())
  internal val step: State<AudioSiloLoginStep>
    get() = _step

  fun onBack() {
    when (val current = _step.value) {
      is AudioSiloLoginStep.Address -> navigator.goBack()
      is AudioSiloLoginStep.Credentials ->
        _step.value = AudioSiloLoginStep.Address(address = current.server.url)
      is AudioSiloLoginStep.Libraries -> navigator.goBack()
    }
  }

  fun onAddressChange(address: String) {
    val current = _step.value as? AudioSiloLoginStep.Address ?: return
    _step.value = current.copy(address = address, error = null)
  }

  fun onAddressContinue() {
    val current = _step.value as? AudioSiloLoginStep.Address ?: return
    if (current.checking || current.address.isBlank()) return
    _step.value = current.copy(checking = true, error = null)
    scope.launch {
      when (val result = login.findServer(current.address)) {
        is FindAudioSiloResult.Found -> {
          _step.value = AudioSiloLoginStep.Credentials(server = result.server)
        }
        FindAudioSiloResult.NotFound -> {
          _step.value =
            current.copy(
              checking = false,
              error = AudioSiloLoginStep.Address.AddressError.NotFound,
            )
        }
        FindAudioSiloResult.CertificateNotTrusted -> {
          _step.value =
            current.copy(
              checking = false,
              error = AudioSiloLoginStep.Address.AddressError.CertificateNotTrusted,
            )
        }
      }
    }
  }

  fun onUsernameChange(username: String) {
    val current = _step.value as? AudioSiloLoginStep.Credentials ?: return
    _step.value = current.copy(username = username, error = null)
  }

  fun onPasswordChange(password: String) {
    val current = _step.value as? AudioSiloLoginStep.Credentials ?: return
    _step.value = current.copy(password = password, error = null)
  }

  fun onSignIn() {
    val current = _step.value as? AudioSiloLoginStep.Credentials ?: return
    if (current.signingIn || current.username.isBlank() || current.password.isEmpty()) return
    _step.value = current.copy(signingIn = true, error = null)
    scope.launch {
      when (val result = login.login(current.server, current.username, current.password)) {
        is AudioSiloLoginResult.Success -> {
          if (renew && login.renewLogin(result.login)) {
            navigator.goBack()
            return@launch
          }
          val preview = login.preview(result.login)
          val selected = preview?.libraries?.mapTo(mutableSetOf()) { it.id }.orEmpty()
          _step.value =
            AudioSiloLoginStep.Libraries(
              pending = result.login,
              preview = preview,
              selectedIds = selected,
            )
        }
        AudioSiloLoginResult.WrongCredentials -> {
          _step.value =
            current.copy(
              signingIn = false,
              error = AudioSiloLoginStep.Credentials.CredentialsError.WrongCredentials,
            )
        }
        AudioSiloLoginResult.Unreachable -> {
          _step.value =
            current.copy(
              signingIn = false,
              error = AudioSiloLoginStep.Credentials.CredentialsError.Unreachable,
            )
        }
        AudioSiloLoginResult.Failed -> {
          _step.value =
            current.copy(
              signingIn = false,
              error = AudioSiloLoginStep.Credentials.CredentialsError.Failed,
            )
        }
      }
    }
  }

  fun onLibraryToggle(id: Long) {
    val current = _step.value as? AudioSiloLoginStep.Libraries ?: return
    val next =
      if (id in current.selectedIds) {
        current.selectedIds - id
      } else {
        current.selectedIds + id
      }
    _step.value = current.copy(selectedIds = next)
  }

  fun onConnect() {
    val current = _step.value as? AudioSiloLoginStep.Libraries ?: return
    if (current.connecting || current.selectedIds.isEmpty()) return
    _step.value = current.copy(connecting = true)
    scope.launch {
      login.connect(current.pending, current.selectedIds.toList())
      when (origin) {
        Origin.Default -> navigator.setRoot(Destination.BookOverview)
        Origin.Onboarding -> navigator.goTo(Destination.OnboardingCompletion)
      }
    }
  }

  @AssistedFactory
  interface Factory {
    fun create(
      origin: Origin,
      renew: Boolean,
    ): AudioSiloLoginViewModel
  }
}
