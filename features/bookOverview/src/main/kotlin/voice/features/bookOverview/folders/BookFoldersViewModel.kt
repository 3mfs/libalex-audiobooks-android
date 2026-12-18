package voice.features.bookOverview.folders

import androidx.compose.runtime.State
import androidx.compose.runtime.mutableStateOf
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.Job
import kotlinx.coroutines.MainScope
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.launch
import voice.core.data.BookId
import voice.core.data.repo.BookRepository
import voice.features.bookOverview.bottomSheet.BottomSheetItem
import voice.features.bookOverview.bottomSheet.BottomSheetItemViewModel
import voice.features.bookOverview.di.BookActionsScope

data class BookFoldersSheetState(
  val bookId: BookId,
  val bookTitle: String,
  val cover: String?,
  val folders: List<FolderEntry>,
  val newFolderName: String = "",
) {

  data class FolderEntry(
    val id: String,
    val name: String,
    val checked: Boolean,
  )

  val createEnabled: Boolean
    get() = newFolderName.trim().isNotEmpty()
}

@SingleIn(BookActionsScope::class)
@ContributesIntoSet(BookActionsScope::class)
class BookFoldersViewModel(
  private val repo: BookRepository,
  private val foldersRepository: LibraryFoldersRepository,
) : BottomSheetItemViewModel {

  private val scope = MainScope()
  private var observeJob: Job? = null

  private val _state = mutableStateOf<BookFoldersSheetState?>(null)
  internal val state: State<BookFoldersSheetState?>
    get() = _state

  override suspend fun items(bookId: BookId): List<BottomSheetItem> =
    listOf(BottomSheetItem.Folders)

  override suspend fun onItemClick(
    bookId: BookId,
    item: BottomSheetItem,
  ) {
    if (item != BottomSheetItem.Folders) return
    val book = repo.get(bookId) ?: return
    observeJob?.cancel()
    observeJob = scope.launch {
      combine(repo.flow(bookId), foldersRepository.folders) { currentBook, folders ->
          val resolved = currentBook ?: book
          BookFoldersSheetState(
            bookId = bookId,
            bookTitle = resolved.name,
            cover = resolved.coverUrl,
            folders =
              folders.map { folder ->
                BookFoldersSheetState.FolderEntry(
                  id = folder.id,
                  name = folder.name,
                  checked = bookId.value in folder.bookIds,
                )
              },
            newFolderName = _state.value?.newFolderName.orEmpty(),
          )
        }
        .collect { _state.value = it }
    }
  }

  internal fun onToggleFolder(folderId: String) {
    val bookId = _state.value?.bookId ?: return
    scope.launch {
      foldersRepository.toggleBook(folderId, bookId)
    }
  }

  internal fun onNewFolderNameChange(name: String) {
    _state.value = _state.value?.copy(newFolderName = name)
  }

  internal fun onCreateFolder() {
    val current = _state.value ?: return
    val trimmed = current.newFolderName.trim()
    if (trimmed.isEmpty()) return
    _state.value = current.copy(newFolderName = "")
    scope.launch {
      val _ = foldersRepository.createFolder(trimmed, initialBookId = current.bookId)
    }
  }

  internal fun onDismiss() {
    observeJob?.cancel()
    observeJob = null
    _state.value = null
  }
}
