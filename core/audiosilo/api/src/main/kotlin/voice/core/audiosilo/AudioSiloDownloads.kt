package voice.core.audiosilo

import kotlinx.coroutines.flow.Flow
import voice.core.data.BookId

interface AudioSiloDownloads {

  val states: Flow<Map<BookId, AudioSiloDownloadState>>

  val books: Flow<List<AudioSiloBookDownload>>

  val usedBytes: Flow<Long>

  val downloadOverMobileData: Flow<Boolean>

  suspend fun setDownloadOverMobileData(enabled: Boolean)

  suspend fun download(bookId: BookId)

  suspend fun remove(bookId: BookId)

  suspend fun removeAll()

  suspend fun shouldAskForNotifications(): Boolean

  suspend fun onAskedForNotifications()
}

sealed interface AudioSiloDownloadState {
  data object NotDownloaded : AudioSiloDownloadState

  data class Downloading(val progress: Float?) : AudioSiloDownloadState

  data object Downloaded : AudioSiloDownloadState

  data object Failed : AudioSiloDownloadState
}

data class AudioSiloBookDownload(
  val id: BookId,
  val name: String,
  val author: String?,
  val cover: String?,
  val state: AudioSiloDownloadState,
  val bytes: Long,
)
