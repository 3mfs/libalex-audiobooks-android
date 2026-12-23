package voice.core.audiosilo

import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import voice.core.data.BookId

interface AudioSiloLibrary {

  val syncing: StateFlow<Boolean>

  val reachability: StateFlow<AudioSiloReachability>

  val unavailableBooks: Flow<Set<BookId>>

  val libraries: Flow<List<AudioSiloPickedLibrary>>

  fun sync(force: Boolean = false)

  suspend fun updateBook(
    bookId: BookId,
    edit: AudioSiloBookEdit,
  ): AudioSiloEdit

  suspend fun uploadCover(
    bookId: BookId,
    jpeg: ByteArray,
  ): AudioSiloEdit
}

data class AudioSiloBookEdit(
  val title: String? = null,
  val author: String? = null,
  val series: String? = null,
  val part: String? = null,
)

enum class AudioSiloEdit {
  Saved,
  NotAllowed,
  Unreachable,
  Failed,
}

data class AudioSiloPickedLibrary(
  val id: Long,
  val name: String,
)

enum class AudioSiloReachability {
  Unknown,
  Reachable,
  Unreachable,
}
