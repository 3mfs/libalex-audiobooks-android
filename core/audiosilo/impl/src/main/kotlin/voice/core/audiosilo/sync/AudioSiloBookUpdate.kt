package voice.core.audiosilo.sync

import dev.zacsweers.metro.Inject
import java.io.IOException
import kotlinx.coroutines.flow.first
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.RequestBody.Companion.toRequestBody
import voice.core.audiosilo.AudioSiloBookEdit
import voice.core.audiosilo.AudioSiloEdit
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.api.AudioSiloAdminEditBookRequest
import voice.core.audiosilo.audioSiloRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.BookId

@Inject
internal class AudioSiloBookUpdate(
  private val accountStore: AudioSiloAccountStore,
  private val http: AudioSiloHttp,
  private val sync: AudioSiloSync,
) {

  suspend fun updateBook(
    bookId: BookId,
    edit: AudioSiloBookEdit,
  ): AudioSiloEdit {
    val account = accountStore.data.first() ?: return AudioSiloEdit.Failed
    val ref = bookId.audioSiloRef ?: return AudioSiloEdit.Failed
    val set =
      buildMap {
        edit.title?.let { put("title", it) }
        edit.author?.let { put("author", it) }
        edit.series?.let { put("series", it) }
        edit.part?.let { put("series_index", it) }
      }
    if (set.isEmpty()) return AudioSiloEdit.Saved
    val response =
      try {
        http
          .authenticatedApi(account.serverUrl)
          .adminEditBook(
            libraryId = ref.libraryId,
            path = ref.relPath,
            body = AudioSiloAdminEditBookRequest(set = set),
          )
      } catch (_: IOException) {
        return AudioSiloEdit.Unreachable
      }
    return handleResponse(response.code(), accountStore)
  }

  suspend fun uploadCover(
    bookId: BookId,
    jpeg: ByteArray,
  ): AudioSiloEdit {
    val account = accountStore.data.first() ?: return AudioSiloEdit.Failed
    val ref = bookId.audioSiloRef ?: return AudioSiloEdit.Failed
    val body = jpeg.toRequestBody("image/jpeg".toMediaType())
    val response =
      try {
        http
          .authenticatedApi(account.serverUrl)
          .adminSetCover(
            libraryId = ref.libraryId,
            path = ref.relPath,
            image = body,
          )
      } catch (_: IOException) {
        return AudioSiloEdit.Unreachable
      }
    return handleResponse(response.code(), accountStore)
  }

  private suspend fun handleResponse(
    code: Int,
    accountStore: AudioSiloAccountStore,
  ): AudioSiloEdit =
    when (code) {
      in 200..299 -> {
        sync.sync(force = true)
        AudioSiloEdit.Saved
      }
      401 -> {
        accountStore.updateData { it?.copy(needsLogin = true) }
        AudioSiloEdit.NotAllowed
      }
      403 -> AudioSiloEdit.NotAllowed
      else -> AudioSiloEdit.Failed
    }
}
