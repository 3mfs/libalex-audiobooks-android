package voice.features.settings.views

import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR

@Composable
internal fun HelpSection(
  showAnalytics: Boolean,
  analyticsEnabled: Boolean,
  onFaqClick: () -> Unit,
  onGetHelpClick: () -> Unit,
  onReportClick: () -> Unit,
  onSuggestClick: () -> Unit,
  onAnalyticsToggle: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.settings_support_title),
    containerColor = MaterialTheme.colorScheme.background,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.settings_support_faq_title),
      onClick = onFaqClick,
      leading = { SettingsRowIcon(UiR.drawable.ic_help) },
    )
    IslandRow(
      title = stringResource(StringsR.string.settings_support_get_support_title),
      onClick = onGetHelpClick,
      leading = { SettingsRowIcon(UiR.drawable.ic_forum) },
    )
    IslandRow(
      title = stringResource(StringsR.string.settings_support_report_issue_title),
      onClick = onReportClick,
      leading = { SettingsRowIcon(UiR.drawable.ic_bug_report) },
    )
    IslandRow(
      title = stringResource(StringsR.string.settings_support_suggest_idea_title),
      onClick = onSuggestClick,
      leading = { SettingsRowIcon(UiR.drawable.ic_lightbulb) },
    )
    if (showAnalytics) {
      IslandSwitchRow(
        title = stringResource(StringsR.string.settings_analytics_consent_title),
        checked = analyticsEnabled,
        onCheckedChange = { onAnalyticsToggle() },
        leading = { SettingsRowIcon(UiR.drawable.ic_analytics) },
        summary = {
          Text(stringResource(StringsR.string.settings_analytics_consent_description))
        },
      )
    }
  }
}
