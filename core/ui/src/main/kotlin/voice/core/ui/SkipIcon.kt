package voice.core.ui

import androidx.annotation.DrawableRes

@DrawableRes
fun skipIconRes(
  forward: Boolean,
  seconds: Long,
): Int =
  if (forward) {
    when (seconds) {
      5L -> R.drawable.ic_forward_5
      10L -> R.drawable.ic_forward_10
      15L -> R.drawable.ic_forward_15
      30L -> R.drawable.ic_forward_30
      60L -> R.drawable.ic_forward_60
      else -> R.drawable.ic_forward_media
    }
  } else {
    when (seconds) {
      5L -> R.drawable.ic_replay_5
      10L -> R.drawable.ic_replay_10
      15L -> R.drawable.ic_replay_15
      30L -> R.drawable.ic_replay_30
      60L -> R.drawable.ic_replay_60
      else -> R.drawable.ic_replay
    }
  }
