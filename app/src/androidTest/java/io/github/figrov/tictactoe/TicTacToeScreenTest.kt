package io.github.figrov.tictactoe

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.figrov.tictactoe.ui.TicTacToeScreen
import io.github.figrov.tictactoe.ui.UiTags
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicTacToeScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ticTacToeScreen_displaysModeSelection() {
        composeTestRule.setContent {
            TicTacToeScreen()
        }
        composeTestRule.onNodeWithTag(UiTags.MODE_SELECTION).assertIsDisplayed()
    }
}
