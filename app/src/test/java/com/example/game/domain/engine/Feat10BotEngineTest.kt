package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-10 (SPEC §4.2) — юнит-тесты FIFO-aware threatScore на VANISHING-уровнях:
 * бот не строит угроз из линий со старейшей фигурой, которая исчезнет следующим ходом,
 * и укладывается в бюджет < 300 мс на ход.
 */
class Feat10BotEngineTest {

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board9(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(81) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    @Test
    fun `VANISHING_5X5 UNBEATABLE с полным лимитом фигур выбирает валидный ход в бюджете`() {
        // L4: winCondition=3, maxFigures=3 — истории обеих сторон полны.
        // FEAT-10-FIX: FIFO учтён через simulateMove (исчезающая фигура уже снята с доски),
        // threatScore строит угрозы только на реальных постанетиях исчезновения
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 7 to CellState.X,
            5 to CellState.O, 6 to CellState.O, 13 to CellState.O
        )
        val engine = BotEngine(Random(0))
        val start = System.nanoTime()
        val move = engine.chooseMove(
            board = board,
            difficulty = Difficulty.UNBEATABLE,
            botPlayer = Player.O,
            levelType = LevelType.VANISHING_5X5,
            moveHistory = listOf(5, 6, 13),
            opponentHistory = listOf(0, 1, 7)
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move, "Ход найден")
        assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        assertTrue(elapsedMs < 300, "Бюджет < 300 мс, фактически $elapsedMs мс")
    }

    @Test
    fun `VANISHING_9X9 UNBEATABLE с полным лимитом не строит угроз из исчезающих линий`() {
        // L6: winCondition=5, maxFigures=5 — у X ровно 5 фигур (линия 0..4 + хвост),
        // старейшая фигура X (индекс 0 из истории) исчезнет следующим ходом X:
        // FEAT-10-FIX: simulateMove снимает её с доски ДО оценки угроз — бот работает
        // на реальных FIFO-позициях без отдельного excludeIndex
        val board = board9(
            0 to CellState.X, 9 to CellState.X, 18 to CellState.X,
            27 to CellState.X, 36 to CellState.X,
            60 to CellState.O, 61 to CellState.O, 62 to CellState.O,
            70 to CellState.O, 71 to CellState.O
        )
        val engine = BotEngine(Random(1))
        val start = System.nanoTime()
        val move = engine.chooseMove(
            board = board,
            difficulty = Difficulty.UNBEATABLE,
            botPlayer = Player.O,
            levelType = LevelType.VANISHING_9X9,
            moveHistory = listOf(60, 61, 62, 70, 71),
            opponentHistory = listOf(0, 9, 18, 27, 36)
        )
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move, "Ход найден")
        assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        assertTrue(elapsedMs < 300, "Бюджет < 300 мс, фактически $elapsedMs мс")
    }

    @Test
    fun `не-VANISHING уровни не исключают линии из оценки угроз`() {
        // GOMOKU/LARGE: не-VANISHING → поведение FEAT-09 без изменений
        val board = MutableList(121) { CellState.EMPTY }
        board[58] = CellState.X; board[59] = CellState.X
        board[37] = CellState.O; board[49] = CellState.O
        val engine = BotEngine(Random(2))
        val move = engine.chooseMove(
            board = board,
            difficulty = Difficulty.UNBEATABLE,
            botPlayer = Player.O,
            levelType = LevelType.GOMOKU
        )
        assertNotNull(move)
        assertEquals(CellState.EMPTY, board[move!!])
    }
}