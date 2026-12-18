package voice.features.bookOverview.folders

import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.test.runTest
import voice.core.data.BookCategory
import voice.core.data.BookId
import voice.features.bookOverview.MemoryDataStore
import voice.features.bookOverview.book
import voice.features.bookOverview.overview.FolderGroupedItem
import voice.features.bookOverview.overview.groupBooksByFolder

class LibraryFoldersTest {

  @Test
  fun `create, toggle, rename, and delete folder`() = runTest {
    val repo = LibraryFoldersRepository(LibraryFoldersStore(MemoryDataStore(LibraryFolders())))
    val bookId = BookId("book-1")
    val created = repo.createFolder("Sci-Fi", initialBookId = bookId)
    assertEquals("Sci-Fi", created.name)
    assertEquals(listOf("book-1"), created.bookIds)

    repo.toggleBook(created.id, bookId)
    assertTrue(repo.folders.first().single().bookIds.isEmpty())

    repo.toggleBook(created.id, bookId)
    repo.renameFolder(created.id, "Space Opera")
    val renamed = repo.folders.first().single()
    assertEquals("Space Opera", renamed.name)
    assertEquals(listOf("book-1"), renamed.bookIds)

    repo.deleteFolder(created.id)
    assertTrue(repo.folders.first().isEmpty())
  }

  @Test
  fun `groupBooksByFolder groups filed books and keeps unfiled books`() {
    val filed = book(id = BookId("1"), name = "Dune", time = 0)
    val unfiled = book(id = BookId("2"), name = "Hobbit", time = 0)
    val folder = BookFolder(id = "f1", name = "Favorites", bookIds = listOf("1"))

    val sections = groupBooksByFolder(listOf(filed, unfiled), listOf(folder), heroBookId = null)
    val items = sections[BookCategory.NOT_STARTED].orEmpty()
    assertEquals(2, items.size)
    assertTrue(items[0] is FolderGroupedItem.Folder)
    assertEquals("Favorites", (items[0] as FolderGroupedItem.Folder).stack.name)
    assertTrue(items[1] is FolderGroupedItem.Unfiled)
    assertEquals(unfiled.id, (items[1] as FolderGroupedItem.Unfiled).book.id)
  }
}
