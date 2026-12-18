package voice.core.audiosilo.download

import android.content.Context
import androidx.core.net.toUri
import androidx.media3.database.StandaloneDatabaseProvider
import androidx.media3.datasource.DataSource
import androidx.media3.datasource.ResolvingDataSource
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.NoOpCacheEvictor
import androidx.media3.datasource.cache.SimpleCache
import androidx.media3.datasource.okhttp.OkHttpDataSource
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.BindingContainer
import dev.zacsweers.metro.ContributesTo
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.IntoMap
import dev.zacsweers.metro.Provides
import dev.zacsweers.metro.SingleIn
import dev.zacsweers.metro.StringKey
import java.io.File
import java.io.IOException
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.runBlocking
import okhttp3.HttpUrl.Companion.toHttpUrlOrNull
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.audioSiloStreamRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.AUDIOSILO_SCHEME
import voice.core.playback.di.RemoteMediaDataSource

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloMedia(
  context: Context,
  http: AudioSiloHttp,
  private val accountStore: AudioSiloAccountStore,
) {

  private val databaseProvider = StandaloneDatabaseProvider(context)

  val cache =
    SimpleCache(
      File(context.noBackupFilesDir, "audiosilo/downloads"),
      NoOpCacheEvictor(),
      databaseProvider,
    )

  private val upstream: DataSource.Factory =
    ResolvingDataSource.Factory(
      OkHttpDataSource.Factory(http.authenticatedClient),
    ) { dataSpec ->
      val stream = audioSiloStreamRef(dataSpec.uri.toString()) ?: return@Factory dataSpec
      val account =
        runBlocking { accountStore.data.first() } ?: throw IOException("Not signed in to AudioSilo")
      val baseUrl =
        account.serverUrl.toHttpUrlOrNull() ?: throw IOException("Invalid AudioSilo server URL")
      val streamUrl =
        baseUrl
          .newBuilder()
          .addPathSegments("api/v1/libraries/${stream.libraryId}/stream")
          .addQueryParameter("path", stream.fileRelPath)
          .build()
          .toString()
          .toUri()
      dataSpec.withUri(streamUrl)
    }

  val playbackDataSourceFactory: DataSource.Factory =
    CacheDataSource.Factory()
      .setCache(cache)
      .setUpstreamDataSourceFactory(upstream)
      .setCacheWriteDataSinkFactory(null)
      .setFlags(CacheDataSource.FLAG_IGNORE_CACHE_ON_ERROR)

  val downloadDataSourceFactory: CacheDataSource.Factory =
    CacheDataSource.Factory().setCache(cache).setUpstreamDataSourceFactory(upstream)
}

@BindingContainer
@ContributesTo(AppScope::class)
object AudioSiloMediaModule {

  @Provides
  @IntoMap
  @StringKey(AUDIOSILO_SCHEME)
  @RemoteMediaDataSource
  private fun remoteMediaDataSourceFactory(media: AudioSiloMedia): DataSource.Factory =
    media.playbackDataSourceFactory
}
