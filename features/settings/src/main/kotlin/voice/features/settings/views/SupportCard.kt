package voice.features.settings.views

import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.YearMonth
import voice.core.data.supporter.SupporterBadge
import voice.core.strings.R as StringsR
import voice.core.ui.R as UiR
import voice.core.ui.SupporterBadgeIcon
import voice.core.ui.label
import voice.core.ui.supporterSinceText

@Composable
internal fun SupportCard(
  badge: SupporterBadge?,
  supporterSince: YearMonth?,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  IslandRow(
    modifier = modifier,
    title =
      stringResource(
        if (badge != null) {
          StringsR.string.settings_support_supporter_title
        } else {
          StringsR.string.settings_support_support_voice_title
        },
      ),
    onClick = onClick,
    leading = {
      if (badge != null) {
        SupporterBadgeIcon(
          badge = badge,
          size = 24.dp,
          contentDescription = badge.label(),
        )
      } else {
        SettingsRowIcon(UiR.drawable.ic_favorite)
      }
    },
    summary = {
      Text(
        text =
          if (badge != null && supporterSince != null) {
            supporterSinceText(supporterSince)
          } else {
            stringResource(StringsR.string.settings_support_support_voice_summary)
          },
      )
    },
  )
}
