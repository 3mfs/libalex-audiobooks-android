package voice.core.ui

import androidx.compose.ui.MotionDurationScale
import androidx.compose.ui.test.ComposeUiTestConfig
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import kotlin.test.Test
import kotlin.test.assertEquals
import org.junit.Rule
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class MiniplayerTest {

  private val animationsOff =
    object : MotionDurationScale {
      override val scaleFactor = 0F
    }

  @get:Rule val compose = createComposeRule(ComposeUiTestConfig(effectContext = animationsOff))

  private fun book(author: String? = "Frank Herbert") =
    MiniplayerViewState(
      name = "Dune",
      author = author,
      cover = null,
      progress = 0.4F,
      remainingTime = "05:30:00",
    )

  @Test
  fun `shows title, author, and handles card and play clicks`() {
    var cardClicks = 0
    var playClicks = 0
    compose.setContent {
      VoiceTheme {
        Miniplayer(
          book = book(),
          playing = false,
          onClick = { cardClicks++ },
          onPlayClick = { playClicks++ },
        )
      }
    }

    compose.onNodeWithText("Dune").assertIsDisplayed()
    compose.onNodeWithText("Frank Herbert").assertIsDisplayed()

    compose.onNodeWithTag("play").performClick()
    assertEquals(1, playClicks)
    assertEquals(0, cardClicks)

    compose.onNodeWithTag("miniplayer").performClick()
    assertEquals(1, cardClicks)
  }

  @Test
  fun `shows remaining time when author is missing and pause button when playing`() {
    compose.setContent {
      VoiceTheme {
        Miniplayer(
          book = book(author = null),
          playing = true,
          onClick = {},
          onPlayClick = {},
        )
      }
    }

    compose.onNodeWithText("Dune").assertIsDisplayed()
    compose.onNodeWithText("05:30:00 left").assertIsDisplayed()
    compose.onNodeWithTag("pause").assertIsDisplayed()
  }
}
