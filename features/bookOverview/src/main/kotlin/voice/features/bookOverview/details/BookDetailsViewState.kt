package voice.features.bookOverview.details

import voice.core.data.BookId
import voice.core.data.ChapterId

data class BookDetailsViewState(
  val id: BookId,
  val title: String,
  val author: String?,
  val narrator: String?,
  val series: String?,
  val part: String?,
  val genre: String?,
  val cover: String?,
  val durationMs: Long,
  val positionMs: Long,
  val playing: Boolean,
  val chapters: List<ChapterItem>,
) {

  val progress: Float
    get() = if (durationMs > 0L) (positionMs.toFloat() / durationMs).coerceIn(0F, 1F) else 0F

  val remainingMs: Long
    get() = (durationMs - positionMs).coerceAtLeast(0L)

  data class ChapterItem(
    val number: Int,
    val chapterId: ChapterId,
    val startMs: Long,
    val name: String,
    val durationMs: Long,
    val current: Boolean,
  )
}
