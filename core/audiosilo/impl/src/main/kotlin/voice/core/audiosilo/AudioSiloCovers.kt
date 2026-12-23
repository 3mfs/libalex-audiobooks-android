package voice.core.audiosilo

import coil3.ImageLoader
import coil3.Uri
import coil3.fetch.Fetcher
import coil3.fetch.SourceFetchResult
import coil3.network.okhttp.OkHttpNetworkFetcherFactory
import coil3.request.Options
import coil3.toUri
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesIntoSet
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.binding
import java.io.IOException
import kotlinx.coroutines.flow.first
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.AUDIOSILO_SCHEME
import voice.core.data.BookId

@ContributesIntoSet(AppScope::class, binding = binding<Fetcher.Factory<Uri>>())
@Inject
public class AudioSiloCovers
internal constructor(
  private val accountStore: AudioSiloAccountStore,
  private val http: AudioSiloHttp,
) : Fetcher.Factory<Uri> {

  private val networkFetcherFactory = OkHttpNetworkFetcherFactory(callFactory = { http.authenticatedClient })

  override fun create(
    data: Uri,
    options: Options,
    imageLoader: ImageLoader,
  ): Fetcher? {
    if (data.scheme != AUDIOSILO_SCHEME || data.authority != "book") return null
    val rawBookUri = data.toString().substringBeforeLast("/cover")
    val ref = BookId(rawBookUri).audioSiloRef ?: return null
    val libraryId = ref.libraryId
    val relPath = ref.relPath
    val cacheOptions = options.copy(diskCacheKey = options.diskCacheKey ?: data.toString())
    return Fetcher {
      val serverUrl = accountStore.data.first()?.serverUrl ?: throw IOException("Signed out")
      val baseUrl = serverUrl.toHttpUrlOrNull() ?: throw IOException("Invalid server URL")
      val url =
        baseUrl
          .newBuilder()
          .addPathSegments("api/v1/libraries/$libraryId/cover")
          .addQueryParameter("path", relPath)
          .build()
          .toString()
          .toUri()
      val result = networkFetcherFactory.create(url, cacheOptions, imageLoader)?.fetch()
      if (result is SourceFetchResult && result.mimeType?.startsWith("image/") != true) {
        result.source.close()
        imageLoader.diskCache?.remove(cacheOptions.diskCacheKey!!)
        throw IOException("The server sent no image")
      }
      result
    }
  }
}
