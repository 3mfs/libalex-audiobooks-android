package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.combine
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.map
import voice.core.audiosilo.AudioSiloBookEdit
import voice.core.audiosilo.AudioSiloCharacter
import voice.core.audiosilo.AudioSiloDownloadState
import voice.core.audiosilo.AudioSiloDownloads
import voice.core.audiosilo.AudioSiloEdit
import voice.core.audiosilo.AudioSiloLibrary
import voice.core.audiosilo.AudioSiloPickedLibrary
import voice.core.audiosilo.AudioSiloReachability
import voice.core.audiosilo.account.AudioSiloAccountStore
import voice.core.data.BookId
import voice.core.data.isAudioSilo
import voice.core.data.repo.BookRepository

@ContributesBinding(AppScope::class)
@Inject
class AudioSiloServerLibrary
internal constructor(
  private val audioSiloSync: AudioSiloSync,
  private val bookUpdate: AudioSiloBookUpdate,
  characterCache: AudioSiloCharacterCache,
  accountStore: AudioSiloAccountStore,
  downloads: AudioSiloDownloads,
  bookRepository: BookRepository,
) : AudioSiloLibrary {

  override val syncing: StateFlow<Boolean> = audioSiloSync.syncing

  override val reachability: StateFlow<AudioSiloReachability> = audioSiloSync.reachability

  override val characters: StateFlow<List<AudioSiloCharacter>> = characterCache.characters

  override val unavailableBooks: Flow<Set<BookId>> =
    combine(
        audioSiloSync.reachability,
        downloads.states,
        bookRepository.flow(),
      ) { reachability, downloadStates, books ->
        if (reachability != AudioSiloReachability.Unreachable) return@combine emptySet()
        books
          .filter {
            it.id.isAudioSilo && downloadStates[it.id] !is AudioSiloDownloadState.Downloaded
          }
          .map { it.id }
          .toSet()
      }
      .distinctUntilChanged()

  override val libraries: Flow<List<AudioSiloPickedLibrary>> =
    accountStore.data
      .map { account ->
        if (account == null) return@map emptyList()
        account.libraryIds.mapNotNull { id ->
          account.libraryNames[id]?.let { AudioSiloPickedLibrary(id, it) }
        }
      }
      .distinctUntilChanged()

  override fun sync(force: Boolean) {
    audioSiloSync.sync(force)
  }

  override suspend fun updateBook(
    bookId: BookId,
    edit: AudioSiloBookEdit,
  ): AudioSiloEdit = bookUpdate.updateBook(bookId, edit)

  override suspend fun uploadCover(
    bookId: BookId,
    jpeg: ByteArray,
  ): AudioSiloEdit = bookUpdate.uploadCover(bookId, jpeg)
}
