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
 * FEAT-13 (SPEC §4, AC-AI1..AI4) — гроссмейстерский BotEngine:
 * константы глубины/beam, FIFO-штраф «обречённых» линий ×0.25, детектор вилок +85/−110,
 * позиционный центр и бюджет хода < 300 мс (прогрев + медиана 10 итераций).
 */
class Feat13AiTest {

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

    private fun board15(): MutableList<CellState> = MutableList(225) { CellState.EMPTY }

    // ===== AC-AI1: константы читаются из companion object =====

    @Test
    fun `AC-AI1 глубина 4-3 и beam 10-8 экспонированы в companion object`() {
        assertEquals(4, BotEngine.MINIMAX_MAX_DEPTH, "FEAT-13: глубина 5×5 поднята 3 → 4")
        assertEquals(3, BotEngine.MINIMAX_MAX_DEPTH_LARGE, "FEAT-13: глубина 9×9+ поднята 2 → 3")
        assertEquals(10, BotEngine.BEAM_WIDTH_SMALL, "Top-10 кандидатов на узел 5×5")
        assertEquals(8, BotEngine.BEAM_WIDTH_LARGE, "Top-8 кандидатов на узел 9×9+")
        assertEquals(85, BotEngine.FORK_BONUS_SELF)
        assertEquals(110, BotEngine.FORK_BONUS_ENEMY)
        assertEquals(0.25, BotEngine.DOOMED_LINE_FACTOR)
        assertEquals(3, BotEngine.CENTER_BONUS)
        assertEquals(1, BotEngine.CENTER_ZONE_BONUS)
    }

    // ===== AC-AI2: FIFO-штраф «обречённых» линий ×0.25 =====

    @Test
    fun `AC-AI2 линия через обречённую клетку теряет 75 процентов веса`() {
        // O: {0,1,2,20,21} — 5 фигур (лимит), сильная линия [0,1,2,3] (3 своих + пустой конец).
        // Вариант A: история [0,1,2,20,21] → обречённая 0 ВХОДИТ в сильную линию → ×0.25.
        // Вариант B: история [20,21,0,1,2] → обречённая 20 вне сильной линии → полный вес.
        val board = board5(
            0 to CellState.O, 1 to CellState.O, 2 to CellState.O,
            20 to CellState.O, 21 to CellState.O
        )
        val evalDoomed = BotEngine().evaluatePosition(
            board = board,
            player = Player.O,
            winCondition = 4,
            levelType = LevelType.VANISHING_5X5,
            botHistory = listOf(0, 1, 2, 20, 21),
            oppHistory = emptyList(),
            maxFigures = 5
        )
        val evalAlive = BotEngine().evaluatePosition(
            board = board,
            player = Player.O,
            winCondition = 4,
            levelType = LevelType.VANISHING_5X5,
            botHistory = listOf(20, 21, 0, 1, 2),
            oppHistory = emptyList(),
            maxFigures = 5
        )
        assertTrue(
            evalDoomed < evalAlive,
            "Обречённая линия ($evalDoomed) должна весить меньше живой ($evalAlive) — FIFO-штраф ×0.25"
        )
        // Контраст весов: сильная линия 10×3=30 → 7 при штрафе; разница ровно 23
        assertEquals(23, evalAlive - evalDoomed, "Контраст весов позиции: 30 − 7.5→7 = 23")
    }

