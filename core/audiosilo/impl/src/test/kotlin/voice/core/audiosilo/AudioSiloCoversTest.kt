package voice.core.audiosilo

import androidx.test.core.app.ApplicationProvider
import androidx.test.ext.junit.runners.AndroidJUnit4
import coil3.ImageLoader
import coil3.fetch.SourceFetchResult
import coil3.request.Options
import coil3.toUri
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.withContext
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.Headers.Companion.headersOf
import okhttp3.OkHttpClient
import org.junit.runner.RunWith
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.http.AudioSiloHttp

@RunWith(AndroidJUnit4::class)
class AudioSiloCoversTest {

  private lateinit var server: MockWebServer
  private lateinit var imageLoader: ImageLoader

  @BeforeTest
  fun setUp() {
    server = MockWebServer()
    server.start()
    imageLoader = ImageLoader.Builder(ApplicationProvider.getApplicationContext()).build()
  }

  @AfterTest
  fun tearDown() {
    server.close()
  }

  @Test
  fun `cover request includes bearer token`() = runTest {
    server.enqueue(
      MockResponse(
        code = 200,
        headers = headersOf("Content-Type", "image/jpeg"),
        body = "jpeg-bytes",
      ),
    )
    val accountStore =
      AudioSiloAccountStore(
        MemoryDataStore(
          AudioSiloAccountData(
            serverUrl = server.url("/").toString(),
            serverName = "AudioSilo",
            serverId = "server-1",
            userId = 1L,
            username = "alex",
            token = "secret-token",
            libraryIds = listOf(4L),
          ),
        ),
      )
    val covers = AudioSiloCovers(accountStore, AudioSiloHttp(accountStore, OkHttpClient()))
    val bookUri = "${audioSiloBookId(libraryId = 4L, relPath = "Author/Book").value}/cover?ts=123"
    val fetcher =
      covers.create(
        data = bookUri.toUri(),
        options = Options(ApplicationProvider.getApplicationContext()),
        imageLoader = imageLoader,
      )!!

    val result = withContext(Dispatchers.IO) { fetcher.fetch() } as SourceFetchResult
    result.source.close()

    val recorded = server.takeRequest()
    assertEquals("/api/v1/libraries/4/cover?path=Author%2FBook", recorded.target)
    assertEquals("Bearer secret-token", recorded.headers["Authorization"])
  }
}
