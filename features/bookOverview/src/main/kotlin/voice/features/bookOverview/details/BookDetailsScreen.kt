@file:OptIn(ExperimentalMaterial3ExpressiveApi::class)

package voice.features.bookOverview.details

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.calculateEndPadding
import androidx.compose.foundation.layout.calculateStartPadding
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.material3.Button
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.HorizontalDivider
import androidx.compose.material3.Icon
import androidx.compose.material3.IconButton
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Scaffold
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.material3.TopAppBar
import androidx.compose.runtime.Composable
import androidx.compose.runtime.retain.retain
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.ColorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalLayoutDirection
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.dp
import androidx.navigation3.runtime.NavEntry
import coil3.compose.AsyncImage
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.IntoSet
import dev.zacsweers.metro.Provides
import voice.core.common.rootGraphAs
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.strings.R as StringsR
import voice.core.ui.CenteredContent
import voice.core.ui.CoverTheme
import voice.core.ui.LocalMiniplayerBottomPadding
import voice.core.ui.NowPlayingBars
import voice.core.ui.R as UiR
import voice.core.ui.bookText
import voice.core.ui.formatTime
import voice.core.ui.rememberCoverThumbnailRequest
import voice.core.ui.segmentedShape
import voice.features.bookOverview.views.CoverShape
import voice.navigation.Destination
import voice.navigation.NavEntryProvider

@BindingContainer
@ContributesTo(AppScope::class)
object BookDetailsProvider {

  @Provides
  @IntoSet
  fun bookDetailsNavEntryProvider(): NavEntryProvider<*> =
    NavEntryProvider<Destination.BookDetails> { key ->
      NavEntry(key) {
        BookDetailsScreen(bookId = key.bookId)
      }
    }
}

@Composable
fun BookDetailsScreen(bookId: BookId) {
  val viewModel =
    retain(bookId) {
      rootGraphAs<BookDetailsViewModel.Factory.Provider>()
        .bookDetailsViewModelFactory
        .create(bookId)
    }
  val viewState = viewModel.viewState() ?: return
  CoverTheme(cover = viewState.cover) {
    BookDetailsContent(
      viewState = viewState,
      onCloseClick = viewModel::onCloseClick,
      onMoreClick = viewModel::onMoreClick,
      onPlayClick = viewModel::onPlayClick,
      onAuthorClick = viewModel::onAuthorClick,
      onSeriesClick = viewModel::onSeriesClick,
      onChapterClick = viewModel::onChapterClick,
    )
  }
}

@Composable
private fun BookDetailsContent(
  viewState: BookDetailsViewState,
  onCloseClick: () -> Unit,
  onMoreClick: () -> Unit,
  onPlayClick: () -> Unit,
  onAuthorClick: (String) -> Unit,
  onSeriesClick: (String) -> Unit,
  onChapterClick: (ChapterId, Long) -> Unit,
) {
  Scaffold(
    topBar = {
      TopAppBar(
        title = {},
        navigationIcon = {
          IconButton(onClick = onCloseClick) {
            Icon(
              painterResource(UiR.drawable.ic_arrow_back),
              contentDescription = stringResource(StringsR.string.common_action_back),
            )
          }
        },
        actions = {
          IconButton(onClick = onMoreClick) {
            Icon(
              painterResource(UiR.drawable.ic_more_vert),
              contentDescription = stringResource(StringsR.string.common_action_more),
            )
          }
        },
      )
    },
    contentWindowInsets = WindowInsets(0, 0, 0, 0),
  ) { contentPadding ->
    val layoutDirection = LocalLayoutDirection.current
    CenteredContent(
      modifier =
        Modifier.padding(
          start = contentPadding.calculateStartPadding(layoutDirection),
          top = contentPadding.calculateTopPadding(),
          end = contentPadding.calculateEndPadding(layoutDirection),
        ),
    ) { horizontalPadding ->
      LazyColumn(
        contentPadding =
          PaddingValues(
            start = horizontalPadding,
            end = horizontalPadding,
            top = 8.dp,
            bottom = 24.dp + LocalMiniplayerBottomPadding.current,
          ),
      ) {
        item(key = "header") {
          Header(
            viewState = viewState,
            onPlayClick = onPlayClick,
            onAuthorClick = onAuthorClick,
            onSeriesClick = onSeriesClick,
          )
        }
        item(key = "metadata") {
          MetadataCard(
            viewState = viewState,
            modifier = Modifier.padding(top = 20.dp),
          )
        }
        if (viewState.chapters.isNotEmpty()) {
          item(key = "chaptersHeader") {
            Text(
              text = stringResource(StringsR.string.playback_chapters_title),
              style = MaterialTheme.typography.titleMedium,
              modifier = Modifier.padding(top = 24.dp, bottom = 8.dp),
            )
          }
          itemsIndexed(
            items = viewState.chapters,
            key = { index, chapter -> "${chapter.chapterId.value}:${chapter.startMs}:$index" },
          ) { index, chapter ->
            ChapterRow(
              chapter = chapter,
              playing = viewState.playing,
              shape = segmentedShape(index, viewState.chapters.size),
              onClick = { onChapterClick(chapter.chapterId, chapter.startMs) },
              modifier = Modifier.padding(bottom = 2.dp),
            )
          }
        }
      }
    }
  }
}

