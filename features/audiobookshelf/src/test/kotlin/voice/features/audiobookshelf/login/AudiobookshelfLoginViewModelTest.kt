package voice.features.audiobookshelf.login

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertFalse
import kotlin.test.assertTrue
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.runCurrent
import kotlinx.coroutines.test.runTest
import voice.core.audiobookshelf.AudiobookshelfServer
import voice.core.audiobookshelf.FindServerResult
import voice.core.audiobookshelf.LoginResult
import voice.core.audiobookshelf.ServerLogin
import voice.core.common.DispatcherProvider
import voice.navigation.Origin

class AudiobookshelfLoginViewModelTest {
  private val serverLogin = mockk<ServerLogin>()

  @Test
  fun `http sign in waits for confirmation and cancel does not send credentials`() = runTest {
    val viewModel = viewModel("http://server/")
    viewModel.onLogin()
    assertTrue((viewModel.state as AudiobookshelfLoginViewState.Credentials).showInsecureWarning)
    coVerify(exactly = 0) { serverLogin.login(any(), any(), any()) }

    viewModel.onInsecureLoginCancel()
    assertFalse((viewModel.state as AudiobookshelfLoginViewState.Credentials).showInsecureWarning)
    viewModel.onInsecureLoginConfirm()
    runCurrent()
    coVerify(exactly = 0) { serverLogin.login(any(), any(), any()) }

    viewModel.onLogin()
    viewModel.onInsecureLoginConfirm()
    runCurrent()
    coVerify(exactly = 1) { serverLogin.login(any(), "listener", "password") }
  }

  @Test
  fun `https sign in does not show a warning`() = runTest {
    val viewModel = viewModel("https://server/")
    viewModel.onLogin()
    runCurrent()
    assertFalse((viewModel.state as AudiobookshelfLoginViewState.Credentials).showInsecureWarning)
    coVerify(exactly = 1) { serverLogin.login(any(), "listener", "password") }
  }

  private suspend fun TestScope.viewModel(url: String): AudiobookshelfLoginViewModel {
    val server = AudiobookshelfServer(url = url, version = "2.26.0", passwordLogin = true)
    coEvery { serverLogin.findServer(any()) } returns FindServerResult.Found(server)
    coEvery { serverLogin.login(any(), any(), any()) } returns LoginResult.WrongCredentials
    val viewModel = AudiobookshelfLoginViewModel(
      serverLogin = serverLogin,
      serverAccount = mockk(),
      navigator = mockk(relaxUnitFun = true),
      dispatcherProvider = DispatcherProvider(coroutineContext, coroutineContext, coroutineContext),
      origin = Origin.Default,
      renew = false,
    )
    viewModel.onAddressChange("server")
    viewModel.onFindServer()
    runCurrent()
    viewModel.onUsernameChange("listener")
    viewModel.onPasswordChange("password")
    return viewModel
  }
}
