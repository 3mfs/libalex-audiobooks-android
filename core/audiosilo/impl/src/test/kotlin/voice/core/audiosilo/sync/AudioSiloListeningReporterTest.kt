package voice.core.audiosilo.sync

import io.mockk.coEvery
import io.mockk.mockk
import kotlin.test.AfterTest
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.time.Instant
import kotlinx.coroutines.test.runTest
import mockwebserver3.MockResponse
import mockwebserver3.MockWebServer
import okhttp3.OkHttpClient
import voice.core.audiosilo.MemoryDataStore
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloChapterId
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.Book
import voice.core.data.BookContent
import voice.core.data.BookMetadata
import voice.core.data.Chapter
import voice.core.data.CustomMetadata
import voice.core.data.repo.BookRepository
import voice.core.data.store.CurrentBookStore
import voice.core.playback.PlayerController
import voice.core.playback.playstate.PlayStateManager

class AudioSiloListeningReporterTest {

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
  fun `report posts listening sync event with bearer token`() = runTest {
    server.enqueue(MockResponse(code = 200, body = "{}"))
    val id = audioSiloBookId(libraryId = 2L, relPath = "Author/Book")
    val chapterId = audioSiloChapterId(libraryId = 2L, fileRelPath = "Author/Book/ch1.m4b", seq = 0)
    val book =
      Book(
        content =
          BookContent(
            id = id,
            playbackSpeed = 1.5F,
            skipSilence = false,
            isActive = true,
            lastPlayedAt = Instant.fromEpochMilliseconds(1_000L),
            addedAt = Instant.fromEpochMilliseconds(1_000L),
            chapters = listOf(chapterId),
            currentChapter = chapterId,
            positionInChapter = 0L,
            gain = 0F,
            metadata =
              BookMetadata(
                name = "Book",
                author = "Author",
                album = null,
                title = "Book",
                genre = null,
                narrator = null,
                series = null,
                part = null,
                cover = null,
                fileLastModified = null,
              ),
            serverLibraryId = "2",
          ),
        chapters =
          listOf(
            Chapter(
              id = chapterId,
              name = "Ch 1",
              duration = 60_000L,
              fileLastModified = Instant.fromEpochMilliseconds(1_000L),
              markData = emptyList(),
              fileSize = 1024L,
            ),
          ),
        custom = CustomMetadata(id),
      )

    val accountStore =
      AudioSiloAccountStore(
        MemoryDataStore(
          AudioSiloAccountData(
            serverUrl = server.url("/").toString(),
            serverName = "AudioSilo",
            serverId = "s1",
            userId = 1L,
            username = "alex",
            token = "tok",
            libraryIds = listOf(2L),
          ),
        ),
      )
    val bookRepo = mockk<BookRepository>()
    coEvery { bookRepo.get(id) } returns book

    val reporter =
      AudioSiloListeningReporter(
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        accountStore = accountStore,
        currentBookStore = CurrentBookStore(MemoryDataStore(id)),
        bookRepository = bookRepo,
        playStateManager = PlayStateManager(),
        playerController = mockk<PlayerController>(relaxed = true),
      )

    reporter.report(
      bookId = id,
      fromPosSec = 10.0,
      toPosSec = 40.0,
      listenedMs = 30_000L,
      startedAt = "2026-01-01T00:00:00Z",
      endedAt = "2026-01-01T00:00:30Z",
    )

    val req = server.takeRequest()
    assertEquals("POST", req.method)
    assertEquals("/api/v1/me/listening/sync", req.target)
    assertEquals("Bearer tok", req.headers["Authorization"])
  }
}