@Composable
private fun Header(
  viewState: BookDetailsViewState,
  onPlayClick: () -> Unit,
  onAuthorClick: (String) -> Unit,
  onSeriesClick: (String) -> Unit,
) {
  Column(modifier = Modifier.fillMaxWidth()) {
    Row(
      modifier = Modifier.fillMaxWidth(),
      horizontalArrangement = Arrangement.spacedBy(16.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      AsyncImage(
        model = rememberCoverThumbnailRequest(viewState.cover),
        placeholder = ColorPainter(MaterialTheme.colorScheme.surfaceContainerHighest),
        error = painterResource(UiR.drawable.album_art),
        contentScale = ContentScale.Crop,
        contentDescription = null,
        modifier = Modifier.size(128.dp).clip(CoverShape),
      )
      Column(
        modifier = Modifier.weight(1F),
        verticalArrangement = Arrangement.spacedBy(4.dp),
      ) {
        Text(
          text = viewState.title,
          style = MaterialTheme.typography.headlineSmall.bookText(),
          maxLines = 3,
          overflow = TextOverflow.Ellipsis,
        )
        if (viewState.author != null) {
          Text(
            text = viewState.author,
            style = MaterialTheme.typography.bodyLarge.bookText(),
            color = MaterialTheme.colorScheme.primary,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { onAuthorClick(viewState.author) },
          )
        }
        if (viewState.series != null) {
          val seriesLabel =
            if (viewState.part != null) "${viewState.series} · #${viewState.part}" else viewState.series
          Text(
            text = seriesLabel,
            style = MaterialTheme.typography.bodyMedium.bookText(),
            color = MaterialTheme.colorScheme.onSurfaceVariant,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.clickable { onSeriesClick(viewState.series) },
          )
        }
      }
    }
    if (viewState.positionMs > 0L) {
      Spacer(Modifier.height(16.dp))
      LinearProgressIndicator(
        progress = { viewState.progress },
        modifier = Modifier.fillMaxWidth(),
      )
      Spacer(Modifier.height(6.dp))
      Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.SpaceBetween,
      ) {
        Text(
          text = formatTime(viewState.positionMs),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
        Text(
          text = stringResource(StringsR.string.book_details_left, formatTime(viewState.remainingMs)),
          style = MaterialTheme.typography.labelMedium,
          color = MaterialTheme.colorScheme.onSurfaceVariant,
        )
      }
    }
    Spacer(Modifier.height(16.dp))
    Button(
      onClick = onPlayClick,
      modifier = Modifier.fillMaxWidth(),
    ) {
      Icon(
        painter =
          painterResource(
            if (viewState.playing) UiR.drawable.ic_pause else UiR.drawable.ic_play_arrow,
          ),
        contentDescription = null,
        modifier = Modifier.size(20.dp),
      )
      Spacer(Modifier.width(8.dp))
      Text(
        text =
          stringResource(
            if (viewState.playing) StringsR.string.playback_action_pause
            else StringsR.string.playback_action_play,
          ),
      )
    }
  }
}

@Composable
private fun MetadataCard(
  viewState: BookDetailsViewState,
  modifier: Modifier = Modifier,
) {
  val rows = buildList {
    add(stringResource(StringsR.string.book_details_length) to formatTime(viewState.durationMs))
    add(stringResource(StringsR.string.playback_chapters_title) to viewState.chapters.size.toString())
    if (!viewState.narrator.isNullOrBlank()) {
      add(stringResource(StringsR.string.book_details_narrator) to viewState.narrator)
    }
    if (!viewState.genre.isNullOrBlank()) {
      add(stringResource(StringsR.string.book_details_genre) to viewState.genre)
    }
  }
  Surface(
    modifier = modifier.fillMaxWidth(),
    shape = MaterialTheme.shapes.large,
    color = MaterialTheme.colorScheme.surfaceContainerLow,
  ) {
    Column(modifier = Modifier.padding(horizontal = 16.dp, vertical = 4.dp)) {
      rows.forEachIndexed { index, (label, value) ->
        if (index > 0) {
          HorizontalDivider(color = MaterialTheme.colorScheme.outlineVariant.copy(alpha = 0.5F))
        }
        Row(
          modifier = Modifier.fillMaxWidth().padding(vertical = 10.dp),
          horizontalArrangement = Arrangement.SpaceBetween,
          verticalAlignment = Alignment.CenterVertically,
        ) {
          Text(
            text = label,
            style = MaterialTheme.typography.bodyMedium,
            color = MaterialTheme.colorScheme.onSurfaceVariant,
          )
          Spacer(Modifier.width(16.dp))
          Text(
            text = value,
            style = MaterialTheme.typography.bodyMedium,
            fontWeight = FontWeight.Medium,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
          )
        }
      }
    }
  }
}

@Composable
private fun ChapterRow(
  chapter: BookDetailsViewState.ChapterItem,
  playing: Boolean,
  shape: androidx.compose.ui.graphics.Shape,
  onClick: () -> Unit,
  modifier: Modifier = Modifier,
) {
  val colors = MaterialTheme.colorScheme
  Surface(
    onClick = onClick,
    modifier = modifier.fillMaxWidth(),
    shape = shape,
    color = if (chapter.current) colors.primaryContainer else colors.surfaceContainerHigh,
    contentColor = if (chapter.current) colors.onPrimaryContainer else colors.onSurface,
  ) {
    Row(
      modifier = Modifier.padding(horizontal = 12.dp, vertical = 12.dp),
      verticalAlignment = Alignment.CenterVertically,
    ) {
      Surface(
        modifier = Modifier.size(36.dp),
        shape = CircleShape,
        color = if (chapter.current) colors.primary else colors.secondaryContainer,
        contentColor = if (chapter.current) colors.onPrimary else colors.onSecondaryContainer,
      ) {
        Box(contentAlignment = Alignment.Center) {
          if (chapter.current) {
            NowPlayingBars(playing = playing, color = colors.onPrimary)
          } else {
            Text(
              text = chapter.number.toString(),
              style = MaterialTheme.typography.labelLarge,
            )
          }
        }
      }
      Spacer(Modifier.width(12.dp))
      Text(
        text = chapter.name,
        style = MaterialTheme.typography.bodyLarge.bookText(),
        maxLines = 2,
        overflow = TextOverflow.Ellipsis,
        modifier = Modifier.weight(1F),
      )
      Spacer(Modifier.width(12.dp))
      Text(
        text = formatTime(chapter.durationMs),
        style = MaterialTheme.typography.bodySmall,
        color =
          if (chapter.current) colors.onPrimaryContainer.copy(alpha = 0.8F)
          else colors.onSurfaceVariant,
      )
    }
  }
}
