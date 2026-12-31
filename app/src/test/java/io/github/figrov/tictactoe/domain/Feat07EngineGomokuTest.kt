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
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import kotlin.random.Random

/**
 * FEAT-07 (Гомоку) — юнит-тесты чистого ядра:
 * линии победы 11×11/15×15 (win=5), GameRules.evaluate, расширение 11→15,
 * эвристика BotEngine (четвёрки/тройки) и бюджет < 300 мс (AC-G4),
 * прогрессия сложностей (AC-G5).
 */
class Feat07EngineGomokuTest {

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board15(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(225) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== AC-G1: линии победы и детект «5 в ряд» =====

    @Test
    fun `AC-G1 линии победы 11x11 win=5 — 252 и кэшируются`() {
        val lines = WinLines.cachedWinLines(121, 5)
        // горизонтали 11*7 + вертикали 11*7 + диагонали 7*7 + антидиагонали 7*7 = 252
        assertEquals(252, lines.size)
        assertTrue(lines.all { it.size == 5 })
        assertTrue("Кэш обязан возвращать тот же список", lines === WinLines.cachedWinLines(121, 5))
    }

    @Test
    fun `AC-G1 линии победы 15x15 win=5 — 572`() {
        val lines = WinLines.cachedWinLines(225, 5)
        // горизонтали 15*11 + вертикали 15*11 + диагонали 11*11 + антидиагонали 11*11 = 572
        assertEquals(572, lines.size)
        assertTrue(lines.all { it.size == 5 })
    }

    @Test
    fun `AC-G1 evaluate видит 5 в ряд по всем направлениям на 11x11`() {
        // Горизонталь (ряд 5, колонки 0..4)
        val horizontal = board11(55 to CellState.X, 56 to CellState.X, 57 to CellState.X, 58 to CellState.X, 59 to CellState.X)
        val hStatus = GameRules.evaluate(horizontal, 5)
        assertTrue("Горизонтальная пятёрка — победа: $hStatus", hStatus is GameStatus.Win)
        assertEquals(Player.X, (hStatus as GameStatus.Win).winner)
        assertEquals(listOf(55, 56, 57, 58, 59), hStatus.winningLine)

        // Вертикаль (колонка 3, ряды 0..4)
        val vertical = board11(3 to CellState.O, 14 to CellState.O, 25 to CellState.O, 36 to CellState.O, 47 to CellState.O)
        val vStatus = GameRules.evaluate(vertical, 5)
        assertTrue(GameRules.evaluate(vertical, 5) is GameStatus.Win)
        assertEquals(Player.O, (vStatus as GameStatus.Win).winner)

        // Главная диагональ (0, 12, 24, 36, 48)
        val diagonal = board11(0 to CellState.X, 12 to CellState.X, 24 to CellState.X, 36 to CellState.X, 48 to CellState.X)
        val dStatus = GameRules.evaluate(diagonal, 5)
        assertTrue(GameRules.evaluate(diagonal, 5) is GameStatus.Win)
        assertEquals(Player.X, (dStatus as GameStatus.Win).winner)

        // Антидиагональ (10, 20, 30, 40, 50)
        val anti = board11(10 to CellState.O, 20 to CellState.O, 30 to CellState.O, 40 to CellState.O, 50 to CellState.O)
        val aStatus = GameRules.evaluate(anti, 5)
        assertTrue(GameRules.evaluate(anti, 5) is GameStatus.Win)
        assertEquals(Player.O, (aStatus as GameStatus.Win).winner)
    }

    @Test
    fun `AC-G1 четвёрка на 11x11 ещё не победа`() {
        val four = board11(55 to CellState.X, 56 to CellState.X, 57 to CellState.X, 58 to CellState.X)
        val status = GameRules.evaluate(four, 5)
        assertTrue("Четыре в ряд — игра продолжается: $status", status is GameStatus.Playing)
    }

    @Test
    fun `AC-G1 evaluate на 15x15 с win=5`() {
        val board = board15(60 to CellState.X, 61 to CellState.X, 62 to CellState.X, 63 to CellState.X, 64 to CellState.X)
        val status = GameRules.evaluate(board, 5)
        assertTrue("Пятёрка на 15×15 — победа: $status", status is GameStatus.Win)
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(60, 61, 62, 63, 64), status.winningLine)
    }

