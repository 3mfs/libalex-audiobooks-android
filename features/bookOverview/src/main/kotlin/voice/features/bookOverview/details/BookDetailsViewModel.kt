package voice.features.bookOverview.details

import androidx.compose.runtime.Composable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesTo
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.data.BookId
import voice.core.data.ChapterId
import voice.core.data.durationMs
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.core.playback.playstate.PlayStateManager
import voice.navigation.Destination
import voice.navigation.Navigator

@AssistedInject
class BookDetailsViewModel(
  private val repo: BookRepository,
  private val navigator: Navigator,
  private val playerController: PlayerController,
  private val currentBookStore: CurrentBookStore,
  private val playStateManager: PlayStateManager,
  dispatcherProvider: DispatcherProvider,
  @Assisted private val bookId: BookId,
) {

  private val mainScope = MainScope(dispatcherProvider)

  @Composable
  fun viewState(): BookDetailsViewState? {
    val book = remember(bookId) { repo.flow(bookId) }.collectAsState(initial = null).value ?: return null
    val livePlayback =
      remember(bookId) { playerController.livePlaybackStateFlow(bookId) }
        .collectAsStateWithLifecycle(initialValue = null)
        .value
    val playing =
      remember(bookId) {
        playStateManager.playStateFlow.map { it == PlayStateManager.PlayState.Playing(bookId) }
      }
        .collectAsStateWithLifecycle(initialValue = false)
        .value

    val overlaid = livePlayback?.let(book::overlay) ?: book
    val currentChapterId = overlaid.content.currentChapter
    val currentMark = overlaid.currentMark
    var chapterNumber = 0
    val chapters =
      overlaid.chapters.flatMap { chapter ->
        chapter.chapterMarks.map { mark ->
          chapterNumber++
          BookDetailsViewState.ChapterItem(
            number = chapterNumber,
            chapterId = chapter.id,
            startMs = mark.startMs,
            name = mark.name ?: chapter.name ?: overlaid.name,
            durationMs = mark.durationMs,
            current = chapter.id == currentChapterId && mark == currentMark,
          )
        }
      }

    return BookDetailsViewState(
      id = overlaid.id,
      title = overlaid.name,
      author = overlaid.author,
      narrator = overlaid.content.metadata.narrator,
      series = overlaid.series,
      part = overlaid.part,
      genre = overlaid.content.metadata.genre,
      cover = overlaid.coverUrl,
      durationMs = overlaid.duration,
      positionMs = overlaid.position,
      playing = playing,
      chapters = chapters,
    )
  }

  fun onCloseClick() {
    navigator.goBack()
  }

  fun onMoreClick() {
    navigator.goTo(Destination.BookActions(bookId))
  }

  fun onAuthorClick(author: String) {
    navigator.goTo(Destination.Author(author))
  }

  fun onSeriesClick(series: String) {
    navigator.goTo(Destination.Series(series))
  }

  fun onPlayClick() {
    mainScope.launch {
      currentBookStore.updateData { bookId }
      if (playStateManager.playState != PlayStateManager.PlayState.Playing(bookId)) {
        playerController.play()
      }
      navigator.goTo(Destination.Playback(bookId))
    }
  }

  fun onChapterClick(
    chapterId: ChapterId,
    startMs: Long,
  ) {
    mainScope.launch {
      currentBookStore.updateData { bookId }
      playerController.setPosition(time = startMs, id = chapterId)
      playerController.play()
      navigator.goTo(Destination.Playback(bookId))
    }
  }

  @AssistedFactory
  interface Factory {
    fun create(bookId: BookId): BookDetailsViewModel

    @ContributesTo(AppScope::class)
    interface Provider {
      val bookDetailsViewModelFactory: Factory
    }
  }
}
