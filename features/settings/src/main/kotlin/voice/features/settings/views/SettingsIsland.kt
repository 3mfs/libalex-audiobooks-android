package voice.features.settings.views

import androidx.annotation.DrawableRes
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.toggleable
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ProvideTextStyle
import androidx.compose.material3.Switch
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.heading
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.dp
import voice.core.ui.R as UiR

internal val IslandContentPadding = 16.dp

@Suppress("UNUSED_PARAMETER")
@Composable
internal fun SettingsIsland(
  title: String,
  containerColor: Color,
  modifier: Modifier = Modifier,
  contentColor: Color = MaterialTheme.colorScheme.onSurface,
  content: @Composable ColumnScope.() -> Unit,
) {
  Column(modifier = modifier.fillMaxWidth().padding(vertical = 8.dp)) {
    IslandTitle(title)
    content()
  }
}

@Composable
internal fun IslandTitle(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    modifier =
      modifier
        .padding(horizontal = IslandContentPadding, vertical = 6.dp)
        .semantics { heading() },
    text = text,
    style = MaterialTheme.typography.labelLarge,
    color = MaterialTheme.colorScheme.primary,
  )
}

@Composable
internal fun IslandLabel(
  text: String,
  modifier: Modifier = Modifier,
) {
  Text(
    modifier = modifier.padding(horizontal = IslandContentPadding).semantics { heading() },
    text = text,
    style = MaterialTheme.typography.labelMedium,
    color = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}

@Composable
internal fun SettingsRowIcon(
  @DrawableRes icon: Int,
  modifier: Modifier = Modifier,
) {
  Icon(
    painter = painterResource(icon),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
    modifier = modifier.size(24.dp),
  )
}

@Composable
internal fun IslandRow(
  title: String,
  onClick: () -> Unit,
  leading: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  summary: (@Composable () -> Unit)? = null,
  trailing: @Composable () -> Unit = { Chevron() },
) {
  IslandRowLayout(
    modifier = modifier.clickable(onClick = onClick),
    title = title,
    titleStyle = MaterialTheme.typography.bodyLarge,
    leading = leading,
    summary = summary,
    trailing = trailing,
  )
}

@Composable
internal fun IslandSwitchRow(
  title: String,
  checked: Boolean,
  onCheckedChange: (Boolean) -> Unit,
  leading: @Composable () -> Unit,
  modifier: Modifier = Modifier,
  summary: (@Composable () -> Unit)? = null,
  titleStyle: TextStyle = MaterialTheme.typography.bodyLarge,
) {
  IslandRowLayout(
    modifier = modifier.toggleable(value = checked, role = Role.Switch, onValueChange = onCheckedChange),
    title = title,
    titleStyle = titleStyle,
    leading = leading,
    summary = summary,
    trailing = {
      Switch(
        checked = checked,
        onCheckedChange = null,
      )
    },
  )
}

@Composable
private fun IslandRowLayout(
  title: String,
  titleStyle: TextStyle,
  leading: @Composable () -> Unit,
  summary: (@Composable () -> Unit)?,
  trailing: @Composable () -> Unit,
  modifier: Modifier = Modifier,
) {
  Row(
    modifier =
      modifier
        .fillMaxWidth()
        .heightIn(min = 52.dp)
        .padding(horizontal = IslandContentPadding, vertical = 8.dp),
    verticalAlignment = Alignment.CenterVertically,
    horizontalArrangement = Arrangement.spacedBy(16.dp),
  ) {
    leading()
    Column(
      modifier = Modifier.weight(1F),
      verticalArrangement = Arrangement.spacedBy(2.dp),
    ) {
      Text(
        text = title,
        style = titleStyle,
      )
      if (summary != null) {
        CompositionLocalProvider(
          LocalContentColor provides MaterialTheme.colorScheme.onSurfaceVariant,
        ) {
          ProvideTextStyle(MaterialTheme.typography.bodyMedium) {
            summary()
          }
        }
      }
    }
    trailing()
  }
}

@Composable
internal fun Chevron() {
  Icon(
    modifier = Modifier.size(20.dp),
    painter = painterResource(UiR.drawable.ic_chevron_right),
    contentDescription = null,
    tint = MaterialTheme.colorScheme.onSurfaceVariant,
  )
}
