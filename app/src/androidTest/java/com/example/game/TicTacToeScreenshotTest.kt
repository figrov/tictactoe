package com.example.game.ui

import androidx.compose.ui.test.captureToImage
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.test.ext.junit.runners.AndroidJUnit4
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.domain.Player
import com.example.game.domain.GameState
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith
import androidx.compose.ui.test.onNodeWithText
import androidx.compose.ui.test.click
import androidx.compose.ui.semantics.testTag
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.onChildAt
import org.robolectric.annotation.GraphicsMode
import org.robolectric.shadows.ShadowBitmap
import java.io.File
import java.io.FileOutputStream
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale

/**
 * Тест для генерации скриншотов всех ключевых состояний игры
 */
@RunWith(AndroidJUnit4::class)
@GraphicsMode(GraphicsMode.Mode.NATIVE)
class TicTacToeScreenshotTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    @Test
    fun generateScreenshotIdleScreen() {
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = TicTacToeViewModel())
        }

        // Проверяем, что экран Idle отображается
        composeTestRule.onNodeWithText("Крестики-нолики").assertIsDisplayed()
        composeTestRule.onNodeWithText("Начать игру").assertIsDisplayed()

        // Кнопка должна быть кликабельной
        composeTestRule.onNodeWithTag("btn_start").assertIsDisplayed()

        // Сохраняем скриншот
        val screenshot = composeTestRule.onRoot().captureToImage()
        saveScreenshot(screenshot, "01_idle")
    }

    @Test
    fun generateScreenshotPlayingMoves() {
        val viewModel = TicTacToeViewModel()
        
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = viewModel)
        }

        // Начинаем игру
        composeTestRule.onNodeWithTag("btn_start").performClick()
        
        // Делаем несколько ходов для отображения активной игры
        composeTestRule.onNodeWithTag("board_cell_00").performClick()
        composeTestRule.onNodeWithTag("board_cell_01").performClick()
        composeTestRule.onNodeWithTag("board_cell_04").performClick()
        composeTestRule.onNodeWithTag("board_cell_07").performClick()

        // Проверяем, что игра в активном состоянии
        composeTestRule.onNodeWithTag("screen_playing").assertIsDisplayed()
        composeTestRule.onNodeWithTag("indicator_turn").assertIsDisplayed()
        composeTestRule.onNodeWithTag("score_x").assertIsDisplayed()
        composeTestRule.onNodeWithTag("score_o").assertIsDisplayed()
        composeTestRule.onNodeWithTag("score_draw").assertIsDisplayed()
        composeTestRule.onNodeWithTag("grid").assertIsDisplayed()

        // Сохраняем скриншот
        val screenshot = composeTestRule.onRoot().captureToImage()
        saveScreenshot(screenshot, "02_playing_moves")
    }

    @Test
    fun generateScreenshotGameOverWin() {
        val viewModel = TicTacToeViewModel()
        
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = viewModel)
        }

        // Начинаем игру
        composeTestRule.onNodeWithTag("btn_start").performClick()
        
        // Делаем ходы, приводящие к победе X по горизонтали (0,1,2)
        composeTestRule.onNodeWithTag("board_cell_00").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_04").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_01").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_05").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_02").performClick() // X - победа

        // Ждем завершения анимации
        Thread.sleep(500)

        // Проверяем, что игра в состоянии GameOver с победой
        composeTestRule.onNodeWithTag("screen_game_over").assertIsDisplayed()
        composeTestRule.onNodeWithText("Победил X!").assertIsDisplayed()
        composeTestRule.onNodeWithTag("win_line").assertIsDisplayed()

        // Проверяем, что линия победы отображается
        composeTestRule.onNodeWithTag("board_cell_00").assertIsDisplayed()
        composeTestRule.onNodeWithTag("board_cell_01").assertIsDisplayed()
        composeTestRule.onNodeWithTag("board_cell_02").assertIsDisplayed()

        // Сохраняем скриншот
        val screenshot = composeTestRule.onRoot().captureToImage()
        saveScreenshot(screenshot, "03_game_over_win")
    }

    @Test
    fun generateScreenshotGameOverDraw() {
        val viewModel = TicTacToeViewModel()
        
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = viewModel)
        }

        // Начинаем игру
        composeTestRule.onNodeWithTag("btn_start").performClick()
        
        // Делаем ходы, приводящие к ничьей (без победных линий)
        composeTestRule.onNodeWithTag("board_cell_00").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_01").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_02").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_04").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_03").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_06").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_05").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_08").performClick() // O
        composeTestRule.onNodeWithTag("board_cell_07").performClick() // X - ничья

        // Ждем завершения анимации
        Thread.sleep(500)

        // Проверяем, что игра в состоянии GameOver с ничьей
        composeTestRule.onNodeWithTag("screen_game_over").assertIsDisplayed()
        composeTestRule.onNodeWithText("Ничья!").assertIsDisplayed()

        // Сохраняем скриншот
        val screenshot = composeTestRule.onRoot().captureToImage()
        saveScreenshot(screenshot, "04_game_over_draw")
    }

    @Test
    fun generateScreenshotNewGameReset() {
        val viewModel = TicTacToeViewModel()
        
        composeTestRule.setContent {
            TicTacToeScreen(viewModel = viewModel)
        }

        // Начинаем игру
        composeTestRule.onNodeWithTag("btn_start").performClick()
        
        // Делаем несколько ходов
        composeTestRule.onNodeWithTag("board_cell_00").performClick() // X
        composeTestRule.onNodeWithTag("board_cell_01").performClick() // O
        
        // Нажимаем "Новая игра"
        composeTestRule.onNodeWithTag("btn_new_game").performClick()

        // Проверяем, что вернулись в состояние Idle
        composeTestRule.onNodeWithTag("screen_idle").assertIsDisplayed()
        composeTestRule.onNodeWithText("Крестики-нолики").assertIsDisplayed()
        composeTestRule.onNodeWithText("Начать игру").assertIsDisplayed()

        // Сохраняем скриншот
        val screenshot = composeTestRule.onRoot().captureToImage()
        saveScreenshot(screenshot, "05_new_game_reset")
    }

    /**
     * Сохраняет скриншот в файл
     */
    private fun saveScreenshot(bitmap: androidx.compose.ui.graphics.ImageBitmap, filename: String) {
        val timestamp = SimpleDateFormat("yyyyMMdd_HHmmss", Locale.getDefault()).format(Date())
        val screenshotFile = File("docs/screens", "${filename}_${timestamp}.png")
        
        FileOutputStream(screenshotFile).use { stream ->
            bitmap.asAndroidBitmap().compress(android.graphics.Bitmap.CompressFormat.PNG, 100, stream)
        }
        
        println("Скриншот сохранен: ${screenshotFile.absolutePath}")
    }
}