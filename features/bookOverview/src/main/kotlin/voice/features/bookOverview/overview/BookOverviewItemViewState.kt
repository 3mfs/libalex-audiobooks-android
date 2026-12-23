package voice.features.bookOverview.overview

import androidx.compose.runtime.Composable
import androidx.compose.runtime.Immutable
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.remember
import voice.core.audiosilo.AudioSiloDownloadState
import voice.core.audiosilo.AudioSiloDownloads
import voice.core.audiosilo.AudioSiloLibrary
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.seriesLine
import voice.core.logging.api.Logger
import voice.core.ui.formatTime

@Immutable
data class BookOverviewItemViewState(
  val name: String,
  val author: String?,
  val cover: String?,
  val progress: Float,
  val id: BookId,
  val remainingTime: String,
  val series: String? = null,
  /** A server book that isn't downloaded while the server can't be reached. */
  val unavailable: Boolean = false,
  val download: DownloadBadge? = null,
  val hidden: Boolean = false,
)

@Immutable
sealed interface DownloadBadge {
  data class Running(
    val progress: Float,
  ) : DownloadBadge

  data object Failed : DownloadBadge
}

internal fun AudioSiloDownloadState?.badge(): DownloadBadge? =
  when (this) {
    is AudioSiloDownloadState.Downloading -> DownloadBadge.Running(progress ?: 0F)
    AudioSiloDownloadState.Failed -> DownloadBadge.Failed
    AudioSiloDownloadState.Downloaded,
    AudioSiloDownloadState.NotDownloaded,
    null -> null
  }

@Immutable
internal data class ServerBookStates(
  val unavailable: Set<BookId>,
  val downloads: Map<BookId, AudioSiloDownloadState>?,
)

@Composable
internal fun rememberServerBookStates(
  audioSiloLibrary: AudioSiloLibrary,
  audioSiloDownloads: AudioSiloDownloads,
): ServerBookStates {
  val unavailable = remember {
    audioSiloLibrary.unavailableBooks
  }
    .collectAsState(initial = emptySet())
    .value
  val downloads = remember { audioSiloDownloads.states }.collectAsState(initial = null).value
  return ServerBookStates(unavailable, downloads)
}

internal fun Book.toItemViewState(serverStates: ServerBookStates) =
  toItemViewState(
    unavailable = id in serverStates.unavailable,
    download = serverStates.downloads?.get(id).badge(),
  )

internal fun Book.toItemViewState(
  unavailable: Boolean = false,
  download: DownloadBadge? = null,
) =
  BookOverviewItemViewState(
    name = name,
    author = author,
    cover = coverUrl,
    id = id,
    progress = progress(),
    remainingTime = formatTime(duration - position),
    series = seriesLine,
    unavailable = unavailable,
    download = download,
    hidden = custom.hidden,
  )

internal fun Book.progress(): Float {
  val globalPosition = position
  val totalDuration = duration
  if (totalDuration == 0L) return 0F
  val progress = globalPosition.toFloat() / totalDuration.toFloat()
  if (progress < 0F) {
    Logger.w("Negative progress: position=$globalPosition, duration=$totalDuration")
  }
  return progress.coerceIn(0F, 1F)
}
