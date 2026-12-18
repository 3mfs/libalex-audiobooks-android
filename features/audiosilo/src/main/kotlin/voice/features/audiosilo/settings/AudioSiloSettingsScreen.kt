@file:OptIn(ExperimentalMaterial3Api::class, ExperimentalMaterial3ExpressiveApi::class)

package voice.features.audiosilo.settings

import android.text.format.Formatter
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.FlowRow
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.toggleable
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.ExperimentalMaterial3Api
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FilterChip
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ModalBottomSheet
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Scaffold
import androidx.compose.material3.SheetValue.Expanded
import androidx.compose.material3.SheetValue.Hidden
import androidx.compose.material3.Surface
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.material3.TopAppBar
import androidx.compose.material3.rememberBottomSheetState
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.retain.retain
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.audiosilo.AudioSiloReachability
import voice.core.common.rootGraphAs
import voice.core.strings.R as StringsR
import voice.core.ui.CenteredContent
import voice.core.ui.R as UiR
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@ContributesTo(AppScope::class)
interface AudioSiloSettingsGraph {
  val audioSiloSettingsViewModel: AudioSiloSettingsViewModel
}

@BindingContainer
@ContributesTo(AppScope::class)
object AudioSiloSettingsProvider {

  @Provides
  @IntoSet
  fun audioSiloSettingsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.AudioSiloSettings> { key ->
      NavEntry(key) {
        AudioSiloSettingsScreen()
      }
    }
}

