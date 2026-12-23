package voice.core.audiosilo.sync

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlinx.coroutines.flow.flowOf
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import voice.core.audiosilo.MemoryDataStore
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.account.AudioSiloSyncedHistoryState
import voice.core.audiosilo.account.AudioSiloSyncedHistoryStore
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.ListeningSession
import voice.core.data.repo.ListeningStatsRepo

class AudioSiloHistorySyncTest {

  private val server = MockWebServer()

  @BeforeTest
  fun setUp() {
    server.start()
  }

  @AfterTest
  fun tearDown() {
    server.close()
  }

  @Test
  fun `pushes unsynced local sessions and pulls non-overlapping remote history`() = runTest {
    server.enqueue(MockResponse(code = 200, body = "{}"))
    server.enqueue(
      MockResponse(
        code = 200,
        body =
          """{"history":[{"id":42,"library_id":5,"path":"Author/RemoteBook","from_pos":0.0,"to_pos":300.0,"started_at":"2026-01-02T10:00:00Z","ended_at":"2026-01-02T10:05:00Z"}]}""",
      ),
    )

    val localBookId = audioSiloBookId(libraryId = 5L, relPath = "Author/LocalBook")
    val remoteBookId = audioSiloBookId(libraryId = 5L, relPath = "Author/RemoteBook")
    val localSession =
      ListeningSession(
        id = 1L,
        bookId = localBookId,
        startedAtMillis = 1_767_340_800_000L,
        endedAtMillis = 1_767_340_860_000L,
        listenedMillis = 60_000L,
        audioMillis = 60_000L,
        utcOffsetSeconds = 0,
        reachedEnd = false,
      )
    val statsRepo = mockk<ListeningStatsRepo>(relaxUnitFun = true)
    coEvery { statsRepo.sessions() } returns flowOf(listOf(localSession))
    coEvery { statsRepo.save(any()) } returns 2L

    val account =
      AudioSiloAccountData(
        serverUrl = server.url("/").toString(),
        serverName = "AudioSilo",
        serverId = "s1",
        userId = 1L,
        username = "alex",
        token = "tok",
        libraryIds = listOf(5L),
      )
    val accountStore = AudioSiloAccountStore(MemoryDataStore(account))
    val historyStore = AudioSiloSyncedHistoryStore(MemoryDataStore(AudioSiloSyncedHistoryState()))

    val sync =
      AudioSiloHistorySync(
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        listeningStatsRepo = statsRepo,
        syncedHistoryStore = historyStore,
      )

    val _ = sync.sync(account)

    val pushReq = server.takeRequest()
    assertEquals("POST", pushReq.method)
    assertEquals("/api/v1/me/listening/sync", pushReq.target)
    assertEquals("Bearer tok", pushReq.headers["Authorization"])

    val pullReq = server.takeRequest()
    assertEquals("GET", pullReq.method)
    assertEquals("/api/v1/me/history?limit=200", pullReq.target)
    assertEquals("Bearer tok", pullReq.headers["Authorization"])

    coVerify(exactly = 1) {
      val _ =
        statsRepo.save(
          match {
            it.bookId == remoteBookId && it.listenedMillis == 300_000L && it.audioMillis == 300_000L
          },
        )
    }
  }
}
