package voice.features.bookOverview.overview

import voice.core.common.comparator.NaturalOrderComparator
import voice.core.data.Book
import voice.core.data.BookCategory
import voice.core.data.BookId
import voice.core.data.category
import voice.features.bookOverview.folders.BookFolder

internal sealed interface FolderGroupedItem {
  data class Folder(
    val folderId: String,
    val stack: SeriesStackViewState,
  ) : FolderGroupedItem

  data class Unfiled(val book: Book) : FolderGroupedItem
}

internal fun groupBooksByFolder(
  books: List<Book>,
  folders: List<BookFolder>,
  heroBookId: BookId?,
): Map<BookCategory, List<FolderGroupedItem>> {
  val byId = books.associateBy { it.id.value }
  val filedIds = HashSet<String>()
  val folderItems = folders.map { folder ->
    val folderBooks =
      folder.bookIds
        .mapNotNull { byId[it] }
        .sortedWith { a, b -> NaturalOrderComparator.stringComparator.compare(a.name, b.name) }
    folderBooks.forEach { filedIds.add(it.id.value) }
    val category =
      when {
        folderBooks.isEmpty() -> BookCategory.NOT_STARTED
        folderBooks.all { it.category == BookCategory.FINISHED } -> BookCategory.FINISHED
        folderBooks.all { it.category == BookCategory.NOT_STARTED } -> BookCategory.NOT_STARTED
        else -> BookCategory.CURRENT
      }
    val stack =
      SeriesStackViewState(
        key = "folder:${folder.id}",
        name = folder.name,
        author = null,
        covers = folderBooks.take(3).map { it.coverUrl },
        bookCount = folderBooks.size,
        finishedCount = folderBooks.count { it.category == BookCategory.FINISHED },
        progress =
          folderBooks.map { book ->
            if (book.category == BookCategory.FINISHED) 1F else book.progress()
          },
        category = category,
        hidden = folderBooks.isNotEmpty() && folderBooks.all { it.custom.hidden },
        bookIds = folderBooks.map { it.id },
      )
    category to FolderGroupedItem.Folder(folder.id, stack)
  }
  val unfiled =
    books
      .filter { it.id != heroBookId && it.id.value !in filedIds }
      .sortedWith { a, b -> NaturalOrderComparator.stringComparator.compare(a.name, b.name) }
      .map { it.category to FolderGroupedItem.Unfiled(it) }
  return (folderItems + unfiled)
    .groupBy(keySelector = { it.first }, valueTransform = { it.second })
    .toSortedMap()
}
