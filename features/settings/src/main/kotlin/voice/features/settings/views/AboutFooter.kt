package voice.features.settings.views

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR
import voice.core.ui.ConfettiState
import voice.core.ui.R as UiR

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun AboutFooter(
  appVersion: String,
  confetti: ConfettiState,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_about_app_version_title),
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.settings_about_app_version_title),
      onClick = onClick,
      leading = { SettingsRowIcon(UiR.drawable.ic_headphones) },
      summary = { Text(appVersion) },
      trailing = {},
    )
  }
}
