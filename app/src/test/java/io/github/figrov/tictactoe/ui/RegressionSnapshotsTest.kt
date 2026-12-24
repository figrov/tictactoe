package io.github.figrov.tictactoe.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.GameViewModel
import io.github.figrov.tictactoe.presentation.UiIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

/**
 * Регрессионные скриншот-тесты для закрытых фич (FEAT-03 и базовый игровой экран).
 * Скриншоты из этого класса НЕ копируются в docs/screens/ (фильтрация в updateDocsScreens).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class RegressionSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private val dispatcher = StandardTestDispatcher()

    @Before
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @After
    fun tearDown() { Dispatchers.resetMain() }

    private fun vm(botDelayMs: Long = 0L) = GameViewModel(
        savedStateHandle = SavedStateHandle(),
        botEngine = BotEngine(Random(0)),
        botDispatcher = dispatcher,
        botDelayMs = botDelayMs
    )

    @Test
    fun captureAllGameScreens() = runTest(dispatcher) {
        val viewModel = vm()

        paparazzi.snapshot("01_idle") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.SelectMode(GameMode.PVP))
        viewModel.onIntent(UiIntent.CellClicked(0))
        viewModel.onIntent(UiIntent.CellClicked(4))
        viewModel.onIntent(UiIntent.CellClicked(1))
        paparazzi.snapshot("02_playing_moves") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.CellClicked(3))
        viewModel.onIntent(UiIntent.CellClicked(2))
        paparazzi.snapshot("03_game_over_win") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.SelectMode(GameMode.PVP))
        listOf(0, 1, 2, 4, 3, 5, 7, 6, 8).forEach { viewModel.onIntent(UiIntent.CellClicked(it)) }
        paparazzi.snapshot("04_game_over_draw") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.NewGame)
        paparazzi.snapshot("05_new_game_reset") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.SelectMode(GameMode.PVE))
        paparazzi.snapshot("06_pve_difficulty_selection") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.SelectDifficulty(Difficulty.MEDIUM))
        paparazzi.snapshot("06b_pve_side_selection") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        viewModel.onIntent(UiIntent.SelectSide(Player.X))
        viewModel.onIntent(UiIntent.CellClicked(4))
        advanceUntilIdle()
        paparazzi.snapshot("07_pve_bot_move") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }
    }

    @Test
    fun captureBoardLockedDuringBotThinking() = runTest(dispatcher) {
        val viewModel = vm(botDelayMs = 500L)

        viewModel.onIntent(UiIntent.SelectMode(GameMode.PVE))
        viewModel.onIntent(UiIntent.SelectDifficulty(Difficulty.MEDIUM))
        viewModel.onIntent(UiIntent.SelectSide(Player.X))
        viewModel.onIntent(UiIntent.CellClicked(4))

        assertTrue(
            "Ожидали isBoardLocked=true во время раздумья бота",
            viewModel.uiState.value.isBoardLocked
        )

        paparazzi.snapshot("08_board_locked_bot_thinking") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        advanceUntilIdle()
    }

    @Test
    fun captureFeat03ScoreboardRematchAndSideSelection() = runTest(dispatcher) {
        val viewModel = vm(botDelayMs = 500L)

        viewModel.onIntent(UiIntent.SelectMode(GameMode.PVE))
        viewModel.onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
        viewModel.onIntent(UiIntent.SelectSide(Player.O))

        assertTrue(viewModel.uiState.value.isBoardLocked)
        assertEquals(Player.O, viewModel.uiState.value.playerSide)
        paparazzi.snapshot("09_pve_side_o_bot_thinking_first_move") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        advanceUntilIdle()
        assertEquals(1, viewModel.uiState.value.board.count { it == io.github.figrov.tictactoe.domain.model.CellState.X })
        paparazzi.snapshot("10_pve_side_o_bot_made_first_x_move") {
            TicTacToeContent(state = viewModel.uiState.value, onIntent = viewModel::onIntent)
        }

        val pvp = vm()
        pvp.onIntent(UiIntent.SelectMode(GameMode.PVP))
        pvp.onIntent(UiIntent.CellClicked(0))
        pvp.onIntent(UiIntent.CellClicked(3))
        pvp.onIntent(UiIntent.CellClicked(1))
        pvp.onIntent(UiIntent.CellClicked(4))
        pvp.onIntent(UiIntent.CellClicked(2))
        assertEquals(1, pvp.uiState.value.xWins)
        paparazzi.snapshot("11_game_over_scoreboard_rematch_menu") {
            TicTacToeContent(state = pvp.uiState.value, onIntent = pvp::onIntent)
        }

        pvp.onIntent(UiIntent.Rematch)
        paparazzi.snapshot("12_rematch_score_kept") {
            TicTacToeContent(state = pvp.uiState.value, onIntent = pvp::onIntent)
        }

        pvp.onIntent(UiIntent.BackToMenu)
        paparazzi.snapshot("13_back_to_menu_score_reset") {
            TicTacToeContent(state = pvp.uiState.value, onIntent = pvp::onIntent)
        }
    }
}
