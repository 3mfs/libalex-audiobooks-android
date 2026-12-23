package voice.core.audiosilo.sync

import dev.zacsweers.metro.AppScope
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import voice.core.audiosilo.AudioSiloCharacter
import voice.core.audiosilo.api.AudioSiloApi
import voice.core.audiosilo.audioSiloRef
import voice.core.data.Book
import voice.core.data.BookId

@SingleIn(AppScope::class)
@Inject
internal class AudioSiloCharacterCache {

  private val byBookId = LinkedHashMap<BookId, List<AudioSiloCharacter>>()
  private val fetchedBookIds = HashSet<BookId>()
  private val _characters = MutableStateFlow<List<AudioSiloCharacter>>(emptyList())
  val characters: StateFlow<List<AudioSiloCharacter>> = _characters.asStateFlow()

  suspend fun refresh(
    api: AudioSiloApi,
    books: List<Book>,
  ) {
    val activeIds = books.mapTo(HashSet()) { it.id }
    val removed = byBookId.keys.filter { it !in activeIds }
    removed.forEach {
      byBookId.remove(it)
      fetchedBookIds.remove(it)
    }

    for (book in books) {
      if (book.id in fetchedBookIds) continue
      val ref = book.id.audioSiloRef ?: continue
      val meta = runCatching { api.meta(ref.libraryId, ref.relPath) }.getOrNull() ?: continue
      fetchedBookIds.add(book.id)
      val chars =
        meta.work?.characters.orEmpty().mapNotNull { ch ->
          val name = ch.name.trim()
          if (name.isEmpty()) return@mapNotNull null
          AudioSiloCharacter(
            bookId = book.id,
            bookTitle = book.name,
            bookCover = book.coverUrl,
            id = ch.id.ifBlank { name },
            name = name,
            role = ch.role?.trim()?.takeIf { it.isNotEmpty() },
            description = ch.description?.trim()?.takeIf { it.isNotEmpty() },
            aliases = ch.aliases.mapNotNull { it.trim().takeIf(String::isNotEmpty) },
            revealChapter = ch.reveal?.chapter,
          )
        }
      if (chars.isNotEmpty()) {
        byBookId[book.id] = chars
      } else {
        byBookId.remove(book.id)
      }
      _characters.value = byBookId.values.flatten()
    }
    if (removed.isNotEmpty()) {
      _characters.value = byBookId.values.flatten()
    }
  }
}