    @Test
    fun `AC-AI2 вражеская линия через обречённую клетку тоже штрафется`() {
        // X: {0,1,2,20,21} на лимите — обречённая 0. Для игрока O оценка вражеской
        // угрозы [0,1,2,3] (−15×3=−45) смягчается до −11 при обречённой клетке в линии.
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X,
            20 to CellState.X, 21 to CellState.X
        )
        val penalized = BotEngine().evaluatePosition(
            board = board,
            player = Player.O,
            winCondition = 4,
            levelType = LevelType.VANISHING_5X5,
            botHistory = emptyList(),
            oppHistory = listOf(0, 1, 2, 20, 21),
            maxFigures = 5
        )
        val full = BotEngine().evaluatePosition(
            board = board,
            player = Player.O,
            winCondition = 4,
            levelType = LevelType.VANISHING_5X5,
            botHistory = emptyList(),
            oppHistory = listOf(0, 1, 2, 20), // 4 < 5 — обречённых нет, штраф не применяется
            maxFigures = 5
        )
        assertTrue(
            penalized > full,
            "Штраф обречённой вражеской линии смягчает пессимизм: $penalized > $full"
        )
    }

    // ===== AC-AI3: детектор вилок +85 / −110 =====

    @Test
    fun `AC-AI3 вилка бота весит больше простого хода — клетка 12 приоритетна`() {
        // O: {7,11,13,17} — пустая клетка 12 входит в ТРИ открытые линии с 2 своими
        // ([11,12,13,14], [2,7,12,17], [7,12,17,22]) → вилка +85.
        // Контроль без фигуры 17: у клетки 12 один голос — вилок нет.
        val withFork = board5(
            7 to CellState.O, 11 to CellState.O, 13 to CellState.O, 17 to CellState.O,
            0 to CellState.X, 24 to CellState.X
        )
        val withoutFork = board5(
            7 to CellState.O, 11 to CellState.O, 13 to CellState.O,
            0 to CellState.X, 24 to CellState.X
        )
        val evalWith = BotEngine().evaluatePosition(withFork, Player.O, 4)
        val evalWithout = BotEngine().evaluatePosition(withoutFork, Player.O, 4)
        assertTrue(
            evalWith > evalWithout,
            "Позиция с вилкой ($evalWith) должна весить больше простой ($evalWithout)"
        )
    }

    @Test
    fun `AC-AI3 вилка игрока штрафуется сильнее — бот блокирует клетку вилок`() {
        // Зерно: вилка противника (X {7,11,13,17}, клетка 12) даёт −110 — оценка
        // позиции для бота O ниже, чем та же доска без четвёртой фигуры X.
        val oppFork = board5(
            7 to CellState.X, 11 to CellState.X, 13 to CellState.X, 17 to CellState.X,
            0 to CellState.O, 24 to CellState.O
        )
        val noFork = board5(
            7 to CellState.X, 11 to CellState.X, 13 to CellState.X,
            0 to CellState.O, 24 to CellState.O
        )
        val evalOppFork = BotEngine().evaluatePosition(oppFork, Player.O, 4)
        val evalNoFork = BotEngine().evaluatePosition(noFork, Player.O, 4)
        assertTrue(
            evalOppFork < evalNoFork,
            "Вилка игрока ($evalOppFork) пессимистичнее простой позиции ($evalNoFork)"
        )

        // Поведение: бот (O) берёт клетку вилки ВМЕСТО простого хода —
        // тактический слой находит тройку победных клеток после хода в 12
        val botBoard = board5(
            7 to CellState.O, 11 to CellState.O, 13 to CellState.O, 17 to CellState.O,
            0 to CellState.X, 24 to CellState.X
        )
        val move = BotEngine(Random(0)).chooseMove(
            botBoard, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5,
            moveHistory = listOf(7, 11, 13, 17),
            opponentHistory = listOf(0, 24)
        )
        assertEquals(12, move, "Бот строит вилку в 12 (двойная-тройная угроза), получен $move")

        // Поведение: вилка ИГРОКА блокируется — X {7,11,13,17} угрожает троякой победных клеток;
        // minimax глубины 4 видит форсированный выигрыш X и обязан занять клетку 12
        val blockBoard = board5(
            7 to CellState.X, 11 to CellState.X, 13 to CellState.X, 17 to CellState.X,
            0 to CellState.O, 24 to CellState.O
        )
        val blockMove = BotEngine(Random(0)).chooseMove(
            blockBoard, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5,
            moveHistory = listOf(0, 24),
            opponentHistory = listOf(7, 11, 13, 17)
        )
        assertEquals(12, blockMove, "Бот блокирует вилку игрока в 12, получен $blockMove")
    }

    // ===== AC-AI4: бюджет хода < 300 мс (прогрев + медиана 10 итераций) =====

    @Test
    fun `AC-AI4 бюджет 5x5 VANISHING глубина 4 beam 10 меньше 300 мс`() {
        val board = board5(
            0 to CellState.X, 2 to CellState.X, 8 to CellState.X, 14 to CellState.X,
            5 to CellState.O, 6 to CellState.O, 13 to CellState.O, 19 to CellState.O
        )
        val engine = BotEngine(Random(0))
        // Прогрев (JIT + кэш WinLines)
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5,
            listOf(5, 6, 13, 19), listOf(0, 2, 8, 14))
        val timings = measureTimings(10) {
            engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5,
                listOf(5, 6, 13, 19), listOf(0, 2, 8, 14))
        }
        assertMedianUnderBudget(timings, "5×5 VANISHING (глубина 4, beam 10)")
    }

    @Test
    fun `AC-AI4 бюджет 9x9 VANISHING глубина 3 beam 8 меньше 300 мс`() {
        val board = board9(
            10 to CellState.X, 11 to CellState.X, 12 to CellState.X, 20 to CellState.X,
            21 to CellState.X, 49 to CellState.X,
            30 to CellState.O, 31 to CellState.O, 40 to CellState.O, 43 to CellState.O,
            55 to CellState.O
        )
        val engine = BotEngine(Random(1))
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_9X9,
            listOf(30, 31, 40, 43, 55), listOf(10, 11, 12, 20, 21, 49))
        val timings = measureTimings(10) {
            engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_9X9,
                listOf(30, 31, 40, 43, 55), listOf(10, 11, 12, 20, 21, 49))
        }
        assertMedianUnderBudget(timings, "9×9 VANISHING (глубина 3, beam 8)")
    }

    @Test
    fun `AC-AI4 бюджет 15x15 Гомоку глубина 3 beam 8 меньше 300 мс`() {
        val board = board15()
        // Плотно заполненное расширенное поле — максимальная активность кандидатов
        for (row in 5..9) {
            val base = row * 15
            board[base + 3] = CellState.X; board[base + 4] = CellState.X
            board[base + 6] = CellState.X
            board[base + 9] = CellState.O; board[base + 10] = CellState.O
            board[base + 12] = CellState.O
        }
        val engine = BotEngine(Random(5))
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        val timings = measureTimings(10) {
            val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
            assertNotNull(move, "Ход найден")
        }
        assertMedianUnderBudget(timings, "15×15 Гомоку (глубина 3, beam 8)")
    }

    private fun measureTimings(iterations: Int, block: () -> Unit): List<Long> =
        List(iterations) {
            val start = System.nanoTime()
            block()
            (System.nanoTime() - start) / 1_000_000
        }

    private fun assertMedianUnderBudget(timings: List<Long>, label: String) {
        val sorted = timings.sorted()
        val median = sorted[sorted.size / 2]
        assertTrue(
            median < 300,
            "AC-AI4: медиана хода $label = $median мс (iterации: $timings) — бюджет < 300 мс"
        )
    }
}