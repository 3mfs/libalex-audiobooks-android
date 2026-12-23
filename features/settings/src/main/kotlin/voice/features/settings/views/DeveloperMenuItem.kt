package voice.features.settings.views

import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import voice.core.ui.R as UiR

@Composable
internal fun DeveloperMenuItem(
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  IslandRow(
    modifier = modifier,
    title = "Developer Menu",
    onClick = onClick,
    leading = { SettingsRowIcon(UiR.drawable.ic_laptop_mac) },
  )
}
