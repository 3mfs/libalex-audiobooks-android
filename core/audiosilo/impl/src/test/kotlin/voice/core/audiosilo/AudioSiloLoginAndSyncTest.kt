package voice.core.audiosilo

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertIs
import kotlin.test.assertNotNull
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import org.junit.After
import org.junit.Before
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.account.AudioSiloSyncedProgress
import voice.core.audiosilo.account.AudioSiloSyncedProgressStore
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.audiosilo.login.AudioSiloLoginImpl
import voice.core.data.isAudioSilo
import voice.core.data.isRemote

class AudioSiloLoginAndSyncTest {

  private val server = MockWebServer()

  @Before
  fun setUp() {
    server.start()
  }

  @After
  fun tearDown() {
    server.close()
  }

  @Test
  fun `audioSiloBookId round-trips libraryId and relPath`() {
    val id = audioSiloBookId(42L, "Author Name/Book Title")
    assertEquals(true, id.isAudioSilo)
    assertEquals(true, id.isRemote)
    val parsed = id.audioSiloRef
    assertNotNull(parsed)
    assertEquals(42L, parsed.libraryId)
    assertEquals("Author Name/Book Title", parsed.relPath)
  }

  @Test
  fun `findServer, login, and preview succeed against MockWebServer`() = runTest {
    server.enqueue(
      MockResponse(
        code = 200,
        body =
          """{"name":"Home Silo","server_id":"s1","version":"2.8.0","api":"v1","auth":{"methods":["password"]}}""",
      ),
    )
    server.enqueue(
      MockResponse(
        code = 200,
        body = """{"token":"tok-123","user":{"id":1,"username":"matt"},"server_id":"s1"}""",
      ),
    )
    server.enqueue(
      MockResponse(
        code = 200,
        body =
          """{"libraries":[{"id":7,"name":"Audiobooks","kind":"books","sort_order":0},{"id":8,"name":"Podcasts","kind":"podcasts","sort_order":1}]}""",
      ),
    )

    val accountStore = AudioSiloAccountStore(MemoryDataStore<AudioSiloAccountData?>(null))
    val login =
      AudioSiloLoginImpl(
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        accountStore = accountStore,
        syncedProgressStore =
          AudioSiloSyncedProgressStore(
            MemoryDataStore<Map<String, AudioSiloSyncedProgress>>(emptyMap()),
          ),
        sync = io.mockk.mockk(relaxed = true),
        downloads = io.mockk.mockk(relaxed = true),
        bookRepository = io.mockk.mockk(relaxed = true),
        contentRepo = io.mockk.mockk(relaxed = true),
      )

    val found = assertIs<FindAudioSiloResult.Found>(login.findServer(server.url("/").toString()))
    assertEquals("Home Silo", found.server.name)

    val loggedIn =
      assertIs<AudioSiloLoginResult.Success>(login.login(found.server, "matt", "secret"))
    val preview = login.preview(loggedIn.login)
    assertNotNull(preview)
    assertEquals(1, preview.libraries.size)
    assertEquals("Audiobooks", preview.libraries.single().name)
  }
}
