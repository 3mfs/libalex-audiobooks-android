package voice.features.settings.views

import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.MaterialShapes
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.pluralStringResource
import androidx.compose.ui.res.stringResource
import kotlin.time.Duration
import voice.core.data.repo.ListeningSummary
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.ShapedIcon
import voice.core.ui.formatTime

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun ListeningStatsSection(
  summary: ListeningSummary?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  SettingsIsland(
    modifier = modifier,
    title = stringResource(StringsR.string.listening_stats_title),
    containerColor = MaterialTheme.colorScheme.surfaceContainer,
  ) {
    IslandRow(
      title = stringResource(StringsR.string.listening_stats_all_time),
      onClick = onClick,
      leading = {
        ShapedIcon(
          icon = UiR.drawable.ic_analytics,
          shape = MaterialShapes.Cookie6Sided,
          containerColor = MaterialTheme.colorScheme.secondaryContainer,
          contentColor = MaterialTheme.colorScheme.onSecondaryContainer,
        )
      },
      summary = {
        val text =
          if (summary == null || summary.listened <= Duration.ZERO) {
            stringResource(StringsR.string.listening_stats_empty)
          } else {
            val time = formatTime(summary.listened.inWholeMilliseconds)
            val days =
              pluralStringResource(
                StringsR.plurals.listening_stats_days,
                summary.listeningDays,
                summary.listeningDays,
              )
            "$time · $days"
          }
        Text(text)
      },
    )
  }
}
