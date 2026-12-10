package com.example.game.ui

import androidx.lifecycle.SavedStateHandle
import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.example.game.domain.engine.BotEngine
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.Player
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
import org.junit.Assert.assertEquals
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
        assertEquals(1, viewModel.uiState.value.board.count { it == com.example.game.domain.model.CellState.X })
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

    @Test
    fun captureSagaMapScreens() = runTest(dispatcher) {
        val campaignViewModel = com.example.game.presentation.CampaignViewModel(
            savedStateHandle = SavedStateHandle()
        )

        paparazzi.snapshot("01_saga_map_idle") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }

        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.PlayCurrentLevel)
        paparazzi.snapshot("02_saga_map_level_starting") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }
    }

    @Test
    fun captureLevel2Screens() = runTest(dispatcher) {
        // Создаем отдельный CampaignViewModel для прохождения уровня 1
        val campaignViewModel1 = com.example.game.presentation.CampaignViewModel(
            savedStateHandle = SavedStateHandle()
        )

        // Запускаем уровень 1, чтобы пройти его
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        
        // Делаем победные ходы X, чтобы пройти уровень 1
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CellClicked(0)) // X
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CellClicked(3)) // O
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CellClicked(1)) // X
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CellClicked(4)) // O
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.CellClicked(2)) // X - победа
        advanceUntilIdle()
        
        // Дополнительная задержка для обработки результата игры
        advanceUntilIdle()
        
        // Возвращаемся на карту
        campaignViewModel1.onIntent(com.example.game.presentation.UiIntent.BackToCampaignMap)
        advanceUntilIdle()
        
        // Создаем новый CampaignViewModel для уровня 2
        val campaignViewModel2 = com.example.game.presentation.CampaignViewModel(
            savedStateHandle = SavedStateHandle()
        )
        
        // Запускаем уровень 2
        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()
        paparazzi.snapshot("level2_start") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }

        // Делаем ходы, чтобы активировать FIFO (4-й ход должен стереть 1-й)
        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CellClicked(0)) // X на 0
        advanceUntilIdle()
        paparazzi.snapshot("level2_x_move_1") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }

        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CellClicked(1)) // O на 1
        advanceUntilIdle()
        paparazzi.snapshot("level2_o_move_1") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }

        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CellClicked(2)) // X на 2
        advanceUntilIdle()
        paparazzi.snapshot("level2_x_move_2") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }

        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CellClicked(3)) // O на 3
        advanceUntilIdle()
        paparazzi.snapshot("level2_o_move_2") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }

        campaignViewModel2.onIntent(com.example.game.presentation.UiIntent.CellClicked(4)) // X на 4 (4-й ход X, должен стереть 1-й X)
        advanceUntilIdle()
        
        // Дополнительная задержка для обработки FIFO
        advanceUntilIdle()
        paparazzi.snapshot("level2_x_fifo_activated") {
            CampaignContent(state = campaignViewModel2.uiState.value, onIntent = campaignViewModel2::onIntent)
        }
    }

    @Test
    fun captureCampaignHUDAndDialogs() = runTest(dispatcher) {
        val campaignViewModel = com.example.game.presentation.CampaignViewModel(
            savedStateHandle = SavedStateHandle()
        )

        // 1. Скриншот HUD жизней на карте саги
        paparazzi.snapshot("hud_lives_campaign_map") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }

        // 2. Симулируем победу в уровне 1
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CampaignLevelSelect(1))
        advanceUntilIdle()
        
        // Делаем ходы для победы X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(0)) // X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(3)) // O
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(1)) // X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(4)) // O
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(2)) // X - победа
        advanceUntilIdle()
        
        // 3. Скриншот экрана Победы
        paparazzi.snapshot("dialog_win") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }

        // 4. Возвращаемся на карту, чтобы уровень 2 разблокировался
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.BackToCampaignMap)
        advanceUntilIdle()
        
        // 5. Теперь запускаем уровень 2
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CampaignLevelSelect(2))
        advanceUntilIdle()
        
        // 6. Делаем ходов для поражения (пусть O выиграет)
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(4)) // X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(0)) // O
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(1)) // X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(2)) // O
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(8)) // X
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(3)) // O - победа O, значит поражение X
        advanceUntilIdle()
        
        // 7. Скриншот экрана Поражения
        paparazzi.snapshot("dialog_loss") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }

        // 8. Симулируем ничью в уровне 3
        campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CampaignLevelSelect(3))
        advanceUntilIdle()
        
        // Заполняем все клетки для ничьи (используем реальную ничейную комбинацию)
        listOf(0, 1, 2, 4, 3, 5, 7, 6, 8).forEach { index ->
            campaignViewModel.onIntent(com.example.game.presentation.UiIntent.CellClicked(index))
            advanceUntilIdle()
        }
        
        // 9. Скриншот экрана Ничьей
        paparazzi.snapshot("dialog_draw") {
            CampaignContent(state = campaignViewModel.uiState.value, onIntent = campaignViewModel::onIntent)
        }

        // 10. Симулируем 0 жизней
        // Ручное обновление состояния для имитации 0 жизней
        val currentState = campaignViewModel.uiState.value
        val zeroLivesState = currentState.copy(
            campaignState = currentState.campaignState.copy(lives = 0)
        )
        
        // 11. Скриншот экрана с 0 жизнями (кнопка "Начать сначала")
        paparazzi.snapshot("0_lives_screen") {
            CampaignContent(state = zeroLivesState, onIntent = {})
        }
    }
}