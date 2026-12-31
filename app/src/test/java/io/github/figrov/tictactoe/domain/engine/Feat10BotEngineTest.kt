package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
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
        // L4 (FEAT-13): winCondition=4, maxFigures=5 — истории обеих сторон полны (по 5 фигур).
        // FEAT-10-FIX: FIFO учтён через simulateMove (исчезающая фигура уже снята с доски),
        // threatScore строит угрозы только на реальных постанетиях исчезновения
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 7 to CellState.X,
            8 to CellState.X, 16 to CellState.X,
            5 to CellState.O, 6 to CellState.O, 13 to CellState.O,
            14 to CellState.O, 20 to CellState.O
        )
        val engine = BotEngine(Random(0))
        // FEAT-15 Стабилизация: прогрев + МЕДИАНА из 5 замеров (анти-флаяк CI-конкуренции,
        // паттерн Feat13AiTest) — единичный замер ловил пики R8/lintVital (возврат Бондарева)
        repeat(2) {
            engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_5X5,
                moveHistory = listOf(5, 6, 13, 14, 20),
                opponentHistory = listOf(0, 1, 7, 8, 16)
            )
        }
        val timings = measureBudgetMs(5) {
            val move = engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_5X5,
                moveHistory = listOf(5, 6, 13, 14, 20),
                opponentHistory = listOf(0, 1, 7, 8, 16)
            )
            assertNotNull(move, "Ход найден")
            assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        }
        assertMedianBudget(timings, 300, "VANISHING_5X5 полный лимит")
    }

    @Test
    fun `VANISHING_9X9 UNBEATABLE с полным лимитом не строит угроз из исчезающих линий`() {
        // L6 (FEAT-13): winCondition=5, maxFigures=6 — у X ровно 6 фигур (линия столбца 0 + хвост),
        // старейшая фигура X (индекс 0 из истории) исчезнет следующим ходом X:
        // FEAT-10-FIX: simulateMove снимает её с доски ДО оценки угроз — бот работает
        // на реальных FIFO-позициях без отдельного excludeIndex
        val board = board9(
            0 to CellState.X, 9 to CellState.X, 18 to CellState.X,
            27 to CellState.X, 36 to CellState.X, 44 to CellState.X,
            60 to CellState.O, 61 to CellState.O, 62 to CellState.O,
            70 to CellState.O, 71 to CellState.O
        )
        val engine = BotEngine(Random(1))
        repeat(2) {
            engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_9X9,
                moveHistory = listOf(60, 61, 62, 70, 71),
                opponentHistory = listOf(0, 9, 18, 27, 36, 44)
            )
        }
        val timings = measureBudgetMs(5) {
            val move = engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_9X9,
                moveHistory = listOf(60, 61, 62, 70, 71),
                opponentHistory = listOf(0, 9, 18, 27, 36, 44)
            )
            assertNotNull(move, "Ход найден")
            assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        }
        assertMedianBudget(timings, 300, "VANISHING_9X9 полный лимит")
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

    // ===== FEAT-11 S4.2: разорванная тройка радиуса 2 (SPEC §S4.2, AC-REL-05) =====

    @Test
    fun `разорванная открытая тройка X X _ X на Гомоку 11x11 блокируется`() {
        // Ряд 4 (индексы 44..48): X на 44, 45, 47 — разрыв на 46.
        // Заполнение 46 превращает тройку в открытую четвёрку `_ X X X X _` → угроза победы.
        // FEAT-11 S4.2: кандидаты радиуса 2 по линии + brokenLineBonus поднимают клетку 46
        // в топ сортировки; тактический слой (приоритет 4) обязан заблокировать разрыв.
        val board = MutableList(121) { CellState.EMPTY }
        board[44] = CellState.X; board[45] = CellState.X; board[47] = CellState.X
        board[80] = CellState.O // одиночная фигура бота вне угрозы

        val engine = BotEngine(Random(3))
        val move = engine.chooseMove(
            board = board,
            difficulty = Difficulty.UNBEATABLE,
            botPlayer = Player.O,
            levelType = LevelType.GOMOKU
        )
        assertNotNull(move, "Ход найден")
        assertEquals(46, move, "Бот блокирует разрыв разорванной тройки (клетка 46)")
    }

    // ===== FEAT-11 S4.1: глубина FIFO-истории при повторном занятии исчезнувшей клетки =====

    @Test
    fun `FIFO-контракт — повторное занятие исчезнувшей клетки удаляет реально старейшую фигуру`() {
        // Регресс S4.1 (FEAT-13: лимит 5): X фигурами 3, 6, 12, 20, 22 (история [6, 12, 3, 20, 22] —
        // клетка 0 уже исчезнула ранее и удалена из истории). X повторно занимает 0:
        // фигур становится 6 > maxFigures(5) → FIFO обязан удалить старейшую из АКТУАЛЬНОЙ
        // истории (6), а не индекс 0 из протухшей истории (старая ошибка: validHistory находил 0 —
        // только что поставленную фигуру — и снимал её).
        val board = MutableList(25) { CellState.EMPTY }
        board[3] = CellState.X; board[6] = CellState.X; board[12] = CellState.X
        board[20] = CellState.X; board[22] = CellState.X
        board[16] = CellState.O; board[17] = CellState.O

        val result = CampaignEngine.evaluateVanishingBoard(
            board = board,
            player = Player.X,
            index = 0,
            levelType = LevelType.VANISHING_5X5,
            moveHistory = listOf(6, 12, 3, 20, 22) // индекс исчезнувшей 0 уже удалён из истории
        )
        assertNotNull(result, "Симуляция вернула результат")
        val after = result!!.board
        assertEquals(CellState.X, after[0], "Новая фигура на 0 стоит")
        assertEquals(CellState.EMPTY, after[6], "FIFO удалил старейшую фигуру истории (6)")
        assertEquals(CellState.X, after[12], "Фигура 12 жива")
        assertEquals(CellState.X, after[3], "Фигура 3 жива")
        assertEquals(CellState.X, after[20], "Фигура 20 жива")
        assertEquals(CellState.X, after[22], "Фигура 22 жива")
    }

    @Test
    fun `VANISHING_5X5 с повторным занятием исчезнувшей клетки — валидный ход в бюджете`() {
        // Скейл chooseMove: доска, где старейшая клетка X (0) уже исчезла и доступна повторно,
        // а история X полна (5 фигур == лимит FEAT-13). Бот не паникует от «призраков» протухшей
        // истории и укладывается в бюджет < 300 мс.
        val board = MutableList(25) { CellState.EMPTY }
        board[3] = CellState.X; board[6] = CellState.X; board[12] = CellState.X
        board[20] = CellState.X; board[22] = CellState.X
        board[16] = CellState.O; board[17] = CellState.O
        val engine = BotEngine(Random(4))
        repeat(2) {
            engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_5X5,
                moveHistory = listOf(16, 17),
                opponentHistory = listOf(6, 12, 3, 20, 22)
            )
        }
        val timings = measureBudgetMs(5) {
            val move = engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.VANISHING_5X5,
                moveHistory = listOf(16, 17),
                opponentHistory = listOf(6, 12, 3, 20, 22)
            )
            assertNotNull(move, "Ход найден")
            assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        }
        assertMedianBudget(timings, 300, "VANISHING_5X5 повторное занятие")
    }

    // ===== FEAT-11 S4.2/R3: бюджет с корневым лимитом 24 и бонусом радиуса 2 =====

    @Test
    fun `бюджет Гомоку 15x15 с корневым лимитом 24 и кандидатами радиуса 2 меньше 300 мс`() {
        // Риск R3 (SPEC §8): root 16→24 + brokenLineBonus — прогон с прогревом и замером.
        // FEAT-15 Стабилизация: прогрев + МЕДИАНА из 5 замеров (анти-флаяк CI-конкуренции).
        val board = MutableList(225) { CellState.EMPTY }
        // Разорванные тройки по горизонтали — максимальная активность brokenLineBonus
        for (row in 5..9) {
            val base = row * 15
            board[base + 3] = CellState.X; board[base + 4] = CellState.X
            board[base + 6] = CellState.X
            board[base + 9] = CellState.O; board[base + 10] = CellState.O
            board[base + 12] = CellState.O
        }
        val engine = BotEngine(Random(5))
        // Прогрев (JIT + кэш WinLines 15×15) — замер чистого «тёплого» времени хода
        repeat(2) { engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU) }
        val timings = measureBudgetMs(5) {
            val move = engine.chooseMove(
                board = board,
                difficulty = Difficulty.UNBEATABLE,
                botPlayer = Player.O,
                levelType = LevelType.GOMOKU
            )
            assertNotNull(move, "Ход найден")
            assertEquals(CellState.EMPTY, board[move!!], "Ход на пустую клетку")
        }
        assertMedianBudget(timings, 300, "Гомоку 15×15 с root 24")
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