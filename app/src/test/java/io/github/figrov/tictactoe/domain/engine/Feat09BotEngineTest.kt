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
 * FEAT-09 (SPEC §2.1/§2.2): юнит-тесты тактического движка Threat Search (UNBEATABLE)
 * и бюджета хода < 300 мс на больших полях (5×5, 9×9, Гомоку 11×11, 15×15).
 */
class Feat09BotEngineTest {

    private val engine = BotEngine(Random(0))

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

    // ===== Приоритет 1: немедленный победный ход =====

    @Test
    fun `UNBEATABLE немедленно выигрывает открытую четвёрку на 5x5`() {
        // O имеет [10,11,12] (winCondition 4) — победные клетки 9 и 13
        val board = board5(
            10 to CellState.O, 11 to CellState.O, 12 to CellState.O,
            0 to CellState.X, 4 to CellState.X, 20 to CellState.X
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.MEDIUM_5X5)
        assertNotNull(move)
        assertTrue(move in setOf(9, 13), "Победный ход обязателен, получен $move")
    }

    @Test
    fun `UNBEATABLE немедленно выигрывает на Гомоку 11x11`() {
        val board = board11(
            59 to CellState.O, 60 to CellState.O, 61 to CellState.O, 62 to CellState.O,
            37 to CellState.X, 49 to CellState.X, 81 to CellState.X
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        assertNotNull(move)
        assertTrue(move in setOf(58, 63), "Победный ход на Гомоку, получен $move")
    }

    // ===== Приоритет 2: немедленная блокировка победного хода игрока =====

    @Test
    fun `UNBEATABLE блокирует открытую четвёрку игрока на 9x9`() {
        // X имеет [40,41,42,43] (winCondition 5) — победные клетки 39 и 44
        val board = board9(
            40 to CellState.X, 41 to CellState.X, 42 to CellState.X, 43 to CellState.X,
            0 to CellState.O, 8 to CellState.O, 80 to CellState.O
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9)
        assertNotNull(move)
        assertTrue(move in setOf(39, 44), "Блокировка открытой четвёрки, получен $move")
    }

    @Test
    fun `UNBEATABLE блокирует открытую четвёрку игрока на Гомоку 11x11`() {
        // X имеет [59,60,61,62] из 5 — победные клетки 58 и 63
        val board = board11(
            59 to CellState.X, 60 to CellState.X, 61 to CellState.X, 62 to CellState.X,
            0 to CellState.O, 10 to CellState.O, 120 to CellState.O
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        assertNotNull(move)
        assertTrue(move in setOf(58, 63), "Блокировка открытой четвёрки на Гомоку, получен $move")
    }

    // ===== Приоритет 4: блокировка открытой пред-победной линии / вилки =====

    @Test
    fun `UNBEATABLE блокирует открытую тройку на 5x5`() {
        // X имеет [10,11] (winCondition 4 → winCondition−1=3): раскрытие на 9 или 12
        // создаёт у X два победных хода (вилка) — бот обязан закрыть конец линии.
        val board = board5(
            10 to CellState.X, 11 to CellState.X,
            0 to CellState.O, 4 to CellState.O, 20 to CellState.O, 24 to CellState.O
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.MEDIUM_5X5)
        assertNotNull(move)
        assertTrue(move in setOf(9, 12), "Блокировка открытой тройки, получен $move")
    }

    @Test
    fun `UNBEATABLE блокирует открытую тройку на 9x9`() {
        // X имеет [40,41,42] (winCondition 5): раскрытие на 39 или 43 даёт вилку
        val board = board9(
            40 to CellState.X, 41 to CellState.X, 42 to CellState.X,
            0 to CellState.O, 8 to CellState.O, 80 to CellState.O
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9)
        assertNotNull(move)
        assertTrue(move in setOf(39, 43), "Блокировка открытой тройки 9×9, получен $move")
    }

    @Test
    fun `UNBEATABLE блокирует открытую тройку на Гомоку 11x11`() {
        // X имеет [59,60,61]: раскрытие на 58 или 62 создаёт четвёрку (победная угроза)
        val board = board11(
            59 to CellState.X, 60 to CellState.X, 61 to CellState.X,
            0 to CellState.O, 10 to CellState.O, 120 to CellState.O
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        assertNotNull(move)
        assertTrue(move in setOf(58, 62), "Блокировка открытой тройки Гомоку, получен $move")
    }

    // ===== Приоритет 3: создание вилки (двойная угроза) =====

    @Test
    fun `UNBEATABLE строит вилку на Гомоку вместо пассивного хода`() {
        // O имеет [59,60,62] — ход в 61 достраивает [59..62] с ПУСТЫМ 58 И 63 (две угрозы четверки).
        // X разбросан и своей угрозы не имеет — бот обязан строить вилку, а не ходить в угол.
        val board = board11(
            59 to CellState.O, 60 to CellState.O, 62 to CellState.O,
            0 to CellState.X, 10 to CellState.X, 120 to CellState.X
        )
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        assertNotNull(move)
        assertEquals(61, move, "Вилка [59,60,61,62] с двумя победными концами")
    }

    // ===== VANISHING: корректная FIFO-симуляция в ветках =====

    @Test
    fun `VANISHING 5x5 — бот блокирует победу и корректно симулирует FIFO`() {
        // FEAT-13 §3: winCondition = 4, maxFigures = 5. O на лимите (5 фигур, история [0,2,7,9,11],
        // без своих тридцаток — приоритет немедленной победы не смущает блокер);
        // X угрожает победой [15,16,17] → победные клетки 14 и 18.
        val board = board5(
            0 to CellState.O, 2 to CellState.O, 7 to CellState.O, 9 to CellState.O, 11 to CellState.O,
            15 to CellState.X, 16 to CellState.X, 17 to CellState.X
        )
        val move = engine.chooseMove(
            board,
            Difficulty.UNBEATABLE,
            Player.O,
            LevelType.VANISHING_5X5,
            moveHistory = listOf(0, 2, 7, 9, 11),
            opponentHistory = listOf(15, 16, 17)
        )
        assertNotNull(move)
        val mv = requireNotNull(move)
        assertTrue(mv in setOf(14, 18), "FIFO-блокировка победы X [15,16,17], получен $mv")
        // Клетка «вот-вот исчезнет» (старейшая фигура 0) занята — placing на неё невозможен
        assertTrue(board[mv] == CellState.EMPTY, "Ход только на пустую клетку")

        // FIFO-симуляция: ход бота снимает старейшую фигуру (индекс 0), счётчик O остаётся 5
        val result = CampaignEngine.evaluateVanishingBoard(
            board, Player.O, mv, LevelType.VANISHING_5X5, listOf(0, 2, 7, 9, 11)
        )
        assertNotNull(result, "FIFO-ход валиден")
        val res = requireNotNull(result)
        assertEquals(0, res.removedFigureIndex, "Старейшая фигура (клетка 0) исчезла")
        assertEquals(5, res.board.count { it == CellState.O }, "Лимит 5 фигур соблюдён (FEAT-13)")
        assertTrue(res.board[0] == CellState.EMPTY || mv == 0, "Клетка 0 освобождена")
    }

    // ===== Приоритет 5 + бюджет < 300 мс (SPEC §2.2) =====

    @Test
    fun `бюджет UNBEATABLE на 11x11 Гомоку меньше 300 мс`() {
        val board = board11(
            59 to CellState.X, 60 to CellState.X, 61 to CellState.X,
            37 to CellState.O, 49 to CellState.O, 81 to CellState.O,
            25 to CellState.X, 26 to CellState.O, 93 to CellState.X
        )
        // Прогрев: первый вызов включает загрузку кэша WinLines и JIT — меряем «тёплый» ход,
        // как в проде (Dispatchers.Default, движок уже работал)
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(elapsedMs < 300, "Бюджет < 300 мс на 11×11, фактически ${elapsedMs} мс")
    }

    @Test
    fun `бюджет UNBEATABLE на 15x15 Гомоку меньше 300 мс`() {
        // Плотно заполненное расширенное поле 15×15 (после AC-G2 расширения)
        val board = board15(
            112 to CellState.X, 113 to CellState.X, 114 to CellState.X, 115 to CellState.X,
            96 to CellState.O, 111 to CellState.O, 127 to CellState.O,
            113 to CellState.X, 143 to CellState.O, 128 to CellState.X,
            67 to CellState.X, 68 to CellState.O, 82 to CellState.X, 83 to CellState.O
        )
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU) // прогрев
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.GOMOKU)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(elapsedMs < 300, "Бюджет < 300 мс на 15×15, фактически ${elapsedMs} мс")
    }

    @Test
    fun `бюджет UNBEATABLE на 9x9 меньше 300 мс`() {
        val board = board9(
            40 to CellState.X, 41 to CellState.X,
            36 to CellState.O, 45 to CellState.O,
            22 to CellState.X, 58 to CellState.O
        )
        engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9) // прогрев
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.LARGE_9X9)
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(elapsedMs < 300, "Бюджет < 300 мс на 9×9, фактически ${elapsedMs} мс")
    }
}