package com.programmesport.adaptive

import androidx.compose.material3.MaterialTheme
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.v2.createComposeRule
import androidx.compose.ui.test.onNodeWithText
import com.programmesport.experience.chapters.Chapters
import com.programmesport.experience.copilot.SelfWorld
import java.time.ZoneId
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [34], application = TestSportApplication::class)
class ChaptersCopyTest {
    @get:Rule val compose = createComposeRule()

    @Test fun chapterIntroductionUsesTheJournalRecordWording() {
        val world = SelfWorld(now = 1_794_000_000_000, zone = ZoneId.of("UTC"))
        val book = Chapters.book(world)
        compose.setContent {
            MaterialTheme {
                Story2027(world, emptyMap(), null, {}, {}, preparedBook = book, bookPreparedByHost = true)
            }
        }
        compose.onNodeWithText("Tirée de ton journal. Un record bat tout ce qui le précède.").performScrollTo().assertIsDisplayed()
        compose.onNodeWithText("Composée seulement depuis ton journal : un record est ce qui bat tout ce qui précède, une estimation le dit.")
            .assertDoesNotExist()
    }
}
