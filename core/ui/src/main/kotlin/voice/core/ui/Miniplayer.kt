@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.core.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.LocalContentColor
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil3.compose.AsyncImage
import voice.core.strings.R as StringsR

data class MiniplayerViewState(
  val name: String,
  val author: String?,
  val cover: String?,
  val progress: Float,
  val remainingTime: String,
)

val LocalSuppressMiniplayer = staticCompositionLocalOf<(Boolean) -> Unit> { {} }

val LocalMiniplayerBottomPadding = staticCompositionLocalOf { 0.dp }

private val CoverShape = RoundedCornerShape(percent = 12)

@Composable
fun Miniplayer(
  book: MiniplayerViewState,
  playing: Boolean,
  onClick: () -> Unit,
  onPlayClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  CoverTheme(cover = book.cover) {
    val colors = MaterialTheme.colorScheme
    val tint = if (colors.surface.luminance() < 0.5F) 0.35F else 0.85F
    Surface(
      onClick = onClick,
      modifier = modifier.widthIn(max = MaxContentWidth).fillMaxWidth().testTag("miniplayer"),
      shape = MaterialTheme.shapes.extraLarge,
      color = colors.surfaceContainerHigh,
      shadowElevation = 6.dp,
    ) {
      Box(
        modifier =
          Modifier.background(
            Brush.linearGradient(
              listOf(
                colors.primaryContainer.copy(alpha = tint),
                colors.tertiaryContainer.copy(alpha = tint),
              ),
            ),
          ),
      ) {
        CompositionLocalProvider(LocalContentColor provides colors.onSurface) {
          Column {
            Row(
              modifier = Modifier.fillMaxWidth().padding(horizontal = 12.dp, vertical = 10.dp),
              verticalAlignment = Alignment.CenterVertically,
            ) {
              AsyncImage(
                modifier = Modifier.size(48.dp).clip(CoverShape),
                model = rememberCoverThumbnailRequest(book.cover),
                placeholder = ColorPainter(colors.surfaceContainerHighest),
                error = painterResource(id = R.drawable.album_art),
                contentScale = ContentScale.Crop,
                contentDescription = null,
              )
              Spacer(Modifier.width(12.dp))
              Column(Modifier.weight(1F)) {
                Text(
                  text = book.name,
                  style = MaterialTheme.typography.titleSmallEmphasized.bookText(),
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
                val subtitle =
                  book.author
                    ?: stringResource(
                      StringsR.string.playback_book_progress_remaining,
                      book.remainingTime,
                    )
                Text(
                  text = subtitle,
                  style =
                    if (book.author != null) {
                      MaterialTheme.typography.bodySmall.bookText()
                    } else {
                      MaterialTheme.typography.labelSmall.copy(fontFeatureSettings = "tnum")
                    },
                  color = colors.onSurfaceVariant,
                  maxLines = 1,
                  overflow = TextOverflow.Ellipsis,
                )
              }
              Spacer(Modifier.width(12.dp))
              PlayButton(
                playing = playing,
                onClick = onPlayClick,
                size = 48.dp,
              )
            }
            if (book.progress > 0F) {
              LinearProgressIndicator(
                progress = { book.progress },
                modifier = Modifier.fillMaxWidth().height(3.dp),
                color = colors.primary,
                trackColor = colors.primary.copy(alpha = 0.2F),
                gapSize = 0.dp,
                drawStopIndicator = {},
              )
            }
          }
        }
      }
    }
  }
}

@Composable
@Preview
private fun MiniplayerPreview() {
  VoiceTheme {
    Miniplayer(
      book =
        MiniplayerViewState(
          name = "Dune",
          author = "Frank Herbert",
          cover = null,
          progress = 0.45F,
          remainingTime = "05:30:00",
        ),
      playing = false,
      onClick = {},
      onPlayClick = {},
      modifier = Modifier.padding(16.dp),
    )
  }
}
