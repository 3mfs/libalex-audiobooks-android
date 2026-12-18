package voice.core.audiosilo.account

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import java.io.IOException
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.map
import kotlinx.serialization.SerializationException
import retrofit2.HttpException
import voice.core.audiosilo.AudioSiloAccount
import voice.core.audiosilo.AudioSiloConnection
import voice.core.audiosilo.AudioSiloLibrariesPreview
import voice.core.audiosilo.AudioSiloLibraryInfo
import voice.core.audiosilo.download.AudioSiloDownloadsImpl
import voice.core.audiosilo.http.AudioSiloHttp
import voice.core.audiosilo.sync.AudioSiloSync
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookContentRepo
import voice.core.data.repo.BookRepository

@ContributesBinding(AppScope::class)
@Inject
public class AudioSiloAccountImpl
internal constructor(
  private val accountStore: AudioSiloAccountStore,
  private val syncedProgressStore: AudioSiloSyncedProgressStore,
  private val http: AudioSiloHttp,
  private val downloads: AudioSiloDownloadsImpl,
  private val bookRepository: BookRepository,
  private val contentRepo: BookContentRepo,
  private val sync: AudioSiloSync,
) : AudioSiloAccount {

  override val connection: Flow<AudioSiloConnection?> =
    accountStore.data
      .map { account ->
        account?.let {
          AudioSiloConnection(
            serverName = it.serverName,
            username = it.username,
            libraryIds = it.libraryIds,
            needsLogin = it.needsLogin,
          )
        }
      }
      .distinctUntilChanged()

  override val serverName: Flow<String?> =
    accountStore.data.map { it?.serverName }.distinctUntilChanged()

  override suspend fun isConnected(): Boolean = accountStore.data.first() != null

  override suspend fun libraries(): AudioSiloLibrariesPreview? {
    val account = accountStore.data.first() ?: return null
    return try {
      val libs =
        http
          .authenticatedApi(account.serverUrl)
          .libraries()
          .libraries
          .filter { it.kind == "books" }
          .sortedBy { it.sortOrder }
          .map { AudioSiloLibraryInfo(id = it.id, name = it.name, bookCount = 0) }
      AudioSiloLibrariesPreview(libraries = libs, covers = emptyList())
    } catch (_: IOException) {
      null
    } catch (_: HttpException) {
      null
    } catch (_: SerializationException) {
      null
    }
  }

  override suspend fun setLibraries(libraryIds: List<Long>) {
    accountStore.updateData { it?.copy(libraryIds = libraryIds) }
    sync.sync(force = true)
  }

  override suspend fun signOut() {
    val account = accountStore.data.first()
    if (account != null) {
      try {
        val _ = http.authenticatedApi(account.serverUrl).logout()
      } catch (_: IOException) {} catch (_: HttpException) {}
    }
    downloads.removeAll()
    val siloBooks =
      bookRepository.all().filter { it.id.isAudioSilo }.mapTo(mutableSetOf()) { it.id }
    if (siloBooks.isNotEmpty()) {
      bookRepository.updateBooks(siloBooks) { it.copy(isActive = false) }
    }
    accountStore.updateData { null }
    syncedProgressStore.updateData { emptyMap() }
  }
}
