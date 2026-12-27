package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-06 — скриншот-тесты ключевых экранов (Уровни 5–6, поле 9×9).
 * Строго 6 PNG с префиксом feat06_ копируются в docs/screens/
 * (фильтр feat06_ в задаче updateDocsScreens).
 * Старики FEAT-05 остаются в ScreenSnapshotsTest и в docs/screens/ не попадают.
 */
class Feat06ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    // ===== Вспомогательные построения состояний =====

    private fun board9(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(81) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun campaignBeforeLevel5() =
        CampaignState(lives = 5, currentLevel = 5, completedLevels = setOf(1, 2, 3, 4))

    private fun campaignBeforeLevel6() =
        CampaignState(lives = 5, currentLevel = 6, completedLevels = setOf(1, 2, 3, 4, 5))

    // ===== Кадр 1: карта-сага с открытыми Уровнями 5–6 (SPEC: feat06_01_map) =====

    @Test
    fun feat06_sagaMapLevels5And6Region() {
        val state = CampaignUiState(campaignState = campaignBeforeLevel5())
        val campaign = state.campaignState

        // Уровни 1–4 пройдены, текущий — 5 (жёлтый активный узел), 6-й ждёт своей очереди
        assertTrue("Узлы 1–4 пройдены", (1..4).all { campaign.completedLevels.contains(it) })
        assertFalse("Узел 5 ещё не пройден", campaign.completedLevels.contains(5))
        assertEquals(5, campaign.currentLevel)
        assertTrue("Узел 5 активен (жёлтый)", !campaign.completedLevels.contains(5) && 5 == campaign.currentLevel && campaign.lives > 0)
        assertFalse("Узел 7 заблокирован", campaign.completedLevels.contains(7) || 7 == campaign.currentLevel)
        assertEquals("4/7", state.levelsProgress)
        assertEquals("5", state.heartsCount)

        paparazzi.snapshot("feat06_01_map") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: старт Уровня 5 — пустое поле 9×9 (SPEC: feat06_02_large_9x9_start) =====

    @Test
    fun feat06_large9x9StartEmptyBoard() {
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = List(81) { CellState.EMPTY },
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(5),
            campaignState = campaignBeforeLevel5(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )

        // 9x9 = 81 клетка (cell_0..cell_80), всё пусто, без пульсации
        assertEquals(81, state.board.size)
        assertTrue(state.board.all { it == CellState.EMPTY })
        assertEquals("Ур. 5 • Большое поле 9×9", state.levelInfoText)
        assertNull(state.vanishingOldestFigureIndex)
        assertEquals(5, state.selectedLevel?.winCondition)
        assertNull(state.selectedLevel?.maxFigures)

        paparazzi.snapshot("feat06_02_large_9x9_start") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: Уровень 6 — 6 фигур игрока (лимит FEAT-13), пульсация старейшей (feat06_03) =====

    @Test
    fun feat06_vanishingOldestFigurePulse() {
        // X: 6 фигур (лимит FEAT-13: maxFigures = winCondition + 1), ход X; O: 5 фигур — без 5 в ряд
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
            campaignState = campaignBeforeLevel6(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            xMoves = listOf(40, 41, 42, 45, 46, 49),
            oMoves = listOf(30, 31, 43, 55, 56)
        )

        // AC-03: ровно 6 фигур игрока + его ход -> пульсирует старейшая (индекс 40)
        val level = state.selectedLevel!!
        assertEquals("FEAT-13: L6 maxFigures = 6 (winCondition + 1)", 6, level.maxFigures)
        assertEquals(6, state.board.count { it == CellState.X })
        assertEquals(5, state.board.count { it == CellState.O })
        assertEquals("Старейшая фигура X — индекс 40", 40, state.vanishingOldestFigureIndex)
        val engineStatus = GameRules.evaluate(board, level.winCondition)
        assertTrue("Позиция должна быть активной: $engineStatus", engineStatus is GameStatus.Playing)

        paparazzi.snapshot("feat06_03_vanishing_pulse") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: Уровень 6 — поле после 7-го хода, FIFO-удаление видно (AC-02: feat06_04) =====

    @Test
    fun feat06_vanishingFifoAfterSixthMove() {
        // После 7-го хода X (FEAT-13: FIFO срабатывает на 7-м, лимит 6): старейшая (40) стёрта,
        // новая стоит в 60. X: {41,42,45,46,49,60} = 6 фигур; O: {30,31,43,55,56} = 5 фигур; ход O.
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
            campaignState = campaignBeforeLevel6(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            xMoves = listOf(41, 42, 45, 46, 49, 60),
            oMoves = listOf(30, 31, 43, 55, 56)
        )

        // AC-02: клетка 40 пуста (FIFO), лимит 6 у X соблюдён; у O 5 < 6 — её очередь не пульсирует
        assertEquals("Клетка 40 очищена FIFO-удалением", CellState.EMPTY, state.board[40])
        assertEquals("Новая фигура стоит в 60", CellState.X, state.board[60])
        assertEquals("Лимит X: не больше 6 фигур (FEAT-13)", 6, state.board.count { it == CellState.X })
        assertEquals("Лимит O: не больше 6 фигур", 5, state.board.count { it == CellState.O })
        // Очередь O: у неё 5 фигур < лимита 6 — старейшая ещё не «обречена»
        assertNull("У O 5 < 6 — пульсации нет (FEAT-13)", state.vanishingOldestFigureIndex)
        val engineStatus = GameRules.evaluate(board, state.selectedLevel!!.winCondition)
        assertTrue("Позиция должна быть активной: $engineStatus", engineStatus is GameStatus.Playing)

        paparazzi.snapshot("feat06_04_vanishing_fifo") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: центрированный диалог победы на 9×9 (AC-B1, SPEC: feat06_05_win_dialog) =====

    @Test
    fun feat06WinDialogCentered() {
        // X: 0,1,2,3,4 — верхний ряд; O: 9,11,13,15 — разбросано
        val board = board9(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.X, 4 to CellState.X,
            9 to CellState.O, 11 to CellState.O, 13 to CellState.O, 15 to CellState.O
        )
        val winLine = listOf(0, 1, 2, 3, 4)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, winLine),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(5),
            campaignState = campaignBeforeLevel5(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )

        // Самопроверка: движок подтверждает победу X именно этой линией
        val engineStatus = GameRules.evaluate(board, 5)
        assertTrue("Движок обязан увидеть победу: $engineStatus", engineStatus is GameStatus.Win)
        assertEquals(Player.X, (engineStatus as GameStatus.Win).winner)
        assertEquals(winLine, engineStatus.winningLine)
        assertEquals(5, state.status.let { (it as GameStatus.Win).winningLine.size })
        assertTrue("Победитель — игрок: показываем WinDialog", state.status.let { (it as GameStatus.Win).winner == state.playerSide })
        assertNull(state.livesLostBadge)

        paparazzi.snapshot("feat06_05_win_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 6: индикатор раздумий бота на 9×9 (SPEC: feat06_06_ai_thinking) =====

    @Test
    fun feat06BotThinkingIndicator() {
        // X только что сыграл в центр (40), ход O, доска заблокирована
        val board = board9(40 to CellState.X)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.O),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(5),
            campaignState = campaignBeforeLevel5(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            isBoardLocked = true
        )

        assertEquals(81, state.board.size)
        assertTrue("AC: индикатор бота виден только при PVE + ход бота + блокировка", state.isBotThinking)
        assertEquals(CellState.X, state.board[40])

        paparazzi.snapshot("feat06_06_ai_thinking") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}
