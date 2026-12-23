package voice.features.bookOverview.folders

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Assisted
import dev.zacsweers.metro.AssistedFactory
import dev.zacsweers.metro.AssistedInject
import dev.zacsweers.metro.ContributesTo
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch
import voice.core.audiosilo.AudioSiloDownloads
import voice.core.audiosilo.AudioSiloLibrary
import voice.core.common.DispatcherProvider
import voice.core.common.MainScope
import voice.core.common.comparator.NaturalOrderComparator
import voice.core.data.BookCategory
import voice.core.data.BookId
import voice.core.data.category
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.playback.PlayerController
import voice.core.playback.overlay
import voice.features.bookOverview.overview.BookOverviewItemViewState
import voice.features.bookOverview.overview.CurrentBook
import voice.features.bookOverview.overview.rememberServerBookStates
import voice.features.bookOverview.overview.toItemViewState
import voice.navigation.Destination
import voice.navigation.Navigator

internal data class FolderViewState(
  val id: String,
  val name: String,
  val books: List<FolderBookItem>,
)

internal data class FolderBookItem(
  val book: BookOverviewItemViewState,
  val finished: Boolean,
)

@AssistedInject
class FolderViewModel(
  private val repo: BookRepository,
  private val foldersRepository: LibraryFoldersRepository,
  private val navigator: Navigator,
  private val playerController: PlayerController,
  private val currentBookStore: CurrentBookStore,
  private val audioSiloLibrary: AudioSiloLibrary,
  private val audioSiloDownloads: AudioSiloDownloads,
  dispatcherProvider: DispatcherProvider,
  @Assisted private val folderId: String,
) {

  private val scope = MainScope(dispatcherProvider)

  @Composable
  internal fun viewState(): FolderViewState? {
    val folders =
      remember { foldersRepository.folders }.collectAsState(initial = null).value ?: return null
    val folder = folders.find { it.id == folderId }
    LaunchedEffect(folder == null) {
      if (folder == null) {
        navigator.remove(Destination.Folder(folderId))
      }
    }
    if (folder == null) return null
    val allBooks = remember { repo.flow() }.collectAsState(initial = null).value ?: return null
    val currentBookId = remember {
      currentBookStore.data.map(::CurrentBook)
    }
      .collectAsState(initial = null)
      .value
      ?.id
    val livePlaybackState =
      if (currentBookId != null) {
        remember(currentBookId) { playerController.livePlaybackStateFlow(currentBookId) }
          .collectAsState(initial = null)
          .value
      } else {
        null
      }
    val serverStates = rememberServerBookStates(audioSiloLibrary, audioSiloDownloads)
    val books =
      remember(allBooks, folder.bookIds, livePlaybackState, serverStates) {
        allBooks
          .filter { it.id.value in folder.bookIds }
          .map { book -> livePlaybackState?.let(book::overlay) ?: book }
          .sortedWith { a, b -> NaturalOrderComparator.stringComparator.compare(a.name, b.name) }
          .map {
            FolderBookItem(it.toItemViewState(serverStates), it.category == BookCategory.FINISHED)
          }
      }
    return FolderViewState(
      id = folder.id,
      name = folder.name,
      books = books,
    )
  }

  fun onBackClick() {
    navigator.goBack()
  }

  fun onBookClick(bookId: BookId) {
    navigator.goTo(Destination.BookDetails(bookId))
  }

  fun onBookLongClick(bookId: BookId) {
    navigator.goTo(Destination.BookActions(bookId))
  }

  fun onRemoveBook(bookId: BookId) {
    scope.launch {
      foldersRepository.toggleBook(folderId, bookId)
    }
  }

  fun onRename(name: String) {
    scope.launch {
      foldersRepository.renameFolder(folderId, name)
    }
  }

  fun onDelete() {
    scope.launch {
      foldersRepository.deleteFolder(folderId)
      navigator.remove(Destination.Folder(folderId))
    }
  }

  @AssistedFactory
  interface Factory {
    fun create(folderId: String): FolderViewModel

    @ContributesTo(AppScope::class)
    interface Provider {
      val folderViewModelFactory: Factory
    }
  }
}
