package com.example.game

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createAndroidComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.performClick
import org.junit.Rule
import org.junit.Test

class TicTacToeE2ETest {

    @get:Rule
    val composeTestRule = createAndroidComposeRule<MainActivity>()

    @Test
    fun fullGameplayFlow_fromStartToWinAndReset() {
        // 1. Проверяем стартовый экран
        composeTestRule.onNodeWithTag("tictactoe_main_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("game_title").assertIsDisplayed()
        composeTestRule.onNodeWithTag("start_game_button").assertIsDisplayed()

        // 2. Нажимаем «Начать игру»
        composeTestRule.onNodeWithTag("start_game_button").performClick()

        // 3. Проверяем игровой экран, счёт и все 9 клеток
        composeTestRule.onNodeWithTag("playing_screen").assertIsDisplayed()
        composeTestRule.onNodeWithTag("score_display").assertIsDisplayed()
        composeTestRule.onNodeWithTag("game_board").assertIsDisplayed()
        for (i in 0..8) {
            composeTestRule.onNodeWithTag("cell_$i").assertIsDisplayed()
        }

        // 4. Разыгрываем партию до победы X (верхняя горизонталь: 0, 1, 2; ходы O: 3, 4)
        composeTestRule.onNodeWithTag("cell_0").performClick() // X
        composeTestRule.onNodeWithTag("cell_3").performClick() // O
        composeTestRule.onNodeWithTag("cell_1").performClick() // X
        composeTestRule.onNodeWithTag("cell_4").performClick() // O
        composeTestRule.onNodeWithTag("cell_2").performClick() // X победил!

        // 5. Проверяем победу, линию победы и блокировку оставшихся клеток
        composeTestRule.onNodeWithText("Победил X!", substring = true).assertIsDisplayed()
        composeTestRule.onNodeWithTag("win_line").assertIsDisplayed()

        // Попытка нажать на пустую клетку после победы не должна менять счёт X: 1
        composeTestRule.onNodeWithTag("cell_8").performClick()
        composeTestRule.onNodeWithText("X: 1", substring = true).assertIsDisplayed()

        // 6. Нажимаем «Новая игра» и проверяем возврат в начальное состояние
        composeTestRule.onNodeWithText("Новая игра", substring = true).performClick()
        composeTestRule.onNodeWithTag("start_game_button").assertIsDisplayed()
    }
}