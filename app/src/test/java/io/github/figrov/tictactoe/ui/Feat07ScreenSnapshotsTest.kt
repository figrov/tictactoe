package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import com.android.resources.ScreenOrientation
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-07 (Гомоку) — скриншот-тесты ключевых сцен (SPEC секция 6, feat07_*).
 * PNG с префиксом feat07_ копируются в docs/screens/ (фильтр updateDocsScreens).
 * Portrait-сцены; Landscape-сцены — в Feat07LandscapeSnapshotsTest ниже.
 */
class Feat07ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board9(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(81) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun campaignBeforeLevel7() =
        CampaignState(lives = 5, currentLevel = 7, completedLevels = setOf(1, 2, 3, 4, 5, 6))

    // ===== Кадр 1: карта-сага, активен Уровень 7 (SPEC: feat07_01_saga_map) =====

    @Test
    fun feat07_sagaMapLevel7Active() {
        val state = CampaignUiState(campaignState = campaignBeforeLevel7())
        assertEquals("6/7", state.levelsProgress)
        assertEquals(7, state.campaignState.currentLevel)

        paparazzi.snapshot("feat07_01_saga_map") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: 9×9 Portrait — отступы 8.dp, вся сетка видна (SPEC: feat07_02_portrait_9x9) =====

    @Test
    fun feat07_portrait9x9LargeBoardPadding() {
        val board = board9(
            40 to CellState.X, 41 to CellState.X, 48 to CellState.X,
            30 to CellState.O, 31 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(5),
            campaignState = CampaignState(lives = 5, currentLevel = 5, completedLevels = setOf(1, 2, 3, 4)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )
        assertEquals(9, state.boardSide, "AC-F5: 9×9 — внешние отступы 8.dp")
        assertEquals(81, state.board.size)

        paparazzi.snapshot("feat07_02_portrait_9x9") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: 9×9, лимит 6 набран (FEAT-13) — старейшая пульсирует пунктиром (feat07_04) =====

    @Test
    fun feat07_vanishingPulseDashedBorder() {
        val board = board9(
            40 to CellState.X, 41 to CellState.X, 42 to CellState.X, 45 to CellState.X, 46 to CellState.X,
            49 to CellState.X,
            30 to CellState.O, 31 to CellState.O, 43 to CellState.O, 55 to CellState.O, 56 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(6),
            campaignState = CampaignState(lives = 5, currentLevel = 6, completedLevels = setOf(1, 2, 3, 4, 5)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(40, 41, 42, 45, 46, 49),
            oMoves = listOf(30, 31, 43, 55, 56)
        )
        // AC-F4 (FEAT-13): пульсация ВСЕГДА — у X 6 фигур (=лимит winCondition + 1) и его ход
        assertEquals(40, state.vanishingOldestFigureIndex)
        assertEquals(9, state.boardSide)

        paparazzi.snapshot("feat07_04_vanishing_pulse") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: вспышка на клетке после FIFO-хода (SPEC: feat07_05_vanishing_flash) =====

    @Test
    fun feat07_vanishingFlashCell() {
        // После 7-го хода X (FEAT-13: FIFO на 7-м, лимит 6): старейшая (40) стёрта, новая в 60.
        // Вспышка — клетка 40
        val board = board9(
            41 to CellState.X, 42 to CellState.X, 45 to CellState.X, 46 to CellState.X,
            49 to CellState.X, 60 to CellState.X,
            30 to CellState.O, 31 to CellState.O, 43 to CellState.O, 55 to CellState.O, 56 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.O),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(6),
            campaignState = CampaignState(lives = 5, currentLevel = 6, completedLevels = setOf(1, 2, 3, 4, 5)),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(41, 42, 45, 46, 49, 60),
            oMoves = listOf(30, 31, 43, 55, 56),
            vanishFlashCellIndex = 40
        )
        assertEquals(CellState.EMPTY, state.board[40], "Клетка 40 очищена FIFO")
        assertEquals(40, state.vanishFlashCellIndex)

        paparazzi.snapshot("feat07_05_vanishing_flash") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: старт Гомоку 11×11 (SPEC: feat07_06_gomoku_board) =====

    @Test
    fun feat07_gomokuBoardStart() {
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = List(121) { CellState.EMPTY },
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = campaignBeforeLevel7(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE
        )
        assertEquals(11, state.boardSide)
        assertEquals(121, state.board.size)
        assertEquals(5, state.selectedLevel?.winCondition)
        assertNull(state.vanishingOldestFigureIndex)

        paparazzi.snapshot("feat07_06_gomoku_board") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: Гомоку 11×11 в панораме/зуме, индикатор масштаба (SPEC: feat07_07_gomoku_zoom) =====

    @Test
    fun feat07_gomokuZoomPan() {
        val board = board11(
            60 to CellState.X, 61 to CellState.X, 48 to CellState.X, 73 to CellState.X, 36 to CellState.X,
            49 to CellState.O, 62 to CellState.O, 74 to CellState.O, 87 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.O),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = campaignBeforeLevel7(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            isBoardLocked = true,
            xMoves = listOf(60, 61, 48, 73, 36),
            oMoves = listOf(49, 62, 74, 87),
            boardPanX = -40,
            boardPanY = -120
        )
        assertEquals(11, state.boardSide)
        assertEquals(-40, state.boardPanX, "AC-G3: offset панорамы применён")
        assertTrue(state.isBotThinking, "Индикатор раздумья бота виден")

        paparazzi.snapshot("feat07_07_gomoku_zoom") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 7: диалог победы Гомоку с линией победы (SPEC: feat07_08_win_dialog) =====

    @Test
    fun feat07_gomokuWinDialog() {
        // X: ряд 5, колонки 0..4 — пять в ряд; O разбросаны
        val board = board11(
            55 to CellState.X, 56 to CellState.X, 57 to CellState.X, 58 to CellState.X, 59 to CellState.X,
            0 to CellState.O, 12 to CellState.O, 24 to CellState.O, 36 to CellState.O
        )
        val winLine = listOf(55, 56, 57, 58, 59)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, winLine),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = campaignBeforeLevel7(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE
        )
        // Самопроверка: движок подтверждает победу X именно этой линией
        val engineStatus = GameRules.evaluate(board, 5)
        assertTrue(engineStatus is GameStatus.Win, "Движок обязан увидеть победу: $engineStatus")
        assertEquals(Player.X, (engineStatus as GameStatus.Win).winner)

        paparazzi.snapshot("feat07_08_win_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}

/**
 * Landscape-сцены FEAT-07: карта-сага и двухколоночный игровой макет (AC-F2/AC-F3).
 * Отдельный класс — свой DeviceConfig с orientation = LANDSCAPE.
 */
class Feat07LandscapeSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(
        deviceConfig = DeviceConfig.PIXEL_5.copy(orientation = ScreenOrientation.LANDSCAPE)
    )

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    @Test
    fun feat07_sagaMapLandscape() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 5,
                currentLevel = 7,
                completedLevels = setOf(1, 2, 3, 4, 5, 6)
            )
        )
        assertEquals("6/7", state.levelsProgress)

        paparazzi.snapshot("feat07_01_saga_map_landscape") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    @Test
    fun feat07_landscapeBoardTwoColumns() {
        // Гомоку 11×11 в Landscape — двухколоночный макет (SPEC: feat07_03_landscape_board)
        val board = board11(
            60 to CellState.X, 61 to CellState.X, 48 to CellState.X, 73 to CellState.X,
            49 to CellState.O, 62 to CellState.O, 74 to CellState.O, 87 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(7),
            campaignState = CampaignState(
                lives = 5,
                currentLevel = 7,
                completedLevels = setOf(1, 2, 3, 4, 5, 6)
            ),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.UNBEATABLE,
            xMoves = listOf(60, 61, 48, 73),
            oMoves = listOf(49, 62, 74, 87)
        )
        assertEquals(11, state.boardSide)

        paparazzi.snapshot("feat07_03_landscape_board") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}