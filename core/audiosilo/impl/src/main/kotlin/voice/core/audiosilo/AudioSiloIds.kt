package voice.core.audiosilo

import java.net.URLDecoder
import java.net.URLEncoder
import java.nio.charset.StandardCharsets
import voice.core.data.AUDIOSILO_SCHEME
import voice.core.data.BookId
import voice.core.data.ChapterId

internal data class AudioSiloBookRef(
  val libraryId: Long,
  val relPath: String,
)

internal data class AudioSiloStreamRef(
  val libraryId: Long,
  val fileRelPath: String,
)

internal fun audioSiloBookId(
  libraryId: Long,
  relPath: String,
): BookId =
  BookId(
    "$AUDIOSILO_SCHEME://book/$libraryId/${URLEncoder.encode(relPath, StandardCharsets.UTF_8.name())}",
  )

internal val BookId.audioSiloRef: AudioSiloBookRef?
  get() {
    val prefix = "$AUDIOSILO_SCHEME://book/"
    if (!value.startsWith(prefix)) return null
    val rest = value.removePrefix(prefix)
    val slash = rest.indexOf('/')
    if (slash <= 0) return null
    val libraryId = rest.substring(0, slash).toLongOrNull() ?: return null
    val encodedPath = rest.substring(slash + 1)
    val relPath = URLDecoder.decode(encodedPath, StandardCharsets.UTF_8.name())
    return AudioSiloBookRef(libraryId, relPath)
  }

internal fun audioSiloChapterId(
  libraryId: Long,
  fileRelPath: String,
  seq: Int,
): ChapterId =
  ChapterId(
    "$AUDIOSILO_SCHEME://stream/$libraryId/${URLEncoder.encode(fileRelPath, StandardCharsets.UTF_8.name())}?seq=$seq",
  )

internal fun audioSiloStreamRef(uriString: String): AudioSiloStreamRef? {
  val prefix = "$AUDIOSILO_SCHEME://stream/"
  if (!uriString.startsWith(prefix)) return null
  val rest = uriString.removePrefix(prefix).substringBefore('?')
  val slash = rest.indexOf('/')
  if (slash <= 0) return null
  val libraryId = rest.substring(0, slash).toLongOrNull() ?: return null
  val encodedPath = rest.substring(slash + 1)
  val fileRelPath = URLDecoder.decode(encodedPath, StandardCharsets.UTF_8.name())
  return AudioSiloStreamRef(libraryId, fileRelPath)
}
