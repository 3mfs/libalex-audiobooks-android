package voice.core.audiosilo

import kotlinx.coroutines.flow.Flow

interface AudioSiloAccount {

  val connection: Flow<AudioSiloConnection?>

  val serverName: Flow<String?>

  suspend fun isConnected(): Boolean

  suspend fun libraries(): AudioSiloLibrariesPreview?

  suspend fun setLibraries(libraryIds: List<Long>)

  suspend fun signOut()
}

data class AudioSiloConnection(
  val serverName: String,
  val username: String,
  val libraryIds: List<Long>,
  val needsLogin: Boolean,
)