    @Test
    fun `AC-G1 уровень 7 сконфигурирован как 11x11 win=5 UNBEATABLE`() {
        val level = LevelInfo.all().first { it.number == 7 }
        assertEquals(LevelType.GOMOKU, level.type)
        assertEquals(11, level.boardSize)
        assertEquals(5, level.winCondition)
        assertNull(level.maxFigures)
        assertEquals(Difficulty.UNBEATABLE, level.difficulty)
    }

    // ===== AC-G5: прогрессия сложности =====

    @Test
    fun `AC-G5 прогрессия сложности совпадает с таблицей SPEC`() {
        val levels = LevelInfo.all()
        assertEquals(7, levels.size)
        assertEquals(Difficulty.EASY, levels[0].difficulty)       // L1 Стартовый
        assertEquals(Difficulty.MEDIUM, levels[1].difficulty)     // L2 Уверенный
        assertEquals(Difficulty.UNBEATABLE, levels[2].difficulty) // L3 — FEAT-09 (SPEC §2.1)
        assertEquals(Difficulty.UNBEATABLE, levels[3].difficulty) // L4 — FEAT-09
        assertEquals(Difficulty.UNBEATABLE, levels[4].difficulty) // L5 — FEAT-09
        assertEquals(Difficulty.UNBEATABLE, levels[5].difficulty) // L6 Бессмертие
        assertEquals(Difficulty.UNBEATABLE, levels[6].difficulty) // L7 Гомоку
    }

    // ===== AC-G2: расширение 11×11 → 15×15 =====

    @Test
    fun `AC-G2 условие расширения — ход в 2 клетках от границы видимой области`() {
        assertTrue("Угол 0", CampaignEngine.needsBoardExpansion(0, 11))
        assertTrue("Ряд 2", CampaignEngine.needsBoardExpansion(2, 11))
        assertTrue("Ряд 2 колонка 0", CampaignEngine.needsBoardExpansion(22, 11))
        assertTrue("Ряд 8 = side−3", CampaignEngine.needsBoardExpansion(88, 11))
        assertTrue("Колонка 2 (индекс 13)", CampaignEngine.needsBoardExpansion(13, 11))
        assertTrue("Угол 120", CampaignEngine.needsBoardExpansion(120, 11))
        assertFalse("Центр (5,5)", CampaignEngine.needsBoardExpansion(60, 11))
        assertFalse("(3,3)", CampaignEngine.needsBoardExpansion(36, 11))
        assertFalse("Уже 15×15 — дальнейшего расширения нет", CampaignEngine.needsBoardExpansion(0, 15))
    }

    @Test
    fun `AC-G2 расширение центрирует фигуры и никогда не сжимается`() {
        val board = board11(60 to CellState.X) // центр 11×11 (5,5)
        val expanded = CampaignEngine.expandBoard(board, 15)
        assertNotNull(expanded)
        assertEquals(225, expanded!!.size)
        // offset = (15−11)/2 = 2 → (5+2, 5+2) = (7,7) → 7*15+7 = 112
        assertEquals(CellState.X, expanded[112])
        assertEquals(1, expanded.count { it == CellState.X })
        assertEquals(0, expanded.count { it == CellState.O })
        // Назад доска НЕ сжимается
        assertNull("15→11 запрещено", CampaignEngine.expandBoard(expanded, 11))
        assertNull("15→15 запрещено", CampaignEngine.expandBoard(expanded, 15))
    }

    @Test
    fun `AC-G2 угловая фигура после расширения попадает в 2-2`() {
        val board = board11(0 to CellState.O)
        val expanded = CampaignEngine.expandBoard(board, 15)!!
        assertEquals(CellState.O, expanded[32]) // 2*15+2
    }

    @Test
    fun `AC-G2 сдвиг истории ходов после центрирующего расширения — 32`() {
        assertEquals(32, CampaignEngine.expansionHistoryShift(11, 15))
    }

    // ===== AC-G4: BotEngine Гомоку =====

