package voice.core.audiobookshelf.sync

import dev.zacsweers.metro.Inject
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.serialization.SerializationException
import kotlinx.serialization.json.jsonPrimitive
import kotlinx.serialization.json.contentOrNull
import kotlinx.serialization.json.jsonArray
import kotlinx.serialization.json.jsonObject
import okhttp3.MediaType.Companion.toMediaType
import okhttp3.MultipartBody
import okhttp3.RequestBody.Companion.toRequestBody
import retrofit2.HttpException
import voice.core.audiobookshelf.ServerBookEdit
import voice.core.audiobookshelf.ServerEdit
import voice.core.audiobookshelf.ServerMetadata
import voice.core.audiobookshelf.account.AccountStore
import voice.core.audiobookshelf.api.AbsAuthor
import voice.core.audiobookshelf.api.AbsSeries
import voice.core.audiobookshelf.api.AudiobookshelfApi
import voice.core.audiobookshelf.api.BatchGetRequest
import voice.core.audiobookshelf.api.MediaUpdate
import voice.core.audiobookshelf.api.MetadataUpdate
import voice.core.audiobookshelf.http.AudiobookshelfHttp
import voice.core.audiobookshelf.itemId
import voice.core.data.BookId
import voice.core.data.repo.BookRepository
import voice.core.logging.api.Logger

@Inject
internal class ServerBookUpdate(
  private val http: AudiobookshelfHttp,
  private val accountStore: AccountStore,
  private val bookRepository: BookRepository,
) {

  suspend fun searchMetadata(title: String, author: String, provider: String): List<ServerMetadata>? {
    val account = accountStore.data.first()?.takeUnless { it.needsLogin } ?: return null
    return try {
      http.authenticatedApi(account.serverUrl).searchBooks(title, author.ifBlank { null }, provider).map { item ->
        fun text(key: String) = item[key]?.let { runCatching { it.jsonPrimitive.contentOrNull }.getOrNull() }?.takeIf { it.isNotBlank() }
        val series = item["series"]?.let { runCatching { it.jsonArray.firstOrNull()?.jsonObject }.getOrNull() }
        ServerMetadata(
          title = text("title").orEmpty(), author = text("author").orEmpty(), narrator = text("narrator"),
          subtitle = text("subtitle"), description = text("description"), publisher = text("publisher"),
          publishedYear = text("publishedYear"), isbn = text("isbn"), asin = text("asin"), language = text("language"),
          genres = item["genres"]?.let { runCatching { it.jsonArray.mapNotNull { value -> value.jsonPrimitive.contentOrNull?.takeIf(String::isNotBlank) }.takeIf { it.isNotEmpty() } }.getOrNull() },
          series = series?.get("series")?.jsonPrimitive?.contentOrNull,
          part = series?.get("sequence")?.jsonPrimitive?.contentOrNull, cover = text("cover"),
        )
      }
    } catch (_: IOException) { null } catch (_: HttpException) { null } catch (_: SerializationException) { null }
  }

  suspend fun uploadCover(bookId: BookId, jpeg: ByteArray): ServerEdit {
    val itemId = bookId.itemId ?: return ServerEdit.Failed
    val account = accountStore.data.first()?.takeUnless { it.needsLogin } ?: return ServerEdit.Failed
    return try {
      val body = MultipartBody.Part.createFormData("cover", "cover.jpg", jpeg.toRequestBody("image/jpeg".toMediaType()))
      val response = http.authenticatedApi(account.serverUrl).uploadCover(itemId, body)
      when {
        response.isSuccessful && response.body()?.success == true -> ServerEdit.Saved
        response.code() == 403 -> ServerEdit.NotAllowed
        else -> ServerEdit.Failed
      }
    } catch (_: IOException) {
      ServerEdit.Unreachable
    } catch (_: SerializationException) {
      ServerEdit.Failed
    }
  }

  suspend fun update(
    bookId: BookId,
    edit: ServerBookEdit,
  ): ServerEdit {
    val itemId = bookId.itemId ?: return ServerEdit.Failed
    val account =
      accountStore.data.first()?.takeUnless { it.needsLogin } ?: return ServerEdit.Failed
    val title = edit.title?.trim()?.takeIf { it.isNotEmpty() }
    // Voice shows the authors of a server book joined by commas
    val authors = edit.author?.split(",")?.map { it.trim() }?.filter { it.isNotEmpty() }
    return try {
      val api = http.authenticatedApi(account.serverUrl)
      val series =
        edit.series?.let {
          series(api, itemId, bookId, name = it, part = edit.part.orEmpty())
            ?: return ServerEdit.Failed
        }
      val response =
        api.updateMedia(
          itemId,
          MediaUpdate(MetadataUpdate(
            title = title, authors = authors?.map(::AbsAuthor), series = series,
            narrators = edit.metadata?.narrator?.let { listOf(it) }, subtitle = edit.metadata?.subtitle,
            description = edit.metadata?.description, publisher = edit.metadata?.publisher,
            publishedYear = edit.metadata?.publishedYear, genres = edit.metadata?.genres,
            isbn = edit.metadata?.isbn, asin = edit.metadata?.asin, language = edit.metadata?.language,
          )),
        )
      when {
        response.isSuccessful -> {
          bookRepository.updateBook(bookId) { content ->
            var metadata = content.metadata
            if (title != null) metadata = metadata.copy(name = title)
            if (authors != null)
              metadata = metadata.copy(author = authors.joinToString().ifEmpty { null })
            edit.metadata?.narrator?.let { metadata = metadata.copy(narrator = it) }
            edit.metadata?.genres?.let { metadata = metadata.copy(genre = it.joinToString(", ")) }
            if (series != null) {
              val first = series.firstOrNull()
              metadata = metadata.copy(series = first?.name, part = first?.sequence)
            }
            content.copy(metadata = metadata)
          }
          ServerEdit.Saved
        }
        response.code() == 403 -> ServerEdit.NotAllowed
        else -> {
          Logger.w("Could not save the book: HTTP ${response.code()}")
          ServerEdit.Failed
        }
      }
    } catch (_: IOException) {
      ServerEdit.Unreachable
    } catch (e: HttpException) {
      Logger.w(e, "Could not read the book from the server: HTTP ${e.code()}")
      ServerEdit.Failed
    } catch (e: SerializationException) {
      Logger.w(e, "The server answered in an unexpected way")
      ServerEdit.Failed
    }
  }

  private suspend fun series(
    api: AudiobookshelfApi,
    itemId: String,
    bookId: BookId,
    name: String,
    part: String,
  ): List<AbsSeries>? {
    val trimmed = name.trim().takeIf { it.isNotEmpty() }
    val edited = trimmed?.let { AbsSeries(it, sequence = part.trim().takeIf(String::isNotEmpty)) }
    // Voice shows only one series, and the server would drop the others if they were left out
    val item = api.items(BatchGetRequest(listOf(itemId))).libraryItems.singleOrNull() ?: return null
    val current = item.media.metadata.series.orEmpty()
    // only the series the listener saw is theirs to replace, not one the server got since the last
    // sync
    val shown = bookRepository.get(bookId)?.content?.metadata?.series
    val replaced = current.firstOrNull { it.name.equals(shown, ignoreCase = true) }
    val others = current.filter { it != replaced && !it.name.equals(trimmed, ignoreCase = true) }
    return listOfNotNull(edited) + others
  }
}
