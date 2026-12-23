package voice.core.audiosilo.sync

import io.mockk.coEvery
import io.mockk.coVerify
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
import voice.core.audiosilo.account.AudioSiloSyncedBookmarksStore
import voice.core.audiosilo.api.AudioSiloBookmark
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloChapterId
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.Book
import voice.core.data.BookContent
import voice.core.data.BookMetadata
import voice.core.data.Bookmark
import voice.core.data.Chapter
import voice.core.data.CustomMetadata
import voice.core.data.repo.BookRepository
import voice.core.data.repo.BookmarkRepo

class AudioSiloBookmarkSyncTest {

  private val server = MockWebServer()

  @BeforeTest
  fun setUp() {
    server.start()
  }

  @AfterTest
  fun tearDown() {
    server.close()
  }

  private fun book(): Book {
    val id = audioSiloBookId(libraryId = 3L, relPath = "Author/Book")
    val chapterId = audioSiloChapterId(libraryId = 3L, fileRelPath = "Author/Book/ch1.m4b", seq = 0)
    val chapter =
      Chapter(
        id = chapterId,
        name = "Chapter 1",
        duration = 60_000L,
        fileLastModified = Instant.fromEpochMilliseconds(1_000L),
        markData = emptyList(),
        fileSize = 1024L,
      )
    return Book(
      content =
        BookContent(
          id = id,
          playbackSpeed = 1F,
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
          serverLibraryId = "3",
        ),
      chapters = listOf(chapter),
      custom = CustomMetadata(id),
    )
  }

  @Test
  fun `pushes local bookmark and pulls remote bookmark`() = runTest {
    server.enqueue(
      MockResponse(
        code = 201,
        body =
          """{"id":99,"library_id":3,"path":"Author/Book","position":15.0,"note":"","label":"Local note","created_at":"2026-01-01T00:00:00Z"}""",
      ),
    )

    val book = book()
    val localBookmark =
      Bookmark(
        bookId = book.id,
        chapterId = book.chapters.first().id,
        title = "Local note",
        time = 15_000L,
        addedAt = Instant.fromEpochMilliseconds(2_000L),
        id = Bookmark.Id.random(),
      )
    val bookmarkRepo = mockk<BookmarkRepo>(relaxUnitFun = true)
    coEvery { bookmarkRepo.bookmarks(book.content) } returns listOf(localBookmark)

    val account =
      AudioSiloAccountData(
        serverUrl = server.url("/").toString(),
        serverName = "AudioSilo",
        serverId = "s1",
        userId = 1L,
        username = "alex",
        token = "tok",
        libraryIds = listOf(3L),
      )
    val accountStore = AudioSiloAccountStore(MemoryDataStore(account))
    val syncedStore = AudioSiloSyncedBookmarksStore(MemoryDataStore(emptyMap()))
    val bookRepository = mockk<BookRepository>()
    coEvery { bookRepository.all() } returns listOf(book)

    val sync =
      AudioSiloBookmarkSync(
        http = AudioSiloHttp(accountStore, OkHttpClient()),
        bookRepository = bookRepository,
        bookmarkRepo = bookmarkRepo,
        syncedBookmarksStore = syncedStore,
      )

    val remoteBookmark =
      AudioSiloBookmark(
        id = 12L,
        libraryId = 3L,
        path = "Author/Book",
        position = 30.0,
        label = "Remote note",
        createdAt = "2026-01-01T00:01:00Z",
      )

    sync.sync(account, listOf(remoteBookmark))

    coVerify {
      bookmarkRepo.addBookmark(match { it.title == "Remote note" && it.time == 30_000L })
    }
    val req = server.takeRequest()
    assertEquals("POST", req.method)
    assertEquals("/api/v1/libraries/3/bookmarks?path=Author%2FBook", req.target)
    assertEquals("Bearer tok", req.headers["Authorization"])
  }
}
