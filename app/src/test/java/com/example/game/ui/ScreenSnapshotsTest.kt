package com.example.game.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.game.domain.engine.BotEngine
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.presentation.GameViewModel
import com.example.game.presentation.UiIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.After
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Rule
import org.junit.Test
import kotlin.random.Random

@OptIn(ExperimentalCoroutinesApi::class)
class ScreenSnapshotsTest {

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
}
