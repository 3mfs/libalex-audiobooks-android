package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import kotlin.time.Clock
import kotlin.time.Duration.Companion.minutes
import kotlin.time.Instant
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.NonCancellable
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.launch
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import voice.core.audiosilo.AudioSiloReachability
import voice.core.audiosilo.account.AudioSiloAccountData
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.audiosilo.api.AudioSiloApi
import voice.core.audiosilo.api.AudioSiloBook
import voice.core.audiosilo.api.AudioSiloBookmark
import voice.core.audiosilo.api.AudioSiloChaptersResponse
import voice.core.audiosilo.audioSiloBookId
import voice.core.audiosilo.audioSiloChapterId
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.common.DispatcherProvider
import voice.core.data.Book
import voice.core.data.BookContent
import voice.core.data.BookId
import voice.core.data.BookMetadata
import voice.core.data.Chapter
import voice.core.data.CustomMetadata
import voice.core.data.MarkData
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository
import voice.core.data.repo.ChapterRepo
import voice.core.logging.api.Logger

private val SYNC_COOLDOWN = 1.minutes

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloSync(
  private val http: AudioSiloHttp,
  private val accountStore: AudioSiloAccountStore,
  private val bookRepository: BookRepository,
  private val contentRepo: BookContentRepo,
  private val chapterRepo: ChapterRepo,
  private val progressSync: AudioSiloProgressSync,
  private val bookmarkSync: AudioSiloBookmarkSync,
  private val historySync: AudioSiloHistorySync,
  private val characterCache: AudioSiloCharacterCache,
  dispatcherProvider: DispatcherProvider,
) {

  private val scope = CoroutineScope(dispatcherProvider.io)
  private val mutex = Mutex()
  private var currentJob: Job? = null
  private var lastSyncedAt: Instant? = null

  private val _syncing = MutableStateFlow(false)
  val syncing: StateFlow<Boolean> = _syncing.asStateFlow()

  private val _reachability = MutableStateFlow(AudioSiloReachability.Unknown)
  val reachability: StateFlow<AudioSiloReachability> = _reachability.asStateFlow()

  fun sync(force: Boolean = false) {
    val active = currentJob
    if (active?.isActive == true) return
    val last = lastSyncedAt
    if (!force && last != null && Clock.System.now() - last < SYNC_COOLDOWN) return
    currentJob = scope.launch {
      mutex.withLock {
        val account = accountStore.data.first() ?: return@withLock
        if (account.needsLogin) return@withLock
        _syncing.value = true
        try {
          syncInternal(account)
          _reachability.value = AudioSiloReachability.Reachable
          lastSyncedAt = Clock.System.now()
        } catch (e: HttpException) {
          if (e.code() == 401) {
            accountStore.updateData { it?.copy(needsLogin = true) }
          } else {
            Logger.w(e, "AudioSilo sync failed: HTTP ${e.code()}")
          }
        } catch (_: IOException) {
          _reachability.value = AudioSiloReachability.Unreachable
        } catch (e: SerializationException) {
          Logger.w(e, "AudioSilo sync response invalid")
        } finally {
          _syncing.value = false
        }
      }
    }
  }

  private suspend fun syncInternal(account: AudioSiloAccountData) {
    val api = http.authenticatedApi(account.serverUrl)
    val libraryBooks = account.libraryIds.flatMap { libraryId -> fetchAllBooks(api, libraryId) }
    val existingById = bookRepository.all().filter { it.id.isAudioSilo }.associateBy { it.id }

    val syncedBooks = mutableListOf<Book>()
    for (remote in libraryBooks) {
      val bookId = audioSiloBookId(remote.libraryId, remote.relPath)
      val chaptersResponse = runCatching {
        api.chapters(remote.libraryId, remote.relPath)
      }
        .getOrNull()
      val existing = existingById[bookId]
      val mapped = mapBook(bookId, remote, chaptersResponse, existing)
      syncedBooks.add(mapped)
    }

    withContext(NonCancellable) {
      for (book in syncedBooks) {
        chapterRepo.put(book.chapters)
        contentRepo.put(book.content)
      }
      val keepIds = syncedBooks.mapTo(HashSet()) { it.id }
      val removedIds = existingById.keys.filterTo(mutableSetOf()) { it !in keepIds }
      if (removedIds.isNotEmpty()) {
        bookRepository.updateBooks(removedIds) { it.copy(isActive = false) }
      }
    }

    val progress = runCatching { api.allProgress().progress }.getOrNull()
    if (progress != null) {
      val _ = progressSync.syncAll(account, progress)
    }

    val bookmarks = runCatching { fetchAllBookmarks(api) }.getOrNull()
    if (bookmarks != null) {
      bookmarkSync.sync(account, bookmarks, syncedBooks)
    }

    val _ = runCatching { historySync.sync(account) }

    val _ = runCatching { characterCache.refresh(api, syncedBooks) }
  }

  private suspend fun fetchAllBookmarks(api: AudioSiloApi): List<AudioSiloBookmark> {
    val result = mutableListOf<AudioSiloBookmark>()
    var cursor: String? = null
    do {
      val page = api.allBookmarks(limit = 200, cursor = cursor)
      result.addAll(page.bookmarks)
      cursor = page.nextCursor?.takeIf { it.isNotEmpty() }
    } while (cursor != null)
    return result
  }

  private suspend fun fetchAllBooks(
    api: AudioSiloApi,
    libraryId: Long,
  ): List<AudioSiloBook> {
    val result = mutableListOf<AudioSiloBook>()
    var cursor: String? = null
    do {
      val page = api.books(libraryId = libraryId, limit = 200, cursor = cursor)
      result.addAll(page.books)
      cursor = page.nextCursor?.takeIf { it.isNotEmpty() }
    } while (cursor != null)
    return result
  }

  private fun mapBook(
    bookId: BookId,
    remote: AudioSiloBook,
    chaptersResponse: AudioSiloChaptersResponse?,
    existing: Book?,
  ): Book {
    val now = Clock.System.now()
    val files = chaptersResponse?.files.orEmpty().sortedBy { it.seq }
    val remoteChapters = chaptersResponse?.chapters.orEmpty()
    val coverStamp =
      Instant.fromEpochMilliseconds(
        (remote.coverVersion?.hashCode()?.toLong() ?: 0L).coerceAtLeast(0L),
      )
    val chapters =
      if (files.isEmpty()) {
        val durationMs = (remote.duration * 1000.0).toLong().coerceAtLeast(1L)
        val marks =
          remoteChapters
            .map { ch ->
              MarkData(
                startMs = (ch.start * 1000.0).toLong().coerceAtLeast(0L),
                name = ch.title.ifBlank { remote.title },
              )
            }
            .ifEmpty { listOf(MarkData(0L, remote.title)) }
        listOf(
          Chapter(
            id = audioSiloChapterId(remote.libraryId, remote.relPath, 0),
            name = remote.title.ifBlank { remote.relPath },
            duration = durationMs,
            fileLastModified = coverStamp,
            markData = marks,
            fileSize = remote.size,
          ),
        )
      } else {
        files.mapIndexed { index, file ->
          val fileChapters =
            remoteChapters
              .filter { it.filePath == file.relPath || it.fileIndex == index }
              .map { ch ->
                MarkData(
                  startMs = (ch.start * 1000.0).toLong().coerceAtLeast(0L),
                  name = ch.title.ifBlank { file.relPath.substringAfterLast('/') },
                )
              }
              .ifEmpty {
                listOf(MarkData(0L, file.relPath.substringAfterLast('/')))
              }
          Chapter(
            id = audioSiloChapterId(remote.libraryId, file.relPath, file.seq),
            name = file.relPath.substringAfterLast('/'),
            duration = (file.duration * 1000.0).toLong().coerceAtLeast(1L),
            fileLastModified = coverStamp,
            markData = fileChapters,
            fileSize = file.size,
          )
        }
      }
    val chapterIds = chapters.map { it.id }
    val currentChapter =
      existing?.content?.currentChapter?.takeIf { it in chapterIds } ?: chapterIds.first()
    val positionInChapter =
      if (existing != null && currentChapter == existing.content.currentChapter) {
        existing.content.positionInChapter
      } else {
        0L
      }
    val addedAt =
      remote.addedAt?.let { runCatching { Instant.parse(it) }.getOrNull() }
        ?: existing?.content?.addedAt
        ?: now
    val part =
      if (remote.seriesIndex > 0.0) {
        remote.seriesIndex.toString().removeSuffix(".0")
      } else {
        null
      }
    val content =
      BookContent(
        id = bookId,
        playbackSpeed = existing?.content?.playbackSpeed ?: 1F,
        skipSilence = existing?.content?.skipSilence ?: false,
        isActive = true,
        lastPlayedAt = existing?.content?.lastPlayedAt ?: now,
        addedAt = addedAt,
        chapters = chapterIds,
        currentChapter = currentChapter,
        positionInChapter = positionInChapter,
        gain = existing?.content?.gain ?: 0F,
        serverLibraryId = remote.libraryId.toString(),
        markedCompletedAt = existing?.content?.markedCompletedAt,
        startedBeforeMark = existing?.content?.startedBeforeMark ?: false,
        metadata =
          BookMetadata(
            name = remote.title.ifBlank { remote.relPath.substringAfterLast('/') },
            author = remote.author.ifBlank { null },
            album = null,
            title = remote.title.ifBlank { null },
            genre = remote.genres.firstOrNull(),
            narrator = remote.narrator.ifBlank { null },
            series = remote.series.ifBlank { null },
            part = part,
            cover = null,
            fileLastModified = null,
          ),
      )
    return Book(
      content = content,
      chapters = chapters,
      custom = existing?.custom ?: CustomMetadata(bookId),
    )
  }
}
