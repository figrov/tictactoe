package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.CampaignEngine
import io.github.figrov.tictactoe.domain.engine.GameRules
import io.github.figrov.tictactoe.domain.engine.WinLines
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import kotlin.random.Random
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertSame
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test

/**
 * FEAT-06 — QA: движок 9×9 (Уровень 5 LARGE_9X9, Уровень 6 VANISHING_9X9).
 * AC-01 (победа 5 в ряд: горизонталь/вертикаль/обе диагонали),
 * AC-02 (FIFO-лимит 5 фигур), AC-04 (бюджет времени бота < 500 мс).
 */
class Feat06Engine9x9Test {

    private val vanishing9x9: LevelInfo = LevelInfo.all().first { it.type == LevelType.VANISHING_9X9 }
    private val large9x9: LevelInfo = LevelInfo.all().first { it.type == LevelType.LARGE_9X9 }

    private fun board9(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(81) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== AC-01: победа 5 в ряд на 9×9 (LARGE_9X9) =====

    @Test
    fun `AC-01 horizontal 5 in row wins on 9x9`() {
        val board = board9(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.X, 4 to CellState.X,
            9 to CellState.O, 10 to CellState.O, 20 to CellState.O
        )

        val status = GameRules.evaluate(board, winCondition = 5)
        assertTrue(status is GameStatus.Win, "Горизонталь 5 в ряд обязана быть победой: $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 1, 2, 3, 4), status.winningLine)
    }

    @Test
    fun `AC-01 vertical 5 in row wins on 9x9`() {
        val board = board9(
            0 to CellState.X, 9 to CellState.X, 18 to CellState.X, 27 to CellState.X, 36 to CellState.X,
            1 to CellState.O, 10 to CellState.O, 19 to CellState.O
        )

        val status = GameRules.evaluate(board, winCondition = 5)
        assertTrue(status is GameStatus.Win, "Вертикаль 5 в ряд обязана быть победой: $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 9, 18, 27, 36), (status as GameStatus.Win).winningLine)
    }

    @Test
    fun `AC-01 main diagonal 5 in row wins on 9x9`() {
        val board = board9(
            0 to CellState.X, 10 to CellState.X, 20 to CellState.X, 30 to CellState.X, 40 to CellState.X,
            1 to CellState.O, 11 to CellState.O, 12 to CellState.O
        )

        val status = GameRules.evaluate(board, winCondition = 5)
        assertTrue(status is GameStatus.Win, "Главная диагональ 5 в ряд обязана быть победой: $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 10, 20, 30, 40), (status as GameStatus.Win).winningLine)
    }

    @Test
    fun `AC-01 anti diagonal 5 in row wins on 9x9`() {
        // Вторичная диагональ: 8(r0c8), 16(r1c7), 24(r2c6), 32(r3c5), 40(r4c4)
        val board = board9(
            8 to CellState.O, 16 to CellState.O, 24 to CellState.O, 32 to CellState.O, 40 to CellState.O,
            0 to CellState.X, 10 to CellState.X, 11 to CellState.X
        )

        val status = GameRules.evaluate(board, winCondition = 5)
        assertTrue(status is GameStatus.Win, "Вторичная диагональ 5 в ряд обязана быть победой: $status")
        assertEquals(Player.O, (status as GameStatus.Win).winner)
        assertEquals(listOf(8, 16, 24, 32, 40), (status as GameStatus.Win).winningLine)
    }

    @Test
    fun `AC-01 four in row plus stray figure is not a win on 9x9`() {
        val board = board9(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.X, 9 to CellState.X,
            1 to CellState.O
        )

        val status = GameRules.evaluate(board, winCondition = 5)
        assertTrue(
            status is GameStatus.Playing,
            "4 в ряд + разбросанная 5-я фигура — НЕ победа (нужен ряд из 5): $status"
        )
    }

    @Test
    fun `AC-B4 win lines for 9x9 win5 are generated once and cached`() {
        val first = WinLines.cachedWinLines(81, 5)
        val second = WinLines.cachedWinLines(81, 5)

        // 45 горизонталей + 45 вертикалей + 25 главных диагоналей + 25 вторичных = 140
        assertEquals(140, first.size, "На 9x9 при win=5 ровно 140 выигрышных линий")
        assertSame(second, first, "Второй вызов обязан вернуть кэш, а не пересчитывать линии")
    }

    // ===== AC-02: FIFO-лимит 6 фигур на VANISHING_9X9 (FEAT-13 §3: maxFigures = winCondition + 1) =====

    @Test
    fun `AC-02 level 6 config is 9x9 win5 maxFigures6`() {
        assertEquals(LevelType.VANISHING_9X9, vanishing9x9.type)
        assertEquals(9, vanishing9x9.boardSize)
        assertEquals(5, vanishing9x9.winCondition)
        assertEquals(6, vanishing9x9.maxFigures, "FEAT-13: запасная фигура для удержания четвёрки")
        assertEquals(LevelType.LARGE_9X9, large9x9.type)
        assertEquals(9, large9x9.boardSize)
        assertEquals(5, large9x9.winCondition)
        assertNull(large9x9.maxFigures, "Уровень 5 — классика, без лимита фигур")
    }

    @Test
    fun `AC-02 seventh player move removes oldest figure via FIFO on 9x9`() {
        // X: 6 фигур (лимит), O: 5 фигур
        val board = board9(
            10 to CellState.X, 11 to CellState.X, 12 to CellState.X, 20 to CellState.X, 21 to CellState.X,
            49 to CellState.X,
            30 to CellState.O, 31 to CellState.O, 32 to CellState.O, 40 to CellState.O, 41 to CellState.O
        )
        val moveHistory = listOf(10, 11, 12, 20, 21, 49)

        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 60,
            levelType = LevelType.VANISHING_9X9,
            moveHistory = moveHistory
        )

        assertNotNull(result, "7-й ход на свободную клетку обязан приниматься")
        assertEquals(10, result!!.removedFigureIndex, "FIFO: самая старая фигура X (10) исчезает ПЕРЕД новой")
        assertEquals(CellState.EMPTY, result.board[10], "Клетка 10 очищена FIFO")
        assertEquals(CellState.X, result.board[60], "Новая фигура стоит в 60")
        assertEquals(6, result.board.count { it == CellState.X }, "У X не больше 6 фигур (FEAT-13)")
        assertEquals(5, result.board.count { it == CellState.O }, "Фигуры O не тронуты")
        assertFalse(result.isGameOver, "Игра не завершена: у X остались фигуры")
    }

    @Test
    fun `AC-02 sixth player move does not remove any figure`() {
        // FEAT-13: 6-й ход — ровно лимит, удаление ещё не требуется (запасная фигура)
        val board = board9(
            10 to CellState.X, 11 to CellState.X, 12 to CellState.X, 20 to CellState.X, 21 to CellState.X,
            30 to CellState.O, 31 to CellState.O
        )

        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 49,
            levelType = LevelType.VANISHING_9X9,
            moveHistory = listOf(10, 11, 12, 20, 21)
        )

        assertNull(result?.removedFigureIndex, "На 6-м ходе (ровно лимит) ничего не удаляется")
        assertEquals(6, result?.board?.count { it == CellState.X })
    }

    @Test
    fun `AC-02 FIFO with empty history falls back to smallest index figure`() {
        val board = board9(
            10 to CellState.X, 11 to CellState.X, 12 to CellState.X, 20 to CellState.X, 21 to CellState.X,
            49 to CellState.X,
            30 to CellState.O, 31 to CellState.O
        )

        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 60,
            levelType = LevelType.VANISHING_9X9,
            moveHistory = emptyList()
        )

        assertNotNull(result)
        assertEquals(10, result!!.removedFigureIndex, "Fallback: удаляется фигура с наименьшим индексом (10)")
        assertEquals(6, result.board.count { it == CellState.X }, "После fallback лимит 6 соблюдён")
    }

    // ===== AC-04: скорость бота на 9×9 < 500 мс =====

    private fun filledCenterBoard9(): List<CellState> = board9(
        40 to CellState.X, 41 to CellState.X, 42 to CellState.X, 45 to CellState.X, 46 to CellState.X,
        38 to CellState.O, 39 to CellState.O, 43 to CellState.O, 44 to CellState.O, 48 to CellState.O
    )

    @Test
    fun `AC-04 bot move on partially filled 9x9 LARGE fits 500ms budget`() {
        val board = filledCenterBoard9()
        val xHistory = listOf(40, 41, 42, 45, 46)
        val oHistory = listOf(38, 39, 43, 44, 48)
        val bot = BotEngine(Random(0))

        // Двойной прогрев: кэш WinLines 9×9 + JIT-прогрев горячих путей
        repeat(2) { bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9, oHistory, xHistory) }
        // FEAT-15 Стабилизация (анти-флаяк CI): МЕДИАНА из 5 замеров вместо единичного —
        // единичный замер ловит пики CPU-конкуренции параллельных R8/lintVital (паттерн Feat13AiTest)
        val timings = measureBudgetMs(5) {
            val move = bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9, oHistory, xHistory)
            assertNotNull(move, "Бот обязан выбрать ход на заполненной части 9x9 (LARGE_9X9)")
            assertEquals(CellState.EMPTY, board[move!!], "Ход бота обязан попадать в свободную клетку")
        }
        assertMedianBudget(timings, 500, "AC-04: ход бота на 9x9 (LARGE_9X9)")
    }

    @Test
    fun `AC-04 bot move on partially filled 9x9 VANISHING fits 500ms budget`() {
        val board = filledCenterBoard9()
        val xHistory = listOf(40, 41, 42, 45, 46)
        val oHistory = listOf(38, 39, 43, 44, 48)
        val bot = BotEngine(Random(0))

        // Двойной прогрев кэша WinLines + JIT (анти-флаяк, как в Feat09/Feat10 budget-тестах)
        repeat(2) { bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_9X9, oHistory, xHistory) }
        val timings = measureBudgetMs(5) {
            val move = bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_9X9, oHistory, xHistory)
            assertNotNull(move, "Бот обязан выбрать ход на заполненной части 9x9 (VANISHING_9X9)")
            assertEquals(CellState.EMPTY, board[move!!], "Ход бота обязан попадать в свободную клетку")
        }
        assertMedianBudget(timings, 500, "AC-04: ход бота на 9x9 (VANISHING_9X9)")
    }

    // ===== FEAT-15: хелперы замера бюджета (прогрев + медиана) =====

    private fun measureBudgetMs(iterations: Int, block: () -> Unit): List<Long> =
        List(iterations) {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1_000_000
        }

    private fun assertMedianBudget(timings: List<Long>, budgetMs: Long, label: String) {
        val median = timings.sorted()[timings.size / 2]
        assertTrue(
            median < budgetMs,
            "$label: медиана ${median} мс (итерации: $timings) — бюджет < ${budgetMs} мс"
        )
    }
}
