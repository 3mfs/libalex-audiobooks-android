package voice.app

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.material3.ExperimentalMaterial3ExpressiveApi
import androidx.compose.material3.FloatingToolbarDefaults
import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.flatMapLatest
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.flow.map
import voice.core.data.Book
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.core.playback.playstate.PlayStateManager
import voice.core.ui.Miniplayer
import voice.core.ui.MiniplayerViewState
import voice.core.ui.formatTime
import voice.navigation.Destination
import voice.navigation.Navigator

@OptIn(ExperimentalMaterial3ExpressiveApi::class)
@Composable
internal fun MiniplayerOverlay(
  currentBookStore: CurrentBookStore,
  bookRepository: BookRepository,
  playerController: PlayerController,
  playStateManager: PlayStateManager,
  navigator: Navigator,
  visible: Boolean,
  modifier: Modifier = Modifier,
) {
  val bookState by
    remember(currentBookStore, bookRepository, playerController) {
        currentBookStore.data.flatMapLatest { bookId ->
          if (bookId == null) {
            flowOf(null)
          } else {
            combine(
              bookRepository.flow(bookId),
              playerController.livePlaybackStateFlow(bookId),
            ) { book, livePlayback ->
              val overlaid =
                if (book != null && livePlayback != null) {
                  book.overlay(livePlayback)
                } else {
                  book
                }
              overlaid?.let { it.id to it.toMiniplayerViewState() }
            }
          }
        }
      }
      .collectAsState(initial = null)

  val playState by playStateManager.playStateFlow.collectAsState()
  val current = bookState

  AnimatedVisibility(
    visible = visible && current != null,
    modifier =
      modifier
        .navigationBarsPadding()
        .padding(horizontal = 16.dp)
        .padding(bottom = FloatingToolbarDefaults.ScreenOffset),
    enter = slideInVertically { it } + fadeIn(),
    exit = slideOutVertically { it } + fadeOut(),
  ) {
    if (current != null) {
      val (bookId, viewState) = current
      Miniplayer(
        book = viewState,
        playing = playState == PlayStateManager.PlayState.Playing(bookId),
        onClick = { navigator.goTo(Destination.Playback(bookId)) },
        onPlayClick = { playerController.playPause() },
      )
    }
  }
}

private fun Book.toMiniplayerViewState(): MiniplayerViewState {
  val progress = if (duration > 0L) (position.toFloat() / duration).coerceIn(0F, 1F) else 0F
  return MiniplayerViewState(
    name = name,
    author = author,
    cover = coverUrl,
    progress = progress,
    remainingTime = formatTime((duration - position).coerceAtLeast(0L)),
  )
}

internal fun Destination.Compose.showsMiniplayer(): Boolean =
  when (this) {
    Destination.BookOverview,
    Destination.LibrarySearch,
    is Destination.Series,
    is Destination.Folder,
    is Destination.Author,
    is Destination.BookDetails,
    Destination.Settings,
    Destination.SupportVoice,
    Destination.ListeningStats,
    Destination.DeveloperSettings,
    Destination.AudioSiloSettings,
    is Destination.BookActions,
    is Destination.SeriesActions,
    is Destination.AuthorActions -> true
    is Destination.Playback,
    is Destination.Bookmarks,
    is Destination.CoverFromInternet,
    is Destination.EditCover,
    Destination.FolderPicker,
    is Destination.SelectFolderType,
    is Destination.FindBooks,
    is Destination.AddContent,
    is Destination.AudioSiloLogin,
    Destination.OnboardingWelcome,
    Destination.OnboardingCompletion,
    Destination.OnboardingExplanation -> false
  }
