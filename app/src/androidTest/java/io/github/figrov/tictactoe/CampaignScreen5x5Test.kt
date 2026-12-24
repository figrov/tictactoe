package io.github.figrov.tictactoe

import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.performClick
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import io.github.figrov.tictactoe.presentation.UiIntent
import io.github.figrov.tictactoe.ui.CampaignContent
import io.github.figrov.tictactoe.ui.UiTags
import org.junit.Assert.assertEquals
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-05 — Compose UI-тест: сетка 5×5 (Уровень 3) — все ячейки
 * с тегами cell_0..cell_24 (UiTags.CELL_PREFIX) отображаются и кликабельны.
 */
@RunWith(AndroidJUnit4::class)
class CampaignScreen5x5Test {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val level3State = CampaignUiState(
        currentScreen = GameScreen.GameBoard,
        board = List(25) { CellState.EMPTY },
        status = GameStatus.Playing(Player.X),
        gameMode = GameMode.PVE,
        difficulty = Difficulty.MEDIUM,
        playerSide = Player.X,
        selectedLevel = CampaignEngine.getLevelInfo(3),
        campaignState = CampaignState(lives = 5, currentLevel = 3, completedLevels = setOf(1, 2))
    )

    @Test
    fun level3_5x5_grid_all_25_cells_displayed_and_clickable() {
        val clickedIndices = mutableListOf<Int>()
        composeTestRule.setContent {
            CampaignContent(
                state = level3State,
                onIntent = { intent ->
                    if (intent is UiIntent.CellClicked) clickedIndices.add(intent.index)
                }
            )
        }

        composeTestRule.onNodeWithTag(UiTags.BOARD).assertIsDisplayed()

        for (index in 0 until 25) {
            composeTestRule.onNodeWithTag(UiTags.CELL_PREFIX + index)
                .assertIsDisplayed()
                .performClick()
        }

        assertEquals("Все 25 ячеек обязаны быть кликабельны", 25, clickedIndices.size)
        assertEquals((0 until 25).toList(), clickedIndices)
    }
}
