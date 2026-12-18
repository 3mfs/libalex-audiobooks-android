@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package voice.features.audiosilo.login

import androidx.activity.compose.BackHandler
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextObfuscationMode
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LoadingIndicator
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedSecureTextField
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.strings.R as StringsR
import voice.core.ui.CenteredContent
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.navigation.Destination
import voice.navigation.NavEntryProvider
import voice.navigation.Origin

@ContributesTo(AppScope::class)
interface AudioSiloLoginGraph {
  val audioSiloLoginViewModelFactory: AudioSiloLoginViewModel.Factory
}

@BindingContainer
@ContributesTo(AppScope::class)
object AudioSiloLoginProvider {

  @Provides
  @IntoSet
  fun audioSiloLoginNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.AudioSiloLogin> { key ->
      NavEntry(key) {
        AudioSiloLoginScreen(origin = key.origin, renew = key.renew)
      }
    }
}

@Composable
fun AudioSiloLoginScreen(
  origin: Origin,
  renew: Boolean,
) {
  val viewModel =
    retain(origin, renew) {
      rootGraphAs<AudioSiloLoginGraph>().audioSiloLoginViewModelFactory.create(origin, renew)
    }
  val step = viewModel.step.value
  BackHandler(onBack = viewModel::onBack)

  Scaffold(
    topBar = {
      TopAppBar(
        title = {},
        navigationIcon = {
          IconButton(onClick = viewModel::onBack) {
            Icon(
              painter = painterResource(UiR.drawable.ic_arrow_back),
              contentDescription = stringResource(StringsR.string.common_action_back),
            )
          }
        },
      )
    },
  ) { padding ->
    CenteredContent(modifier = Modifier.fillMaxSize().padding(padding)) { horizontalPadding ->
      Column(
        modifier =
          Modifier.fillMaxSize()
            .verticalScroll(rememberScrollState())
            .padding(horizontal = horizontalPadding, vertical = 16.dp),
      ) {
        when (step) {
          is AudioSiloLoginStep.Address -> {
            ShapedIcon(
              icon = UiR.drawable.ic_dns,
              shape = MaterialShapes.Cookie4Sided,
              containerColor = MaterialTheme.colorScheme.primaryContainer,
              contentColor = MaterialTheme.colorScheme.onPrimaryContainer,
            )
            Spacer(Modifier.height(16.dp))
            Text(
              text = stringResource(StringsR.string.audiosilo_login_address_title),
              style = MaterialTheme.typography.headlineMediumEmphasized,
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text = stringResource(StringsR.string.audiosilo_login_address_subtitle),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
              value = step.address,
              onValueChange = viewModel::onAddressChange,
              label = { Text(stringResource(StringsR.string.audiobookshelf_login_address_label)) },
              placeholder = {
                Text(stringResource(StringsR.string.audiosilo_login_address_placeholder))
              },
              singleLine = true,
              isError = step.error != null,
              supportingText =
                step.error?.let { err ->
                  {
                    Text(
                      stringResource(
                        when (err) {
                          AudioSiloLoginStep.Address.AddressError.NotFound ->
                            StringsR.string.audiosilo_login_error_not_found
                          AudioSiloLoginStep.Address.AddressError.CertificateNotTrusted ->
                            StringsR.string.audiosilo_login_error_certificate
                        },
                      ),
                    )
                  }
                },
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Uri,
                  imeAction = ImeAction.Done,
                ),
              keyboardActions = KeyboardActions(onDone = { viewModel.onAddressContinue() }),
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            Button(
              onClick = viewModel::onAddressContinue,
              enabled = !step.checking && step.address.isNotBlank(),
              shapes = ButtonDefaults.shapes(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (step.checking) {
                LoadingIndicator(Modifier.size(ButtonDefaults.IconSize))
              } else {
                Text(stringResource(StringsR.string.audiobookshelf_login_address_action))
              }
            }
          }
          is AudioSiloLoginStep.Credentials -> {
            var showPassword by remember { mutableStateOf(false) }
            val passwordState = rememberTextFieldState(step.password)
            LaunchedEffect(passwordState) {
              snapshotFlow { passwordState.text.toString() }
                .collect { viewModel.onPasswordChange(it) }
            }
            Text(
              text = stringResource(StringsR.string.audiobookshelf_login_credentials_title),
              style = MaterialTheme.typography.headlineMediumEmphasized,
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                stringResource(
                  StringsR.string.audiobookshelf_login_credentials_subtitle,
                  step.server.url,
                ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(24.dp))
            OutlinedTextField(
              value = step.username,
              onValueChange = viewModel::onUsernameChange,
              label = { Text(stringResource(StringsR.string.audiobookshelf_login_username)) },
              singleLine = true,
              keyboardOptions = KeyboardOptions(imeAction = ImeAction.Next),
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(12.dp))
            OutlinedSecureTextField(
              state = passwordState,
              label = { Text(stringResource(StringsR.string.audiobookshelf_login_password)) },
              textObfuscationMode =
                if (showPassword) {
                  TextObfuscationMode.Visible
                } else {
                  TextObfuscationMode.RevealLastTyped
                },
              trailingIcon = {
                IconButton(onClick = { showPassword = !showPassword }) {
                  Icon(
                    painter =
                      painterResource(
                        if (showPassword) UiR.drawable.ic_visibility_off
                        else UiR.drawable.ic_visibility,
                      ),
                    contentDescription =
                      stringResource(
                        if (showPassword) {
                          StringsR.string.audiobookshelf_login_password_hide
                        } else {
                          StringsR.string.audiobookshelf_login_password_show
                        },
                      ),
                  )
                }
              },
              isError = step.error != null,
              supportingText =
                step.error?.let { err ->
                  {
                    Text(
                      stringResource(
                        when (err) {
                          AudioSiloLoginStep.Credentials.CredentialsError.WrongCredentials ->
                            StringsR.string.audiobookshelf_login_error_credentials
                          AudioSiloLoginStep.Credentials.CredentialsError.Unreachable ->
                            StringsR.string.audiobookshelf_login_error_unreachable
                          AudioSiloLoginStep.Credentials.CredentialsError.Failed ->
                            StringsR.string.audiobookshelf_login_error_failed
                        },
                      ),
                    )
                  }
                },
              keyboardOptions =
                KeyboardOptions(
                  keyboardType = KeyboardType.Password,
                  imeAction = ImeAction.Done,
                ),
              onKeyboardAction = { viewModel.onSignIn() },
              shape = MaterialTheme.shapes.large,
              modifier = Modifier.fillMaxWidth(),
            )
            Spacer(Modifier.height(24.dp))
            Button(
              onClick = viewModel::onSignIn,
              enabled = !step.signingIn && step.username.isNotBlank() && step.password.isNotEmpty(),
              shapes = ButtonDefaults.shapes(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (step.signingIn) {
                LoadingIndicator(Modifier.size(ButtonDefaults.IconSize))
              } else {
                Text(stringResource(StringsR.string.audiobookshelf_login_credentials_action))
              }
            }
          }
          is AudioSiloLoginStep.Libraries -> {
            val libs = step.preview?.libraries.orEmpty()
            Text(
              text = stringResource(StringsR.string.audiobookshelf_settings_libraries),
              style = MaterialTheme.typography.headlineMediumEmphasized,
            )
            Spacer(Modifier.height(8.dp))
            Text(
              text =
                stringResource(
                  if (libs.isEmpty()) {
                    StringsR.string.audiosilo_login_libraries_none
                  } else {
                    StringsR.string.audiosilo_login_libraries_subtitle
                  },
                ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Spacer(Modifier.height(16.dp))
            FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
              libs.forEach { lib ->
                FilterChip(
                  selected = lib.id in step.selectedIds,
                  onClick = { viewModel.onLibraryToggle(lib.id) },
                  label = { Text(lib.name) },
                )
              }
            }
            Spacer(Modifier.height(24.dp))
            Button(
              onClick = viewModel::onConnect,
              enabled = !step.connecting && step.selectedIds.isNotEmpty(),
              shapes = ButtonDefaults.shapes(),
              modifier = Modifier.fillMaxWidth(),
            ) {
              if (step.connecting) {
                LoadingIndicator(Modifier.size(ButtonDefaults.IconSize))
              } else {
                Text(stringResource(StringsR.string.audiobookshelf_login_libraries_action))
              }
            }
          }
        }
      }
    }
  }
}
