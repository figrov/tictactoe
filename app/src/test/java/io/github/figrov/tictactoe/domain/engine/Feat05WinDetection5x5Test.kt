package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-05 — QA: победа «4 в ряд» на 5×5 (все направления),
 * VANISHING_5X5 (FIFO; FEAT-13 §3: winCondition = 4, maxFigures = 5 — «вилочный» баланс
 * с запасной фигурой), BotEngine на 25-клеточном поле и регрессия 3×3 (Уровни 1–2).
 */
class Feat05WinDetection5x5Test {

    // ===== Вспомогательные конструкторы =====

    private fun empty5x5(): List<CellState> = List(25) { CellState.EMPTY }

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board3(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(9) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun evaluate5x5(board: List<CellState>): GameStatus =
        GameRules.evaluate(board, winCondition = 4)

    // ===== AC-02: победа 4 в ряд на 5×5 — все направления, X и O =====

    @Test
    fun `X wins on 5x5 with horizontal 4-in-a-row`() {
        val board = board5(0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 1, 2, 3), status.winningLine)
    }

    @Test
    fun `O wins on 5x5 with horizontal 4-in-a-row at offset`() {
        // Ряд 1, колонки 1-4 — смещённое окно, не с края
        val board = board5(6 to CellState.O, 7 to CellState.O, 8 to CellState.O, 9 to CellState.O)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.O, (status as GameStatus.Win).winner)
        assertEquals(listOf(6, 7, 8, 9), status.winningLine)
    }

    @Test
    fun `X wins on 5x5 with vertical 4-in-a-row`() {
        // Колонка 0, ряды 0-3
        val board = board5(0 to CellState.X, 5 to CellState.X, 10 to CellState.X, 15 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 5, 10, 15), status.winningLine)
    }

    @Test
    fun `O wins on 5x5 with vertical 4-in-a-row at offset`() {
        // Колонка 2, ряды 1-4 — смещённое окно
        val board = board5(7 to CellState.O, 12 to CellState.O, 17 to CellState.O, 22 to CellState.O)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.O, (status as GameStatus.Win).winner)
        assertEquals(listOf(7, 12, 17, 22), status.winningLine)
    }

    @Test
    fun `X wins on 5x5 with main diagonal 4-in-a-row`() {
        val board = board5(0 to CellState.X, 6 to CellState.X, 12 to CellState.X, 18 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 6, 12, 18), status.winningLine)
    }

    @Test
    fun `X wins on 5x5 with anti-diagonal 4-in-a-row`() {
        // (0,3)-(3,0): 3, 7, 11, 15
        val board = board5(3 to CellState.X, 7 to CellState.X, 11 to CellState.X, 15 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(3, 7, 11, 15), status.winningLine)
    }

    @Test
    fun `O wins on 5x5 with anti-diagonal 4-in-a-row at offset`() {
        // (0,4)-(3,1): 4, 8, 12, 16
        val board = board5(4 to CellState.O, 8 to CellState.O, 12 to CellState.O, 16 to CellState.O)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Win, "Ожидали Win, получили $status")
        assertEquals(Player.O, (status as GameStatus.Win).winner)
        assertEquals(listOf(4, 8, 12, 16), status.winningLine)
    }

    @Test
    fun `3-in-a-row on 5x5 with winCondition 4 is NOT a win`() {
        val board = board5(0 to CellState.X, 1 to CellState.X, 2 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Playing, "3 в ряд при winCondition=4 не должно быть победой: $status")
        assertEquals(Player.O, (status as GameStatus.Playing).currentPlayer)
    }

    @Test
    fun `line interrupted by enemy figure is NOT a win`() {
        // X X X O X — обе горизонтальные окна из 4 прерваны фигурой O
        val board = board5(0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 3 to CellState.O, 4 to CellState.X)
        val status = evaluate5x5(board)
        assertTrue(status is GameStatus.Playing, "Прерванная линия не должна давать победу: $status")
    }

    @Test
    fun `full 5x5 board without 4-in-a-row is a draw`() {
        // Проверенная вручную доска: ни в одном из 28 окон (Г/В/Д) нет 4 одинаковых
        val row0 = listOf(CellState.X, CellState.O, CellState.X, CellState.O, CellState.X)
        val row1 = listOf(CellState.O, CellState.O, CellState.X, CellState.X, CellState.O)
        val row2 = listOf(CellState.X, CellState.X, CellState.O, CellState.O, CellState.X)
        val row3 = listOf(CellState.O, CellState.X, CellState.X, CellState.O, CellState.O)
        val row4 = listOf(CellState.X, CellState.X, CellState.X, CellState.O, CellState.X)
        val board = (row0 + row1 + row2 + row3 + row4).toList()
        val status = evaluate5x5(board)
        assertEquals(GameStatus.Draw, status)
    }

    // ===== Генератор линий: 5×5 (win=4) и регрессия 3×3 / 9×9 =====

    @Test
    fun `win lines for 5x5 win4 total 28 lines with 4 distinct cells`() {
        val lines = WinLines.generateWinLines(25, 4)
        // 10 горизонталей + 10 вертикалей + 4 диагонали + 4 антидиагонали
        assertEquals(28, lines.size)
        lines.forEach { line ->
            assertEquals(4, line.size)
            assertEquals(4, line.toSet().size, "Клетки в линии $line должны быть уникальны")
            line.forEach { assertTrue(it in 0 until 25, "Индекс $it вне доски 5x5") }
        }
        // Ключевые линии присутствуют
        assertTrue(listOf(0, 1, 2, 3) in lines)
        assertTrue(listOf(0, 5, 10, 15) in lines)
        assertTrue(listOf(0, 6, 12, 18) in lines)
        assertTrue(listOf(3, 7, 11, 15) in lines)
        assertTrue(listOf(20, 21, 22, 23) in lines)
        assertTrue(listOf(21, 22, 23, 24) in lines)
    }

    @Test
    fun `regression win lines for 3x3 win3 remain 8 lines`() {
        assertEquals(8, WinLines.generateWinLines(9, 3).size)
    }

    @Test
    fun `regression win lines for 9x9 win5 total 140 lines`() {
        // 45 + 45 + 25 + 25
        assertEquals(140, WinLines.generateWinLines(81, 5).size)
    }

    // ===== AC-03: VANISHING_5X5 — FIFO и лимит 5 (FEAT-13 §3: maxFigures = winCondition + 1) =====

    @Test
    fun `vanishing 5x5 moves 1-5 no removal and sixth move triggers FIFO`() {
        var board = empty5x5()
        val history = mutableListOf<Int>()
        // Ходы 1–5: удаление не требуется (лимит 5 не превышен — запасная фигура FEAT-13).
        // Клетки разбросаны — партия не выигрывает случайно по пути
        listOf(0, 2, 8, 14, 20).forEach { index ->
            val result = CampaignEngine.evaluateVanishingBoard(
                board, Player.X, index, LevelType.VANISHING_5X5, history
            )
            assertNotNull(result, "Ход $index должен быть принят")
            assertNull(result!!.removedFigureIndex, "До превышения лимита удаление не требуется")
            assertEquals(CellState.X, result.board[index])
            assertEquals(history.size + 1, result.board.count { it == CellState.X })
            board = result.board
            history.add(index)
        }
        assertEquals(5, board.count { it == CellState.X }, "После 5 ходов ровно 5 фигур (лимит)")

        // FEAT-13 AC-B2: 6-й ход → старейшая фигура (0) исчезает ПЕРЕД установкой новой
        val sixth = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 24, LevelType.VANISHING_5X5, history
        )
        assertNotNull(sixth)
        assertEquals(0, sixth!!.removedFigureIndex, "FIFO: старейшая фигура (0) исчезает на 6-м ходу")
        assertEquals(CellState.EMPTY, sixth.board[0])
        assertEquals(CellState.X, sixth.board[24])
        assertEquals(5, sixth.board.count { it == CellState.X }, "Лимит 5 фигур соблюдается (FEAT-13)")
    }

    @Test
    fun `vanishing 5x5 sixth move removes oldest figure via FIFO`() {
        val board = board5(0 to CellState.X, 2 to CellState.X, 8 to CellState.X,
            14 to CellState.X, 20 to CellState.X)
        val history = listOf(0, 2, 8, 14, 20)
        val result = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 24, LevelType.VANISHING_5X5, history
        )
        assertNotNull(result)
        assertEquals(0, result!!.removedFigureIndex, "FIFO: должна исчезнуть самая старая фигура (0)")
        assertEquals(CellState.EMPTY, result.board[0])
        assertEquals(CellState.X, result.board[24])
        assertEquals(5, result.board.count { it == CellState.X }, "Лимит 5 фигур (FEAT-13 §3) соблюдается")
    }

    @Test
    fun `vanishing 5x5 O removal is independent from X figures`() {
        val board = board5(
            2 to CellState.O, 4 to CellState.O, 12 to CellState.O,
            20 to CellState.O, 22 to CellState.O,
            16 to CellState.X, 17 to CellState.X
        )
        val history = listOf(2, 4, 12, 20, 22)
        val result = CampaignEngine.evaluateVanishingBoard(
            board, Player.O, 23, LevelType.VANISHING_5X5, history
        )
        assertNotNull(result)
        assertEquals(2, result!!.removedFigureIndex)
        assertEquals(CellState.EMPTY, result.board[2])
        assertEquals(CellState.O, result.board[23])
        assertEquals(5, result.board.count { it == CellState.O }, "Лимит 5 фигур для O (FEAT-13)")
        assertEquals(2, result.board.count { it == CellState.X }, "Фигуры X не должны трогаться")
    }

    @Test
    fun `vanishing 5x5 rejects out of bounds and occupied cells`() {
        val board = board5(0 to CellState.X)
        assertNull(
            CampaignEngine.evaluateVanishingBoard(board, Player.O, 25, LevelType.VANISHING_5X5, emptyList()),
            "Индекс 25 вне доски 5x5"
        )
        assertNull(
            CampaignEngine.evaluateVanishingBoard(board, Player.O, 0, LevelType.VANISHING_5X5, emptyList()),
            "Клетка 0 уже занята X"
        )
    }

    // ===== Регрессия: Уровни 1-2 (3×3) и VANISHING_3X3 (лимит 3) =====

    @Test
    fun `regression 3x3 three in a row still wins`() {
        val board = board3(0 to CellState.X, 1 to CellState.X, 2 to CellState.X)
        val status = GameRules.evaluate(board, winCondition = 3)
        assertTrue(status is GameStatus.Win)
        assertEquals(Player.X, (status as GameStatus.Win).winner)
        assertEquals(listOf(0, 1, 2), (status as GameStatus.Win).winningLine)
    }

    @Test
    fun `regression 3x3 full board without win is a draw`() {
        val board = board3(
            0 to CellState.X, 1 to CellState.O, 2 to CellState.X,
            3 to CellState.X, 4 to CellState.O, 5 to CellState.X,
            6 to CellState.O, 7 to CellState.X, 8 to CellState.O
        )
        assertEquals(GameStatus.Draw, GameRules.evaluate(board, winCondition = 3))
    }

    @Test
    fun `regression vanishing 3x3 fourth move removes oldest and keeps limit 3`() {
        val board = board3(0 to CellState.X, 1 to CellState.X, 3 to CellState.X)
        val result = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 2, LevelType.VANISHING_3X3, listOf(0, 1, 3)
        )
        assertNotNull(result)
        assertEquals(0, result!!.removedFigureIndex)
        assertEquals(CellState.EMPTY, result.board[0])
        assertEquals(CellState.X, result.board[2])
        assertEquals(3, result.board.count { it == CellState.X }, "Лимит <= 3 фигур на 3x3")
    }

    // ===== AC-05: бот на 5×5 — валидность, время, симуляция VANISHING =====

    @Test
    fun `bot medium on empty 5x5 returns center move fast and legal`() {
        val engine = BotEngine(Random(0))
        val start = System.nanoTime()
        val move = engine.chooseMove(empty5x5(), Difficulty.MEDIUM, Player.O, LevelType.MEDIUM_5X5, emptyList())
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move, "Бот должен вернуть ход на пустом поле 5x5")
        assertTrue(move!! in 0 until 25, "Ход $move вне доски")
        assertEquals(CellState.EMPTY, empty5x5()[move], "Бот не должен брать занятую клетку")
        assertEquals(12, move, "MEDIUM без угроз идёт в центр (12)")
        assertTrue(elapsedMs < 3000, "Ход занял ${elapsedMs}ms — больше бюджета 3000ms")
    }

    @Test
    fun `bot medium takes immediate win on 5x5`() {
        // O: 5,6,7 — окно [5,6,7,8]; X: 0,1,12 без угроз
        val board = board5(0 to CellState.X, 1 to CellState.X, 12 to CellState.X,
            5 to CellState.O, 6 to CellState.O, 7 to CellState.O)
        val move = BotEngine(Random(0))
            .chooseMove(board, Difficulty.MEDIUM, Player.O, LevelType.MEDIUM_5X5, listOf(5, 6, 7))
        assertEquals(8, move, "MEDIUM обязан завершить линию из 3")
    }

    @Test
    fun `bot medium blocks player 4 threat on 5x5`() {
        // X: 0,1,2 — угроза 3; O: 20 без угроз
        val board = board5(0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 20 to CellState.O)
        val move = BotEngine(Random(0))
            .chooseMove(board, Difficulty.MEDIUM, Player.O, LevelType.MEDIUM_5X5, listOf(20))
        assertEquals(3, move, "MEDIUM обязан закрыть угрозу игрока")
    }

    @Test
    fun `bot unbeatable on 5x5 midgame returns legal move under 3s`() {
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 12 to CellState.X,
            5 to CellState.O, 6 to CellState.O, 7 to CellState.O
        )
        val engine = BotEngine(Random(42))
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.MEDIUM_5X5, listOf(5, 6, 7))
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(move!! in 0 until 25)
        assertEquals(CellState.EMPTY, board[move], "Бот не должен выбирать занятую клетку")
        assertTrue(elapsedMs < 3000, "UNBEATABLE ход занял ${elapsedMs}ms — больше бюджета 3000ms")
    }

    @Test
    fun `bot medium on vanishing 5x5 takes win created after FIFO removal`() {
        // FEAT-13 §3: лимит 5, победа 4 в ряд. У O 5 фигур {0,12,13,14,20} (лимит набран).
        // Ход 15 (или 11): FIFO стирает старейшую (0) → новая фигура достраивает честную четвёрку
        // [12,13,14,15] / [11,12,13,14]. Семантика «сначала установка, потом FIFO, потом проверка
        // победы» делает эти ходы РЕАЛЬНОЙ победой (AC-B3: вилка с запасной фигурой выигрывает).
        val board = board5(
            0 to CellState.O, 12 to CellState.O, 13 to CellState.O, 14 to CellState.O,
            20 to CellState.O,
            17 to CellState.X, 21 to CellState.X, 24 to CellState.X
        )
        val move = BotEngine(Random(0))
            .chooseMove(board, Difficulty.MEDIUM, Player.O, LevelType.VANISHING_5X5,
                listOf(0, 12, 13, 14, 20))
        assertTrue(
            move!! in setOf(11, 15),
            "Победа [11..14]/[12..15] после FIFO-удаления — реальная, бот обязан её доиграть, получен $move"
        )
    }

    @Test
    fun `bot medium on vanishing 5x5 takes real win when limit not exceeded`() {
        // Контроль (FEAT-13, лимит 5): у O 3 фигуры (0,1,2) — ход 3 даёт четвёртую фигуру,
        // лимит не превышен, FIFO не срабатывает и линия [0,1,2,3] завершается честно
        val board = board5(
            0 to CellState.O, 1 to CellState.O, 2 to CellState.O,
            17 to CellState.X, 21 to CellState.X, 24 to CellState.X
        )
        val move = BotEngine(Random(0))
            .chooseMove(board, Difficulty.MEDIUM, Player.O, LevelType.VANISHING_5X5, listOf(0, 1, 2))
        assertEquals(3, move, "Реальная победа [0,1,2,3] (лимит 5 не превышен) должна быть найдена")
    }

    @Test
    fun `bot unbeatable on vanishing 5x5 with 4 opponent figures is legal and fast`() {
        // X имеет 4 фигуры (лимит 5) — ветка симуляции оппонента в minimax обязана применять FIFO
        val board = board5(
            0 to CellState.X, 1 to CellState.X, 2 to CellState.X, 10 to CellState.X,
            17 to CellState.O, 21 to CellState.O
        )
        val engine = BotEngine(Random(7))
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5, listOf(17, 21))
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(move!! in 0 until 25)
        assertEquals(CellState.EMPTY, board[move])
        assertTrue(elapsedMs < 3000, "UNBEATABLE (vanishing) занял ${elapsedMs}ms — больше 3000ms")
    }

    @Test
    fun `bot unbeatable on vanishing 5x5 with 4 own figures is legal and fast`() {
        // У самого бота O 4 фигуры (лимит 5) — его ветка sim в minimax должна применять FIFO
        val board = board5(
            0 to CellState.O, 1 to CellState.O, 2 to CellState.O, 10 to CellState.O,
            17 to CellState.X, 21 to CellState.X
        )
        val engine = BotEngine(Random(7))
        val start = System.nanoTime()
        val move = engine.chooseMove(board, Difficulty.UNBEATABLE, Player.O, LevelType.VANISHING_5X5, listOf(0, 1, 2, 10))
        val elapsedMs = (System.nanoTime() - start) / 1_000_000
        assertNotNull(move)
        assertTrue(move!! in 0 until 25)
        assertEquals(CellState.EMPTY, board[move])
        assertTrue(elapsedMs < 3000, "UNBEATABLE (vanishing, свои 4) занял ${elapsedMs}ms — больше 3000ms")
    }
}
