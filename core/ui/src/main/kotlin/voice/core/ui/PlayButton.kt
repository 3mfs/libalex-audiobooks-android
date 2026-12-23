package voice.core.ui

import androidx.compose.animation.Crossfade
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.animateIntAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Icon
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.ripple
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.LayoutDirection
import androidx.compose.ui.unit.dp
import voice.core.strings.R as StringsR

/**
 * The icon scales with the button's measured size, so it stays proportional while a shared element
 * transition animates the button between screens.
 */
@Composable
fun PlayButton(
  playing: Boolean,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
  size: Dp = 104.dp,
) {
  val haptics = LocalHapticFeedback.current
  val interactionSource = remember { MutableInteractionSource() }
  val pressed by interactionSource.collectIsPressedAsState()
  val cornerPercent by
    animateIntAsState(
      targetValue = if (playing) 22 else 28,
      animationSpec = spring(dampingRatio = 0.6F, stiffness = Spring.StiffnessMediumLow),
      label = "playCorner",
    )
  val scale by
    animateFloatAsState(
      targetValue = if (pressed) 0.86F else 1F,
      animationSpec = spring(dampingRatio = 0.4F, stiffness = Spring.StiffnessMedium),
      label = "playScale",
    )
  val containerColor = MaterialTheme.colorScheme.primary
  val contentColor = MaterialTheme.colorScheme.onPrimary
  Box(
    modifier =
      modifier
        .size(size)
        .graphicsLayer {
          scaleX = scale
          scaleY = scale
        }
        .clip(RoundedCornerShape(percent = cornerPercent))
        .background(containerColor)
        .clickable(
          interactionSource = interactionSource,
          indication = ripple(color = contentColor),
          role = Role.Button,
        ) {
          haptics.performHapticFeedback(
            if (playing) HapticFeedbackType.ToggleOff else HapticFeedbackType.ToggleOn,
          )
          onClick()
        }
        .testTag(if (playing) "pause" else "play"),
    contentAlignment = Alignment.Center,
  ) {
    PlayPauseIcon(
      playing = playing,
      contentDescription =
        stringResource(
          id =
            if (playing) StringsR.string.playback_action_pause
            else StringsR.string.playback_action_play,
        ),
      modifier = Modifier.fillMaxSize(0.4F),
      tint = contentColor,
    )
  }
}

@Composable
fun PlayPauseIcon(
  playing: Boolean,
  contentDescription: String?,
  modifier: Modifier = Modifier,
  tint: Color = LocalContentColor.current,
) {
  CompositionLocalProvider(LocalLayoutDirection provides LayoutDirection.Ltr) {
    Crossfade(
      targetState = playing,
      modifier = modifier,
      label = "playPauseIcon",
    ) { isPlaying ->
      Icon(
        painter =
          painterResource(
            id = if (isPlaying) R.drawable.ic_pause else R.drawable.ic_play_arrow,
          ),
        contentDescription = contentDescription,
        modifier = Modifier.fillMaxSize(),
        tint = tint,
      )
    }
  }
}
