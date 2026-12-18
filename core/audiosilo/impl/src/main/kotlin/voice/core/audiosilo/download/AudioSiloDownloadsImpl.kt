package voice.core.audiosilo.download

import androidx.core.net.toUri
import androidx.datastore.core.DataStore
import androidx.media3.datasource.DataSpec
import androidx.media3.datasource.cache.CacheDataSource
import androidx.media3.datasource.cache.CacheWriter
import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import java.io.IOException
import java.util.concurrent.ConcurrentHashMap
import kotlinx.coroutines.CancellationException
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.Job
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext
import kotlinx.serialization.Serializable
import kotlinx.serialization.builtins.serializer
import voice.core.audiosilo.AudioSiloBookDownload
import voice.core.audiosilo.AudioSiloDownloadState
import voice.core.audiosilo.AudioSiloDownloads
import voice.core.data.BookId
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookRepository
import voice.core.datastore.VoiceDataStoreFactory
import voice.core.logging.api.Logger

@Serializable
internal data class AudioSiloDownloadsPrefs(
  val downloadedBookIds: Set<String> = emptySet(),
  val downloadOverMobileData: Boolean = false,
  val askedForNotifications: Boolean = false,
)

@SingleIn(AppScope::class)
internal class AudioSiloDownloadsPrefsStore(store: DataStore<AudioSiloDownloadsPrefs>) :
  DataStore<AudioSiloDownloadsPrefs> by store {

  @Inject
  constructor(
    factory: VoiceDataStoreFactory,
  ) : this(
    factory.create(
      AudioSiloDownloadsPrefs.serializer(),
      AudioSiloDownloadsPrefs(),
      "audiosiloDownloads",
    ),
  )
}

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
@Inject
public class AudioSiloDownloadsImpl
internal constructor(
  private val media: AudioSiloMedia,
  private val bookRepository: BookRepository,
  private val prefsStore: AudioSiloDownloadsPrefsStore,
) : AudioSiloDownloads {

  private val scope = CoroutineScope(SupervisorJob() + Dispatchers.IO)
  private val jobs = ConcurrentHashMap<BookId, Job>()
  private val activeStates = MutableStateFlow<Map<BookId, AudioSiloDownloadState>>(emptyMap())

  override val states: Flow<Map<BookId, AudioSiloDownloadState>> =
    combine(prefsStore.data, activeStates) { prefs, active ->
      val persisted =
        prefs.downloadedBookIds.associate { BookId(it) to AudioSiloDownloadState.Downloaded }
      persisted + active
    }

  override val books: Flow<List<AudioSiloBookDownload>> =
    combine(states, bookRepository.flow()) { downloadStates, books ->
      books
        .filter { it.id.isAudioSilo && it.id in downloadStates }
        .map { book ->
          AudioSiloBookDownload(
            id = book.id,
            name = book.name,
            author = book.author,
            cover = book.coverUrl,
            state = downloadStates.getValue(book.id),
            bytes = book.chapters.sumOf { it.fileSize },
          )
        }
    }

  override val usedBytes: Flow<Long> = books.map { list ->
    list.filter { it.state is AudioSiloDownloadState.Downloaded }.sumOf { it.bytes }
  }

  override val downloadOverMobileData: Flow<Boolean> =
    prefsStore.data.map { it.downloadOverMobileData }

  override suspend fun setDownloadOverMobileData(enabled: Boolean) {
    prefsStore.updateData { it.copy(downloadOverMobileData = enabled) }
  }

  override suspend fun download(bookId: BookId) {
    if (!bookId.isAudioSilo) return
    val book = bookRepository.get(bookId) ?: return
    if (jobs[bookId]?.isActive == true) return
    activeStates.update { it + (bookId to AudioSiloDownloadState.Downloading(0f)) }
    val job = scope.launch {
      try {
        val distinctChapters = book.chapters.distinctBy { it.id.value }
        val totalBytes = distinctChapters.sumOf { it.fileSize.coerceAtLeast(1L) }.toFloat()
        var downloadedSoFar = 0L
        val dataSource: CacheDataSource = media.downloadDataSourceFactory.createDataSource()
        for (chapter in distinctChapters) {
          val spec = DataSpec(chapter.id.value.toUri())
          val writer =
            CacheWriter(
              dataSource,
              spec,
              null,
            ) { _, bytesCached, _ ->
              val progress = ((downloadedSoFar + bytesCached) / totalBytes).coerceIn(0f, 1f)
              activeStates.update {
                it + (bookId to AudioSiloDownloadState.Downloading(progress))
              }
            }
          writer.cache()
          downloadedSoFar += chapter.fileSize
        }
        prefsStore.updateData {
          it.copy(downloadedBookIds = it.downloadedBookIds + bookId.value)
        }
        activeStates.update { it - bookId }
      } catch (e: CancellationException) {
        activeStates.update { it - bookId }
        throw e
      } catch (e: IOException) {
        Logger.w(e, "AudioSilo download failed")
        activeStates.update { it + (bookId to AudioSiloDownloadState.Failed) }
      } finally {
        jobs.remove(bookId)
      }
    }
    jobs[bookId] = job
  }

  override suspend fun remove(bookId: BookId) {
    jobs.remove(bookId)?.cancel()
    activeStates.update { it - bookId }
    prefsStore.updateData { it.copy(downloadedBookIds = it.downloadedBookIds - bookId.value) }
    val book = bookRepository.get(bookId) ?: return
    withContext(Dispatchers.IO) {
      book.chapters
        .distinctBy { it.id.value }
        .forEach { chapter ->
          media.cache.removeResource(chapter.id.value)
        }
    }
  }

  override suspend fun removeAll() {
    jobs.values.forEach { it.cancel() }
    jobs.clear()
    activeStates.value = emptyMap()
    val ids = prefsStore.data.first().downloadedBookIds
    prefsStore.updateData { it.copy(downloadedBookIds = emptySet()) }
    withContext(Dispatchers.IO) {
      ids.forEach { id ->
        val book = bookRepository.get(BookId(id)) ?: return@forEach
        book.chapters
          .distinctBy { it.id.value }
          .forEach { chapter ->
            media.cache.removeResource(chapter.id.value)
          }
      }
    }
  }

  override suspend fun shouldAskForNotifications(): Boolean = false

  override suspend fun onAskedForNotifications() {
    prefsStore.updateData { it.copy(askedForNotifications = true) }
  }
}