    @Test
    fun `AC-G4 бот блокирует открытую четвёрку противника`() {
        // O: 55,56,57,58 (четвёрка в ряду 5) — X обязан заблокировать клетку 59
        val board = board11(
            55 to CellState.O, 56 to CellState.O, 57 to CellState.O, 58 to CellState.O,
            0 to CellState.X, 12 to CellState.X, 24 to CellState.X
        )
        val move = BotEngine(Random(0)).chooseMove(
            board, Difficulty.UNBEATABLE, Player.X, LevelType.GOMOKU,
            moveHistory = listOf(0, 12, 24),
            opponentHistory = listOf(55, 56, 57, 58)
        )
        assertNotNull(move)
        assertTrue("Бот обязан заблокировать четвёрку O (клетка 59), получен: $move", move == 59)
    }

    @Test
    fun `AC-G4 бот выигрывает своей четвёркой немедленно`() {
        // X: 55,56,57,58 — победный ход 59
        val board = board11(
            55 to CellState.X, 56 to CellState.X, 57 to CellState.X, 58 to CellState.X,
            0 to CellState.O, 1 to CellState.O
        )
        val move = BotEngine(Random(0)).chooseMove(
            board, Difficulty.UNBEATABLE, Player.X, LevelType.GOMOKU,
            moveHistory = listOf(55, 56, 57, 58),
            opponentHistory = listOf(0, 1)
        )
        assertTrue("Бот обязан выиграть немедленно (клетка 59), получен: $move", move == 59)
    }

    @Test
    fun `AC-G4 кандидаты бота на 11x11 — только свободные клетки поля`() {
        val board = midGameBoard11()
        val move = BotEngine(Random(7)).chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        assertNotNull(move)
        assertTrue("Ход обязан быть в пределах 11×11", move!! in 0..120)
        assertEquals(CellState.EMPTY, board[move])
    }

    @Test
    fun `AC-G4 ход бота на заполненной 11x11 укладывается в бюджет 300 мс`() {
        val board = midGameBoard11()
        val bot = BotEngine(Random(0))
        // Прогрев кэша WinLines + JIT (2 хода)
        repeat(2) { bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU) }
        // FEAT-15 Стабилизация (возврат Бондарева): ЕДИНИЧНЫЙ замер ловил пики CPU-конкуренции
        // параллельных R8/lintVital в CI (ложный фейл бюджета) — МЕДИАНА из 5 замеров,
        // паттерн Feat13AiTest (AC-AI4). Логика BotEngine не менялась.
        val timings = measureBudgetMs(5) {
            val move = bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
            assertNotNull(move)
            assertEquals(CellState.EMPTY, board[move!!])
        }
        assertMedianBudget(timings, 300, "AC-G4: бюджет на 11×11")
    }

    @Test
    fun `AC-G4 ход бота на заполненной 15x15 укладывается в бюджет 300 мс`() {
        val board = midGameBoard15()
        val bot = BotEngine(Random(0))
        // Двойной разогрев: кэш WinLines 15×15 (572 линий) + JIT-прогрев горячих путей
        repeat(2) { bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU) }
        val timings = measureBudgetMs(5) {
            val move = bot.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
            assertNotNull(move)
            assertEquals(CellState.EMPTY, board[move!!])
        }
        assertMedianBudget(timings, 300, "AC-G4: бюджет на 15×15")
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
            "$label: медиана ${median} мс (итерации: $timings) — бюджет < ${budgetMs} мс",
            median < budgetMs
        )
    }

    // ===== Вспомогательные позиции =====

    private fun midGameBoard11(): List<CellState> = board11(
        55 to CellState.X, 56 to CellState.X, 66 to CellState.X, 67 to CellState.X, 45 to CellState.X, 33 to CellState.X,
        54 to CellState.O, 65 to CellState.O, 68 to CellState.O, 44 to CellState.O, 77 to CellState.O, 88 to CellState.O
    )

    private fun midGameBoard15(): List<CellState> = board15(
        112 to CellState.X, 113 to CellState.X, 127 to CellState.X, 128 to CellState.X, 97 to CellState.X,
        111 to CellState.O, 126 to CellState.O, 129 to CellState.O, 96 to CellState.O, 142 to CellState.O
    )
}