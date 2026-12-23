package voice.features.bookOverview.stats

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import java.time.LocalDate
import java.time.format.DateTimeFormatter
import java.time.format.TextStyle
import java.time.temporal.TemporalAdjusters
import java.util.Locale
import kotlin.time.Duration
import voice.core.strings.R as StringsR
import voice.core.ui.formatTime

private val CellSize = 12.dp
private val CellGap = 3.dp
private val CellShape = RoundedCornerShape(3.dp)
private const val WEEKS = 53

@Composable
internal fun ActivityHeatmapTile(
  state: ActivityHeatmapState,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  val today = state.today
  val startOfCurrentWeek = today.with(TemporalAdjusters.previousOrSame(state.weekStart))
  val gridStart = remember(startOfCurrentWeek) { startOfCurrentWeek.minusWeeks((WEEKS - 1).toLong()) }
  val weeks = remember(gridStart) { List(WEEKS) { week -> gridStart.plusWeeks(week.toLong()) } }
  val scrollState = rememberScrollState()
  var selectedDay by remember(today) { mutableStateOf<LocalDate?>(null) }

  LaunchedEffect(weeks) {
    scrollState.scrollTo(scrollState.maxValue)
  }

  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.extraLarge,
    color = colors.surfaceContainerLow,
  ) {
    Column(modifier = Modifier.padding(16.dp)) {
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
        verticalAlignment = Alignment.CenterVertically,
      ) {
        Text(
          text = stringResource(StringsR.string.listening_stats_activity_title),
          style = MaterialTheme.typography.titleMedium,
        )
        Row(
          verticalAlignment = Alignment.CenterVertically,
          horizontalArrangement = Arrangement.spacedBy(3.dp),
        ) {
          Text(
            text = stringResource(StringsR.string.listening_stats_activity_less),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
          )
          Spacer(Modifier.width(2.dp))
          listOf(0, 1, 2, 3, 4).forEach { level ->
            Box(
              modifier =
                Modifier.size(10.dp)
                  .clip(RoundedCornerShape(2.dp))
                  .background(activityColor(level, colors.surfaceContainerHighest, colors.primary)),
            )
          }
          Spacer(Modifier.width(2.dp))
          Text(
            text = stringResource(StringsR.string.listening_stats_activity_more),
            style = MaterialTheme.typography.labelSmall,
            color = colors.onSurfaceVariant,
          )
        }
      }
      Spacer(Modifier.height(12.dp))
      Row(modifier = Modifier.fillMaxWidth()) {
        val locale = Locale.getDefault()
        Column(
          modifier = Modifier.padding(top = 18.dp, end = 6.dp),
          verticalArrangement = Arrangement.spacedBy(CellGap),
        ) {
          repeat(7) { offset ->
            val dow = state.weekStart.plus(offset.toLong())
            Box(
              modifier = Modifier.height(CellSize),
              contentAlignment = Alignment.CenterStart,
            ) {
              if (offset == 1 || offset == 3 || offset == 5) {
                Text(
                  text = dow.getDisplayName(TextStyle.SHORT, locale),
                  style = MaterialTheme.typography.labelSmall,
                  color = colors.onSurfaceVariant,
                )
              }
            }
          }
        }
        Row(
          modifier = Modifier.weight(1F).horizontalScroll(scrollState),
          horizontalArrangement = Arrangement.spacedBy(CellGap),
        ) {
          weeks.forEachIndexed { weekIndex, weekStartDate ->
            val prevMonth = if (weekIndex > 0) weeks[weekIndex - 1].month else null
            val showMonth = weekStartDate.month != prevMonth
            Column(verticalArrangement = Arrangement.spacedBy(CellGap)) {
              Box(modifier = Modifier.height(15.dp), contentAlignment = Alignment.CenterStart) {
                if (showMonth) {
                  Text(
                    text = weekStartDate.month.getDisplayName(TextStyle.SHORT, locale),
                    style = MaterialTheme.typography.labelSmall,
                    color = colors.onSurfaceVariant,
                    maxLines = 1,
                    softWrap = false,
                  )
                }
              }
              repeat(7) { dayOffset ->
                val day = weekStartDate.plusDays(dayOffset.toLong())
                if (day.isAfter(today)) {
                  Spacer(Modifier.size(CellSize))
                } else {
                  val duration = state.days[day] ?: Duration.ZERO
                  val level = activityLevel(duration)
                  val isSelected = selectedDay == day
                  Box(
                    modifier =
                      Modifier.size(CellSize)
                        .clip(CellShape)
                        .background(
                          activityColor(level, colors.surfaceContainerHighest, colors.primary),
                        )
                        .then(
                          if (isSelected) {
                            Modifier.border(1.5.dp, colors.onSurface, CellShape)
                          } else {
                            Modifier
                          },
                        )
                        .clickable { selectedDay = if (isSelected) null else day },
                  )
                }
              }
            }
          }
        }
      }
      val chosen = selectedDay
      if (chosen != null) {
        Spacer(Modifier.height(10.dp))
        val duration = state.days[chosen] ?: Duration.ZERO
        val dateText = chosen.format(DateTimeFormatter.ofPattern("MMM d, yyyy", Locale.getDefault()))
        val amountText =
          if (duration > Duration.ZERO) {
            formatTime(duration.inWholeMilliseconds)
          } else {
            stringResource(StringsR.string.listening_stats_activity_no_listening)
          }
        Text(
          text = "$dateText · $amountText",
          style = MaterialTheme.typography.labelMedium,
          color = colors.onSurfaceVariant,
        )
      }
    }
  }
}

private fun activityLevel(duration: Duration): Int {
  val minutes = duration.inWholeMinutes
  return when {
    minutes <= 0L -> 0
    minutes < 15L -> 1
    minutes < 30L -> 2
    minutes < 60L -> 3
    else -> 4
  }
}

private fun activityColor(
  level: Int,
  emptyColor: Color,
  primaryColor: Color,
): Color =
  when (level) {
    0 -> emptyColor
    1 -> primaryColor.copy(alpha = 0.25F)
    2 -> primaryColor.copy(alpha = 0.50F)
    3 -> primaryColor.copy(alpha = 0.75F)
    else -> primaryColor
  }
