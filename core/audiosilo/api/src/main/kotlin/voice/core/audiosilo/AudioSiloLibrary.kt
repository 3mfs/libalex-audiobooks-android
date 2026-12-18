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
