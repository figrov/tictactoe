package com.example.game.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.game.presentation.TicTacToeViewModel
import com.example.game.presentation.UiIntent
import org.junit.Rule
import org.junit.Test

class ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5
    )

    @Test
    fun captureAllGameScreens() {
        val viewModel = TicTacToeViewModel(SavedStateHandle())

        // 1. Стартовый экран (Idle)
        paparazzi.snapshot("01_idle") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 2. Активная партия с ходами X и O
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        paparazzi.snapshot("02_playing_moves") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 3. Победа X (линия 0-1-2)
        viewModel.onIntent(UiIntent.CellClicked(3)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X победил
        paparazzi.snapshot("03_game_over_win") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 4. Новый раунд (проверка сохранения счёта X: 1)
        viewModel.onIntent(UiIntent.NewRound)
        paparazzi.snapshot("04_new_round_score_kept") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 5. Сброс (Новая игра -> Idle)
        viewModel.onIntent(UiIntent.NewGame)
        paparazzi.snapshot("05_new_game_reset") {
            TicTacToeScreen(viewModel = viewModel)
        }
    }
}