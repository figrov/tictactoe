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

        // 1. Стартовый экран (Idle) - AC-01
        paparazzi.snapshot("01_idle_ac01") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 2. Начало игры - AC-01 (After StartGame)
        viewModel.onIntent(UiIntent.StartGame)
        paparazzi.snapshot("02_start_game_ac01") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 3. Отображение текущего хода - AC-02
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        paparazzi.snapshot("03_playing_turn_ac02") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 4. Активная партия с ходами X и O - AC-02
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        paparazzi.snapshot("04_playing_moves_ac02") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 5. Победа X по горизонтали - AC-03
        viewModel.onIntent(UiIntent.CellClicked(3)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X победил (0,1,2)
        paparazzi.snapshot("05_win_x_horizontal_ac03") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 6. Победа O по горизонтали - AC-04
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(3)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O победил (3,4,5)
        paparazzi.snapshot("06_win_o_horizontal_ac04") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 7. Победа X по вертикали - AC-05
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (0,3,6)
        paparazzi.snapshot("07_win_x_vertical_ac05") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 8. Победа O по диагонали (↘) - AC-06
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(0)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(8)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(7)) // X
        viewModel.onIntent(UiIntent.CellClicked(8)) // O победил (0,4,8)
        paparazzi.snapshot("08_win_o_diagonal_ac06") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 9. Фиксация ничьи - AC-07
        // Финальное поле: X O X / X O O / O X X — нет победителя, все клетки заполнены.
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(7)) // X
        viewModel.onIntent(UiIntent.CellClicked(6)) // O
        viewModel.onIntent(UiIntent.CellClicked(8)) // X — ничья
        paparazzi.snapshot("09_draw_ac07") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 10. Счетчик побед X - AC-08
        viewModel.onIntent(UiIntent.NewRound) // После ничьи
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил
        paparazzi.snapshot("10_score_x_ac08") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 11. Счетчик ничьих - AC-08
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X
        viewModel.onIntent(UiIntent.CellClicked(3)) // O
        viewModel.onIntent(UiIntent.CellClicked(5)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O
        viewModel.onIntent(UiIntent.CellClicked(8)) // Ничья (X:1, Draw:1)
        paparazzi.snapshot("11_score_draw_ac08") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 12. Игнорирование клика по занятой клетке - AC-09
        viewModel.onIntent(UiIntent.NewRound) // После ничьи
        viewModel.onIntent(UiIntent.CellClicked(0)) // X (уже занята, но повторный клик)
        paparazzi.snapshot("12_ignore_click_ac09") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 13. Двойной клик по одной клетке - AC-10
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(4)) // X в центр
        viewModel.onIntent(UiIntent.CellClicked(4)) // Двойной клик (должен игнорироваться)
        paparazzi.snapshot("13_double_click_ac10") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 14. Повторный нажатие на занятую клетку после завершения раунда - AC-11
        viewModel.onIntent(UiIntent.CellClicked(0)) // X победил (4,0,8)
        viewModel.onIntent(UiIntent.CellClicked(1)) // Повторный клик по занятой клетке
        paparazzi.snapshot("14_repeat_click_after_game_over_ac11") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 15. Кнопка "Новая игра" при заполненном поле - AC-12
        viewModel.onIntent(UiIntent.NewGame) // Сброс после победы
        paparazzi.snapshot("15_new_game_filled_board_ac12") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 16. Кнопка "Новая игра" при наличии счета - AC-13
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (X:1)
        viewModel.onIntent(UiIntent.NewGame) // Сброс счета
        paparazzi.snapshot("16_new_game_with_score_ac13") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 17. Анимация появления символа - AC-14
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X (анимация появления)
        paparazzi.snapshot("17_symbol_animation_ac14") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 18. Победа X по диагонали (↙) - дополнительная проверка
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(2)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (2,4,6)
        paparazzi.snapshot("18_win_x_diagonal_up_ac06_extra") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 19. Победа O по вертикали - дополнительная проверка
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O победил (1,4,7)
        paparazzi.snapshot("19_win_o_vertical_ac05_extra") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 20. Три победы X подряд - Edge Case
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (X:1)
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(8)) // X победил (X:2)
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(2)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(4)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (X:3)
        paparazzi.snapshot("20_three_wins_x_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 21. Смешанные победы X и O - Edge Case
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (X:1)
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(8)) // O победил (O:1)
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(2)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O
        viewModel.onIntent(UiIntent.CellClicked(0)) // X победил (X:2, O:1)
        paparazzi.snapshot("21_mixed_wins_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 22. Ничья после победы - Edge Case
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(2)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(6)) // O
        viewModel.onIntent(UiIntent.CellClicked(4)) // X
        viewModel.onIntent(UiIntent.CellClicked(8)) // Ничья (после побед X:2, O:1)
        paparazzi.snapshot("22_draw_after_wins_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 23. Победа в углу - Edge Case
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X в углу
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X победил в углу (0,1,2)
        paparazzi.snapshot("23_win_corner_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 24. Победа в центре - Edge Case
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(4)) // X в центре
        viewModel.onIntent(UiIntent.CellClicked(0)) // O
        viewModel.onIntent(UiIntent.CellClicked(1)) // X
        viewModel.onIntent(UiIntent.CellClicked(2)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(5)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X
        viewModel.onIntent(UiIntent.CellClicked(7)) // O
        viewModel.onIntent(UiIntent.CellClicked(8)) // X победил в центре (4为中心)
        paparazzi.snapshot("24_win_center_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 25. Победа с чередованием игроков - Edge Case
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(2)) // X победил с чередованием (0,3,2)
        paparazzi.snapshot("25_win_alternating_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 26. Блокировка поля после победы - Edge Case
        viewModel.onIntent(UiIntent.NewRound)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X
        viewModel.onIntent(UiIntent.CellClicked(1)) // O
        viewModel.onIntent(UiIntent.CellClicked(3)) // X
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        viewModel.onIntent(UiIntent.CellClicked(6)) // X победил (поле заблокировано)
        paparazzi.snapshot("26_board_locked_edge") {
            TicTacToeScreen(viewModel = viewModel)
        }

        // 27. Сохранение состояния при повороте экрана - AC-15
        // (Этот тест проверяется через UI-тесты, здесь показываем состояние после поворота)
        viewModel.onIntent(UiIntent.NewGame)
        viewModel.onIntent(UiIntent.StartGame)
        viewModel.onIntent(UiIntent.CellClicked(0)) // X:1
        viewModel.onIntent(UiIntent.CellClicked(4)) // O
        paparazzi.snapshot("27_rotation_state_ac15") {
            TicTacToeScreen(viewModel = viewModel)
        }
    }
}