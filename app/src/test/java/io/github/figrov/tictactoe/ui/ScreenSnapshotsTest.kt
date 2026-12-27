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
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-05 — скриншот-тесты ключевых экранов (Уровни 3–4, поле 5×5).
 * Строго 5 PNG копируются в docs/screens/ (фильтр feat05_ в updateDocsScreens).
 * Регрессионные фичи живут в RegressionSnapshotsTest и в docs/screens/ не попадают.
 */
class ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    // ===== Вспомогательные построения состояний =====

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun campaignBeforeLevel3() =
        CampaignState(lives = 5, currentLevel = 3, completedLevels = setOf(1, 2))

    private fun campaignBeforeLevel4() =
        CampaignState(lives = 5, currentLevel = 4, completedLevels = setOf(1, 2, 3))

    // ===== Кадр 1: карта-сага с открытыми Уровнями 3–4 (AC-01) =====

    @Test
    fun feat05_sagaMapLevels3And4Available() {
        val state = CampaignUiState(campaignState = campaignBeforeLevel3())
        val campaign = state.campaignState

        // AC-01: после Уровня 2 открыты Уровни 3 (текущий) и далее 4
        assertTrue("Узел 1 пройден", campaign.completedLevels.contains(1))
        assertTrue("Узел 2 пройден", campaign.completedLevels.contains(2))
        assertTrue(
            "Узел 3 — текущий и доступен",
            !campaign.completedLevels.contains(3) && 3 == campaign.currentLevel && campaign.lives > 0
        )
        // Узлы 5-7 ещё заблокированы
        for (n in 5..7) {
            assertFalse("Узел $n заблокирован", campaign.completedLevels.contains(n) || n == campaign.currentLevel)
        }
        assertEquals("2/7", state.levelsProgress)
        assertEquals("5", state.heartsCount)

        paparazzi.snapshot("feat05_01_saga_map_l3_l4_open") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: старт Уровня 3 (сетка 5×5, пустое поле) (AC-02/AC-06/AC-07) =====

    @Test
    fun feat05_level3StartEmpty5x5Board() {
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = List(25) { CellState.EMPTY },
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(3),
            campaignState = campaignBeforeLevel3(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )

        // AC-02/AC-07: поле 5x5 = 25 ячеек (cell_0..cell_24)
        assertEquals(25, state.board.size)
        assertTrue(state.board.all { it == CellState.EMPTY })
        assertEquals("Ур. 3 • Среднее поле 5×5", state.levelInfoText)
        assertNull(state.vanishingOldestFigureIndex)
        assertEquals("5", state.heartsCount)

        paparazzi.snapshot("feat05_02_level3_start_5x5") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: активный ход на Уровне 4 — пульсация старейшей фигуры (AC-03/AC-04) =====

    @Test
    fun feat05_level4VanishingOldestFigurePulse() {
        // FEAT-13 (SPEC §3): L4 VANISHING_5X5 — «вилочный» баланс: winCondition = 4, maxFigures = 5.
        // X: {0,1,10,15,20} — ровно 5 фигур (лимит), O: {5,13,14} — ход X
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 10 to CellState.X,
            15 to CellState.X, 20 to CellState.X,
            5 to CellState.O, 13 to CellState.O, 14 to CellState.O
        )
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = campaignBeforeLevel4(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM,
            xMoves = listOf(0, 1, 10, 15, 20),
            oMoves = listOf(5, 13, 14)
        )

        // AC-04: 5 фигур на поле + ход игрока -> пульсирует старейшая (индекс 0)
        val level = state.selectedLevel!!
        assertEquals("FEAT-13 §3: баланс L4 — maxFigures = 5 (winCondition + 1)", 5, level.maxFigures)
        assertEquals("FEAT-13: победа L4 — 4 в ряд", 4, level.winCondition)
        assertEquals(5, state.board.count { it == CellState.X })
        assertEquals("Старейшая фигура X — индекс 0", 0, state.vanishingOldestFigureIndex)
        // Самопроверка: движок согласен, что партия ещё идёт (нет случайной победы)
        val engineStatus = GameRules.evaluate(board, level.winCondition)
        assertTrue("Позиция должна быть активной: $engineStatus", engineStatus is GameStatus.Playing)

        paparazzi.snapshot("feat05_03_level4_vanishing_oldest_pulse") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: победа 4 в ряд на 5×5 (WinLineOverlay + WinDialog) (AC-02) =====

    @Test
    fun feat05_level3Win4InRowDialog() {
        // X: {0,1,2,3} — верхний ряд; O: {5,12,14,21}
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.X,
            5 to CellState.O, 12 to CellState.O, 14 to CellState.O, 21 to CellState.O
        )
        val winLine = listOf(0, 1, 2, 3)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.X, winLine),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(3),
            campaignState = campaignBeforeLevel3(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )

        // Самопроверка: движок подтверждает победу X именно этой линией
        val engineStatus = GameRules.evaluate(board, 4)
        assertTrue("Движок обязан увидеть победу: $engineStatus", engineStatus is GameStatus.Win)
        assertEquals(Player.X, (engineStatus as GameStatus.Win).winner)
        assertEquals(winLine, engineStatus.winningLine)
        assertEquals(4, state.status.let { (it as GameStatus.Win).winningLine.size })
        // WinDialog: победитель == сторона игрока
        assertTrue(state.status.let { (it as GameStatus.Win).winner == state.playerSide })
        assertNull(state.livesLostBadge)

        paparazzi.snapshot("feat05_04_level3_win_4inrow_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 5: поражение — бот собрал 4 в ряд (LossDialog + бейдж -1 ❤️) =====

    @Test
    fun feat05_level4LossDialog() {
        // FEAT-13 §3: L4 — лимит 5, победа 4 в ряд. O: {5,6,7,8} — четвёрка ряда 1 (победа бота);
        // X: {0,12,14}
        val board = board5(
            5 to CellState.O, 6 to CellState.O, 7 to CellState.O, 8 to CellState.O,
            0 to CellState.X, 12 to CellState.X, 14 to CellState.X
        )
        val winLine = listOf(5, 6, 7, 8)
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Win(Player.O, winLine),
            playerSide = Player.X,
            selectedLevel = CampaignEngine.getLevelInfo(4),
            campaignState = campaignBeforeLevel4(),
            gameMode = GameMode.PVE,
            difficulty = Difficulty.MEDIUM
        )

        // Самопроверка: движок подтверждает победу O именно этой линией (winCondition уровня = 4)
        val engineStatus = GameRules.evaluate(board, state.selectedLevel!!.winCondition)
        assertTrue("Движок обязан увидеть победу: $engineStatus", engineStatus is GameStatus.Win)
        assertEquals(Player.O, (engineStatus as GameStatus.Win).winner)
        assertEquals(winLine, engineStatus.winningLine)
        // LossDialog: победитель != сторона игрока
        assertFalse(state.status.let { (it as GameStatus.Win).winner == state.playerSide })
        assertEquals("-1 ❤️", state.livesLostBadge)
        assertNotNull(state.selectedLevel)

        paparazzi.snapshot("feat05_05_level4_loss_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}
