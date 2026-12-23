package voice.features.bookOverview.select

import io.mockk.coEvery
import io.mockk.coVerify
import io.mockk.mockk
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.uuid.Uuid
import kotlinx.coroutines.test.runTest
import voice.core.audiosilo.AudioSiloEdit
import voice.core.audiosilo.AudioSiloLibrary
import voice.core.data.Book
import voice.core.data.BookId
import voice.core.data.repo.BookRepository
import voice.features.bookOverview.book

class SelectedBooksEditorTest {

  private val serverLibrary = mockk<AudioSiloLibrary>()

  @Test
  fun `one book that fails on the server doesn't stop the others`() = runTest {
    val failing = serverBook()
    val other = serverBook()
    coEvery { serverLibrary.updateBook(failing.id, any()) } returns AudioSiloEdit.Failed
    coEvery { serverLibrary.updateBook(other.id, any()) } returns AudioSiloEdit.Saved

    val edited = editor(failing, other).set(BookField.Author, listOf(failing.id, other.id), "New")

    assertEquals(expected = setOf(failing.id), actual = edited.failed)
    assertEquals(expected = 1, actual = edited.count)
  }

  @Test
  fun `once the server can't be reached, the other server books are not sent`() = runTest {
    val books = List(3) { serverBook() }
    coEvery { serverLibrary.updateBook(any(), any()) } returns AudioSiloEdit.Unreachable

    val edited = editor(*books.toTypedArray()).set(BookField.Author, books.map { it.id }, "New")

    assertEquals(expected = books.map { it.id }.toSet(), actual = edited.failed)
    assertEquals(expected = false, actual = edited.notAllowed)
    coVerify(exactly = 1) {
      val _ = serverLibrary.updateBook(any(), any())
    }
  }

  private fun editor(vararg books: Book): SelectedBooksEditor {
    val repo = mockk<BookRepository> { coEvery { all() } returns books.toList() }
    return SelectedBooksEditor(repo, serverLibrary)
  }

  private fun serverBook(): Book = book(id = BookId("silo://book/1/${Uuid.random()}"))
}
