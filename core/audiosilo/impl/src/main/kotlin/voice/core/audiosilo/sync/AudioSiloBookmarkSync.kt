package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Instant
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import retrofit2.Response
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloSyncedBookmarksStore
import voice.core.audiosilo.api.AudioSiloAddBookmarkRequest
import voice.core.audiosilo.api.AudioSiloApi
import voice.core.audiosilo.api.AudioSiloBookmark
import voice.core.audiosilo.api.AudioSiloEditBookmarkRequest
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloRef
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.data.Book
import voice.core.data.Bookmark
import voice.core.data.isAudioSilo
import voice.core.data.markForPosition
import voice.core.data.repo.BookRepository
import voice.core.data.repo.BookmarkRepo

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloBookmarkSync(
  private val http: AudioSiloHttp,
  private val bookRepository: BookRepository,
  private val bookmarkRepo: BookmarkRepo,
  private val syncedBookmarksStore: AudioSiloSyncedBookmarksStore,
) {

  private val mutex = Mutex()

  suspend fun sync(
    account: AudioSiloAccountData,
    serverBookmarks: List<AudioSiloBookmark>,
    books: List<Book>? = null,
  ) = mutex.withLock {
    val api = http.authenticatedApi(account.serverUrl)
    val remoteBooks = (books ?: bookRepository.all()).filter { it.id.isAudioSilo }
    val serverByBook =
      serverBookmarks.groupBy { audioSiloBookId(it.libraryId, it.path).value }
    val synced = syncedBookmarksStore.data.first().toMutableMap()
    try {
      remoteBooks.forEach { book ->
        syncBook(api, book, serverByBook[book.id.value].orEmpty(), synced)
      }
    } catch (_: IOException) {} finally {
      syncedBookmarksStore.updateData { synced.toMap() }
    }
  }

  private suspend fun syncBook(
    api: AudioSiloApi,
    book: Book,
    server: List<AudioSiloBookmark>,
    synced: MutableMap<String, String>,
  ) {
    val ref = book.id.audioSiloRef ?: return
    val local = bookmarkRepo.bookmarks(book.content).associateBy { key(book.id.value, book.secondOf(it)) }
    val onServer = server.associateBy { key(book.id.value, it.position.toLong()) }

    onServer.forEach { (key, bookmark) ->
      if (key in local) return@forEach
      if (key in synced) {
        if (api.deleteBookmark(bookmark.id).isSuccessfulOrGone()) {
          synced -= key
        }
      } else {
        bookmarkRepo.addBookmark(book.bookmarkAt(bookmark))
        synced[key] = bookmark.displayTitle()
      }
    }

    local.forEach { (key, bookmark) ->
      val serverBookmark = onServer[key]
      val title = bookmark.title?.takeIf { it.isNotBlank() } ?: book.markNameAt(bookmark)
      val syncedTitle = synced[key]
      when {
        serverBookmark != null -> {
          val serverTitle = serverBookmark.displayTitle()
          synced[key] =
            when {
              syncedTitle == null || serverTitle == title -> title
              title == syncedTitle -> {
                bookmarkRepo.addBookmark(bookmark.copy(title = serverTitle.ifEmpty { null }))
                serverTitle
              }
              else -> {
                val request = AudioSiloEditBookmarkRequest(label = title)
                if (!api.editBookmark(serverBookmark.id, request).isSuccessful) return@forEach
                title
              }
            }
        }
        syncedTitle != null -> {
          bookmarkRepo.deleteBookmark(bookmark.id)
          synced -= key
        }
        else -> {
          val request =
            AudioSiloAddBookmarkRequest(
              position = book.secondOf(bookmark).toDouble(),
              label = title,
              clientId = bookmark.id.value.toString(),
            )
          if (api.addBookmark(ref.libraryId, ref.relPath, request).isSuccessful) {
            synced[key] = title
          }
        }
      }
    }
  }

  private fun key(
    bookUri: String,
    second: Long,
  ): String = "$bookUri@$second"
}

private fun Response<Unit>.isSuccessfulOrGone(): Boolean = isSuccessful || code() == 404

private fun AudioSiloBookmark.displayTitle(): String =
  label.ifBlank { note }

private fun Book.secondOf(bookmark: Bookmark): Long {
  val chapterStart = chapters.takeWhile { it.id != bookmark.chapterId }.sumOf { it.duration }
  return (chapterStart + bookmark.time) / 1000
}

private fun Book.bookmarkAt(bookmark: AudioSiloBookmark): Bookmark {
  var remaining = (bookmark.position * 1000).toLong().coerceIn(0L, duration)
  var targetChapter = chapters.first()
  for (chapter in chapters) {
    if (remaining < chapter.duration || chapter == chapters.last()) {
      targetChapter = chapter
      remaining = remaining.coerceAtMost(chapter.duration)
      break
    }
    remaining -= chapter.duration
  }
  val addedAt =
    runCatching { Instant.parse(bookmark.createdAt) }.getOrNull() ?: Clock.System.now()
  return Bookmark(
    bookId = id,
    chapterId = targetChapter.id,
    title = bookmark.displayTitle().takeIf { it.isNotBlank() },
    time = remaining,
    addedAt = addedAt,
    id = Bookmark.Id.random(),
  )
}

private fun Book.markNameAt(bookmark: Bookmark): String {
  val chapter = chapters.firstOrNull { it.id == bookmark.chapterId }
  return chapter?.markForPosition(bookmark.time)?.name?.takeIf { it.isNotBlank() }
    ?: chapter?.name?.takeIf { it.isNotBlank() }
    ?: name
}
