package com.example.game

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTestTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.lifecycle.SavedStateHandle
import com.example.game.ui.TicTacToeScreen
import com.example.game.presentation.TicTacToeViewModel
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

@RunWith(AndroidJUnit4::class)
class TicTacToeScreenTest {
    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun ticTacToeScreen_displaysMainScreen() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel(SavedStateHandle()))
        }
        composeTestRule.onNodeWithTestTag("tictactoe_main_screen").assertIsDisplayed()
    }

    @Test
    fun idleScreen_displaysCorrectly() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel(SavedStateHandle()))
        }
        composeTestRule.onNodeWithTestTag("idle_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTestTag("game_title").assertIsDisplayed()
        composeTestRule.onNodeWithTestTag("start_game_button").assertIsDisplayed()
    }

    @Test
    fun playingScreen_displaysGameElements() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel(SavedStateHandle()))
        }
        composeTestRule.onNodeWithTestTag("playing_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTestTag("score_display").assertIsDisplayed()
        composeTestRule.onNodeWithTestTag("game_board").assertIsDisplayed()
        composeTestRule.onNodeWithTestTag("action_buttons").assertIsDisplayed()
    }

    @Test
    fun gameBoard_displaysAllCells() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel(SavedStateHandle()))
        }
        // Проверяем все 9 клеток
        for (i in 0..8) {
            composeTestRule.onNodeWithTestTag("cell_$i").assertIsDisplayed()
        }
    }

    @Test
    fun winLine_isNotDisplayedInitially() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel(SavedStateHandle()))
        }
        // WinLine не должен отображаться при старте
        composeTestRule.onNodeWithTestTag("win_line").assertDoesNotExist()
    }
}