@Composable
fun AudioSiloSettingsScreen() {
  val viewModel = retain { rootGraphAs<AudioSiloSettingsGraph>().audioSiloSettingsViewModel }
  val state = viewModel.state() ?: return
  var showSignOutSheet by remember { mutableStateOf(false) }
  val context = LocalContext.current

  Scaffold(
    topBar = {
      TopAppBar(
        title = { Text(stringResource(StringsR.string.audiosilo_title)) },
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
            .padding(horizontal = horizontalPadding, vertical = 12.dp),
        verticalArrangement = Arrangement.spacedBy(16.dp),
      ) {
        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Text(
              text = state.connection.serverName,
              style = MaterialTheme.typography.titleLargeEmphasized,
            )
            Text(
              text =
                stringResource(
                  StringsR.string.audiobookshelf_settings_signed_in_as,
                  state.connection.username,
                ),
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            val statusText =
              when {
                state.connection.needsLogin ->
                  stringResource(StringsR.string.audiobookshelf_status_needs_login)
                state.syncing -> stringResource(StringsR.string.audiobookshelf_status_syncing)
                state.reachability == AudioSiloReachability.Unreachable ->
                  stringResource(StringsR.string.audiobookshelf_status_offline)
                else -> stringResource(StringsR.string.audiobookshelf_status_connected)
              }
            Text(
              text = statusText,
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.primary,
            )
            if (state.connection.needsLogin) {
              Button(onClick = viewModel::onSignInAgain, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(StringsR.string.audiobookshelf_settings_sign_in_again))
              }
            } else if (!state.syncing) {
              OutlinedButton(onClick = viewModel::onRetrySync, shapes = ButtonDefaults.shapes()) {
                Text(stringResource(StringsR.string.audiobookshelf_settings_try_again))
              }
            }
          }
        }

        val libs = state.libraries?.libraries.orEmpty()
        if (libs.isNotEmpty()) {
          Surface(
            shape = MaterialTheme.shapes.extraLarge,
            color = MaterialTheme.colorScheme.surfaceContainer,
            modifier = Modifier.fillMaxWidth(),
          ) {
            Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
              Text(
                text = stringResource(StringsR.string.audiobookshelf_settings_libraries),
                style = MaterialTheme.typography.titleMediumEmphasized,
              )
              FlowRow(horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                libs.forEach { lib ->
                  FilterChip(
                    selected = lib.id in state.connection.libraryIds,
                    onClick = { viewModel.onToggleLibrary(lib.id, state.connection.libraryIds) },
                    label = { Text(lib.name) },
                  )
                }
              }
            }
          }
        }

        Surface(
          shape = MaterialTheme.shapes.extraLarge,
          color = MaterialTheme.colorScheme.surfaceContainer,
          modifier = Modifier.fillMaxWidth(),
        ) {
          Column(Modifier.padding(20.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Text(
              text = stringResource(StringsR.string.audiobookshelf_settings_downloads),
              style = MaterialTheme.typography.titleMediumEmphasized,
            )
            Text(
              text =
                if (state.usedBytes == 0L) {
                  stringResource(StringsR.string.audiobookshelf_settings_downloads_none)
                } else {
                  stringResource(
                    StringsR.string.audiobookshelf_settings_downloads_used,
                    Formatter.formatShortFileSize(context, state.usedBytes),
                  )
                },
              style = MaterialTheme.typography.bodyMedium,
              color = MaterialTheme.colorScheme.onSurfaceVariant,
            )
            Row(
              modifier =
                Modifier.fillMaxWidth()
                  .toggleable(
                    value = state.downloadOverMobileData,
                    role = Role.Switch,
                    onValueChange = viewModel::onDownloadOverMobileDataChange,
                  ),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              Column(Modifier.weight(1F)) {
                Text(
                  text = stringResource(StringsR.string.audiobookshelf_settings_mobile_data),
                  style = MaterialTheme.typography.bodyLarge,
                )
                if (!state.downloadOverMobileData) {
                  Text(
                    text =
                      stringResource(StringsR.string.audiobookshelf_settings_mobile_data_summary),
                    style = MaterialTheme.typography.bodySmall,
                    color = MaterialTheme.colorScheme.onSurfaceVariant,
                  )
                }
              }
              Switch(checked = state.downloadOverMobileData, onCheckedChange = null)
            }
            if (state.usedBytes > 0L) {
              OutlinedButton(
                onClick = viewModel::onRemoveAllDownloads,
                shapes = ButtonDefaults.shapes(),
              ) {
                Text(stringResource(StringsR.string.audiobookshelf_settings_downloads_remove))
              }
            }
          }
        }

        OutlinedButton(
          onClick = { showSignOutSheet = true },
          shapes = ButtonDefaults.shapes(),
          modifier = Modifier.fillMaxWidth(),
        ) {
          Text(
            text = stringResource(StringsR.string.audiobookshelf_settings_sign_out),
            color = MaterialTheme.colorScheme.error,
          )
        }
      }
    }
  }

  if (showSignOutSheet) {
    ModalBottomSheet(
      onDismissRequest = { showSignOutSheet = false },
      sheetState =
        rememberBottomSheetState(initialValue = Hidden, enabledValues = setOf(Hidden, Expanded)),
    ) {
      Column(
        modifier =
          Modifier.fillMaxWidth()
            .navigationBarsPadding()
            .padding(horizontal = 24.dp)
            .padding(bottom = 24.dp),
      ) {
        Text(
          text =
            stringResource(StringsR.string.audiosilo_sign_out_title, state.connection.serverName),
          style = MaterialTheme.typography.headlineSmallEmphasized,
        )
        Spacer(Modifier.height(8.dp))
        Text(
          text = stringResource(StringsR.string.audiosilo_sign_out_message),
          style = MaterialTheme.typography.bodyMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Spacer(Modifier.height(16.dp))
        Row(modifier = Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
          TextButton(onClick = { showSignOutSheet = false }) {
            Text(stringResource(StringsR.string.common_dialog_cancel))
          }
          Spacer(Modifier.width(8.dp))
          Button(
            onClick = {
              showSignOutSheet = false
              viewModel.onSignOut()
            },
            colors =
              ButtonDefaults.buttonColors(
                containerColor = MaterialTheme.colorScheme.error,
                contentColor = MaterialTheme.colorScheme.onError,
              ),
            shapes = ButtonDefaults.shapes(),
          ) {
            Text(stringResource(StringsR.string.audiobookshelf_settings_sign_out))
          }
        }
      }
    }
  }
}
