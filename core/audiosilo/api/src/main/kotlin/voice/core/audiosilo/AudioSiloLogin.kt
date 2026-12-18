package voice.core.audiosilo

import java.io.File

interface AudioSiloLogin {

  suspend fun findServer(address: String): FindAudioSiloResult

  suspend fun login(
    server: AudioSiloServer,
    username: String,
    password: String,
  ): AudioSiloLoginResult

  suspend fun preview(login: PendingAudioSiloLogin): AudioSiloLibrariesPreview?

  suspend fun connect(
    login: PendingAudioSiloLogin,
    libraryIds: List<Long>,
  )

  suspend fun renewLogin(login: PendingAudioSiloLogin): Boolean
}

data class AudioSiloServer(
  val url: String,
  val name: String,
  val version: String,
  val passwordLogin: Boolean,
)

sealed interface FindAudioSiloResult {
  data class Found(val server: AudioSiloServer) : FindAudioSiloResult

  data object NotFound : FindAudioSiloResult

  data object CertificateNotTrusted : FindAudioSiloResult
}

interface PendingAudioSiloLogin {
  val serverName: String
}

sealed interface AudioSiloLoginResult {
  data class Success(val login: PendingAudioSiloLogin) : AudioSiloLoginResult

  data object WrongCredentials : AudioSiloLoginResult

  data object Unreachable : AudioSiloLoginResult

  data object Failed : AudioSiloLoginResult
}

data class AudioSiloLibraryInfo(
  val id: Long,
  val name: String,
  val bookCount: Int,
)

data class AudioSiloLibrariesPreview(
  val libraries: List<AudioSiloLibraryInfo>,
  val covers: List<File>,
)
