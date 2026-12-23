package voice.core.audiosilo.sync

import io.mockk.mockk
import io.mockk.verify
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import voice.core.audiosilo.AudioSiloBookEdit
import voice.core.audiosilo.AudioSiloEdit
import voice.core.audiosilo.MemoryDataStore
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.http.AudioSiloHttp

class AudioSiloBookUpdateTest {

  private val server = MockWebServer()

  @BeforeTest
  fun setUp() {
    server.start()
  }

  @AfterTest
  fun tearDown() {
    server.close()
  }

  private fun accountStore() =
    AudioSiloAccountStore(
      MemoryDataStore(
        AudioSiloAccountData(
          serverUrl = server.url("/").toString(),
          serverName = "AudioSilo",
          serverId = "s1",
          userId = 1L,
          username = "alex",
          token = "tok",
          libraryIds = listOf(4L),
        ),
      ),
    )

  @Test
  fun `updateBook sends PATCH with edited fields and triggers sync`() = runTest {
    server.enqueue(MockResponse(code = 200, body = "{}"))
    val accountStore = accountStore()
    val sync = mockk<AudioSiloSync>(relaxUnitFun = true)
    val update =
      AudioSiloBookUpdate(
        accountStore = accountStore,
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        sync = sync,
      )
    val bookId = audioSiloBookId(libraryId = 4L, relPath = "Author/Book")

    val result =
      update.updateBook(
        bookId,
        AudioSiloBookEdit(title = "New Title", series = "New Series", part = "2"),
      )

    assertEquals(AudioSiloEdit.Saved, result)
    verify { sync.sync(force = true) }
    val req = server.takeRequest()
    assertEquals("PATCH", req.method)
    assertEquals("/api/v1/admin/libraries/4/book?path=Author%2FBook", req.target)
    assertEquals("Bearer tok", req.headers["Authorization"])
  }

  @Test
  fun `uploadCover sends PUT with jpeg body and handles 403`() = runTest {
    server.enqueue(MockResponse(code = 403, body = "{}"))
    val accountStore = accountStore()
    val sync = mockk<AudioSiloSync>(relaxUnitFun = true)
    val update =
      AudioSiloBookUpdate(
        accountStore = accountStore,
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        sync = sync,
      )
    val bookId = audioSiloBookId(libraryId = 4L, relPath = "Author/Book")

    val result = update.uploadCover(bookId, byteArrayOf(1, 2, 3))

    assertEquals(AudioSiloEdit.NotAllowed, result)
    val req = server.takeRequest()
    assertEquals("PUT", req.method)
    assertEquals("/api/v1/admin/libraries/4/cover?path=Author%2FBook", req.target)
    assertEquals("Bearer tok", req.headers["Authorization"])
  }
}
