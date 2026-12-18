package voice.features.bookOverview.folders

import androidx.datastore.core.DataStore
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.uuid.Uuid
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import kotlinx.serialization.Serializable
import voice.core.data.BookId
import voice.core.datastore.VoiceDataStoreFactory

@Serializable
data class BookFolder(
  val id: String,
  val name: String,
  val bookIds: List<String> = emptyList(),
)

@Serializable
data class LibraryFolders(
  val folders: List<BookFolder> = emptyList(),
)

@SingleIn(AppScope::class)
class LibraryFoldersStore(store: DataStore<LibraryFolders>) : DataStore<LibraryFolders> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(LibraryFolders.serializer(), LibraryFolders(), "libraryFolders"),
  )
}

@SingleIn(AppScope::class)
@Inject
class LibraryFoldersRepository(
  private val store: LibraryFoldersStore,
) {

  val folders: Flow<List<BookFolder>> = store.data.map { it.folders }

  suspend fun createFolder(
    name: String,
    initialBookId: BookId? = null,
  ): BookFolder {
    val trimmed = name.trim()
    val folder =
      BookFolder(
        id = Uuid.random().toString(),
        name = trimmed,
        bookIds = listOfNotNull(initialBookId?.value),
      )
    store.updateData { data ->
      data.copy(folders = data.folders + folder)
    }
    return folder
  }

  suspend fun renameFolder(
    folderId: String,
    name: String,
  ) {
    val trimmed = name.trim()
    if (trimmed.isEmpty()) return
    store.updateData { data ->
      data.copy(
        folders =
          data.folders.map { folder ->
            if (folder.id == folderId) folder.copy(name = trimmed) else folder
          },
      )
    }
  }

  suspend fun deleteFolder(folderId: String) {
    store.updateData { data ->
      data.copy(folders = data.folders.filterNot { it.id == folderId })
    }
  }

  suspend fun toggleBook(
    folderId: String,
    bookId: BookId,
  ) {
    store.updateData { data ->
      data.copy(
        folders =
          data.folders.map { folder ->
            if (folder.id != folderId) {
              folder
            } else {
              val nextIds =
                if (bookId.value in folder.bookIds) {
                  folder.bookIds - bookId.value
                } else {
                  folder.bookIds + bookId.value
                }
              folder.copy(bookIds = nextIds)
            }
          },
      )
    }
  }
}
