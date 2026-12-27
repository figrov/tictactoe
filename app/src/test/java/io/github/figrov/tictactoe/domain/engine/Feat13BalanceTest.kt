package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.GameScreen
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.math.abs
import kotlin.random.Random

/**
 * FEAT-13 (SPEC §3, AC-B1..B6) — математический баланс Vanishing и достижимость победы Гомоку:
 * конфиг L2/L4/L6/L7, FIFO с запасной фигурой (maxFigures = winCondition + 1), вилка с запасом,
 * регрессия «вечной ничьей» на 1000 seeded-партиях L4 и открытая тройка Гомоку.
 */
class Feat13BalanceTest {

    private fun level(type: LevelType): LevelInfo = LevelInfo.all().first { it.type == type }

    private fun board5(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(25) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    private fun board11(vararg figures: Pair<Int, CellState>): List<CellState> {
        val board = MutableList(121) { CellState.EMPTY }
        figures.forEach { (index, state) -> board[index] = state }
        return board
    }

    // ===== AC-B1: конфиг уровней =====

    @Test
    fun `AC-B1 L4 4-5, L6 5-6, L2 3-3, L7 без лимита`() {
        val l4 = level(LevelType.VANISHING_5X5)
        assertEquals(4, l4.winCondition, "AC-B1: победа L4 — 4 в ряд")
        assertEquals(5, l4.maxFigures, "AC-B1: лимит L4 — 5 (winCondition + 1)")
        assertEquals(5, l4.boardSize)

        val l6 = level(LevelType.VANISHING_9X9)
        assertEquals(5, l6.winCondition)
        assertEquals(6, l6.maxFigures, "AC-B1: лимит L6 — 6 (winCondition + 1)")

        val l2 = level(LevelType.VANISHING_3X3)
        assertEquals(3, l2.winCondition, "AC-B1: эталон FEAT-05 не тронут")
        assertEquals(3, l2.maxFigures)

        val l7 = level(LevelType.GOMOKU)
        assertEquals(11, l7.boardSize)
        assertEquals(5, l7.winCondition)
        assertNull(l7.maxFigures, "Гомоку — свободное поле без лимита")

        // Инвариант FEAT-13: maxFigures = winCondition + 1 для обоих Vanishing средних полей
        assertEquals(l4.winCondition + 1, l4.maxFigures)
        assertEquals(l6.winCondition + 1, l6.maxFigures)
    }

    // ===== AC-B2: 5 фигур X + 6-й ход → стирается старейшая, счётчик HUD актуален =====

    @Test
    fun `AC-B2 шестая фигура стирает старейшую и HUD-счётчик 5-5 актуален`() {
        val board = board5(
            0 to CellState.X, 2 to CellState.X, 8 to CellState.X,
            14 to CellState.X, 20 to CellState.X,
            5 to CellState.O, 6 to CellState.O
        )
        val history = listOf(0, 2, 8, 14, 20)
        val result = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 24, LevelType.VANISHING_5X5, history
        )
        assertNotNull(result)
        assertEquals(0, result!!.removedFigureIndex, "Старейшая фигура X (0) стирается на 6-м ходе")
        assertEquals(CellState.X, result.board[24])
        assertEquals(5, result.board.count { it == CellState.X }, "На поле максимум 5 своих фигур")

        // HUD-счётчик «Фигур на поле: X / 5» — актуален на VANISHING_5X5
        val state = CampaignUiState(
            currentScreen = GameScreen.GameBoard,
            board = board,
            status = GameStatus.Playing(Player.X),
            playerSide = Player.X,
            selectedLevel = level(LevelType.VANISHING_5X5),
            gameMode = GameMode.PVE
        )
        assertEquals(5, state.figuresLimit)
        assertEquals(5, state.playerFiguresOnBoard)
        assertTrue(state.showFiguresCounter)
        assertTrue(state.showVanishingWarning, "Лимит достигнут и ход игрока — предупреждение")
    }

    // ===== AC-B3: вилка из двух открытых четвёрок с запасной фигурой → победа X =====

    @Test
    fun `AC-B3 вилка с запасной фигурой даёт победу линии из 4`() {
        // X: {0, 11,12,13, 20} — 5 фигур (лимит), история полна. Обречённая — 0 (history.first).
        // Двойная угроза: тройка [11,12,13] даёт ДВА победных конца — 10 ([10,11,12,13])
        // и 14 ([11,12,13,14]). FIFO стирает 0 (не в линиях победы) → победа фиксируется.
        val board = board5(
            0 to CellState.X, 11 to CellState.X, 12 to CellState.X, 13 to CellState.X,
            20 to CellState.X,
            5 to CellState.O, 6 to CellState.O
        )
        val history = listOf(0, 11, 12, 13, 20)

        val viaFourteen = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 14, LevelType.VANISHING_5X5, history
        )
        assertNotNull(viaFourteen)
        assertEquals(0, viaFourteen!!.removedFigureIndex, "FIFO стёр обречённую 0")
        val status14 = GameRules.evaluate(viaFourteen.board, 4, Player.X)
        assertTrue(status14 is GameStatus.Win, "Победа [11,12,13,14] фиксируется: $status14")
        assertEquals(Player.X, (status14 as GameStatus.Win).winner)
        assertEquals(listOf(11, 12, 13, 14), status14.winningLine)

        val viaTen = CampaignEngine.evaluateVanishingBoard(
            board, Player.X, 10, LevelType.VANISHING_5X5, history
        )
        assertNotNull(viaTen)
        assertEquals(0, viaTen!!.removedFigureIndex)
        val status10 = GameRules.evaluate(viaTen.board, 4, Player.X)
        assertTrue(status10 is GameStatus.Win, "Вторая ветка вилки [10,11,12,13]: $status10")
        assertEquals(listOf(10, 11, 12, 13), (status10 as GameStatus.Win).winningLine)
    }

    // ===== AC-B4: регрессия «вечной ничьей» — 1000 seeded-партий L4 =====

    @Test
    fun `AC-B4 1000 партий L4 — ничьи меньше 30 процентов и побед X больше чем O`() {
        val games = 1000
        var xWins = 0
        var oWins = 0
        var draws = 0
        val maxMoves = 300

        for (gameSeed in 0 until games) {
            val random = Random(gameSeed)
            var board = GameRules.emptyBoard(25)
            val xHistory = mutableListOf<Int>()
            val oHistory = mutableListOf<Int>()
            var status: GameStatus = GameStatus.Playing(Player.X)
            var moves = 0

            while (moves < maxMoves && status is GameStatus.Playing) {
                val player = (status as GameStatus.Playing).currentPlayer
                val isX = player == Player.X
                val history = if (isX) xHistory else oHistory
                // Эвристика обеих сторон (SPEC §3, AC-B4): победа → блокировка →
                // кластеризация своих фигур в линиях − расстояние до центра + seeded-джиттер.
                // MEDIUM-бот (победа/блок/центр/random) угроз НЕ СТРОИТ — партии вечные (65% ничьих),
                // поэтому для симуляции баланса берём строящую эвристику (форкается → побеждает).
                val move = heuristicMove(board, player, random)
                if (move == null) {
                    status = GameStatus.Draw
                    break
                }
                val result = CampaignEngine.evaluateVanishingBoard(
                    board, player, move, LevelType.VANISHING_5X5, history.toList()
                )
                if (result == null) {
                    status = GameStatus.Draw
                    break
                }
                board = result.board
                if (isX) xHistory.add(move) else oHistory.add(move)
                status = GameRules.evaluate(board, 4, player)
                moves++
            }

            when (status) {
                is GameStatus.Win -> if (status.winner == Player.X) xWins++ else oWins++
                GameStatus.Draw -> draws++
                else -> draws++ // не успели закончить за maxMoves — считаем ничьей
            }
        }

        val drawShare = draws.toDouble() / games
        assertTrue(
            drawShare < 0.30,
            "AC-B4: доля ничьих $draws/$games (${(drawShare * 100).toInt()}%) >= 30% — регресс «вечной ничьей»"
        )
        assertTrue(
            xWins > oWins,
            "AC-B4: побед X ($xWins) должно быть больше, чем O ($oWins) — первый ход выигрывает"
        )
    }

    /**
     * Тестовая эвристика «строящей» стороны для симуляции AC-B4 (не игровая логика приложения):
     * 1) немедленная победа; 2) немедленная блокировка; 3) клетка с максимумом
     * Σ(свои²×10 по своим линиям без врага) − |cell − центр| + seeded-джиттер (разнообразие партий).
     */
    private fun heuristicMove(board: List<CellState>, player: Player, jitter: Random): Int? {
        val empties = board.indices.filter { board[it] == CellState.EMPTY }
        if (empties.isEmpty()) return null
        val opponent = player.opponent()
        // 1) Немедленная победа
        for (cell in empties) {
            val next = GameRules.applyMove(board, cell, player) ?: continue
            if (GameRules.evaluate(next, 4, player) is GameStatus.Win) return cell
        }
        // 2) Немедленная блокировка
        for (cell in empties) {
            val next = GameRules.applyMove(board, cell, opponent) ?: continue
            if (GameRules.evaluate(next, 4, opponent) is GameStatus.Win) return cell
        }
        // 3) Строим линии: кластеризация своих + центр + джиттер
        val lines = WinLines.cachedWinLines(25, 4)
        val mine = CellState.fromPlayer(player)
        val theirs = CellState.fromPlayer(opponent)
        var best = empties.first()
        var bestWeight = Int.MIN_VALUE
        for (cell in empties) {
            var weight = -abs(cell - 12) + jitter.nextInt(4)
            for (line in lines) {
                if (cell !in line) continue
                val own = line.count { board[it] == mine }
                val oppCount = line.count { board[it] == theirs }
                weight += if (oppCount == 0) own * own * 10 else own * 2
            }
            if (weight > bestWeight) {
                bestWeight = weight
                best = cell
            }
        }
        return best
    }

    // ===== AC-B5 / T1.4: достижимость победы X в Гомоку через открытую тройку =====

    @Test
    fun `AC-B5 открытая тройка Гомоку строит двойную угрозу и приводит к победе X`() {
        // X: {60,61,62} — открытая тройка `_ X X X _` (концы 59 и 64 свободны).
        // Ход 63 → открытая четвёрка `_ X X X X _` с ДВУМЯ победными клетками (59, 64):
        // O блокирует один конец — X выигрывает другим (перебор, без правок правил).
        val board = board11(
            60 to CellState.X, 61 to CellState.X, 62 to CellState.X,
            0 to CellState.O, 10 to CellState.O, 120 to CellState.O
        )
        val xHistory = listOf(60, 61, 62)
        val oHistory = listOf(0, 10, 120)

        // X строит открытую четвёрку в 63
        val fourth = GameRules.applyMove(board, 63, Player.X)
        assertNotNull(fourth, "Клетка 63 свободна")
        val afterFourth = requireNotNull(fourth)

        // Двойная угроза: две немедленные победные клетки 59 и 64
        val winCells = listOf(59, 64).filter { cell ->
            val simulated = GameRules.applyMove(afterFourth, cell, Player.X)
            simulated != null && GameRules.evaluate(simulated, 5, Player.X) is GameStatus.Win
        }
        assertEquals(listOf(59, 64), winCells, "Открытая четвёрка даёт две победные клетки")

        // O блокирует 59 — X побеждает в 64 (перебор второй ветки)
        val blocked = GameRules.applyMove(afterFourth, 59, Player.O)
        assertNotNull(blocked)
        val xWin = GameRules.applyMove(requireNotNull(blocked), 64, Player.X)
        assertNotNull(xWin)
        val winStatus = GameRules.evaluate(requireNotNull(xWin), 5, Player.O)
        assertTrue(winStatus is GameStatus.Win, "X побеждает линией [60..64]: $winStatus")
        assertEquals(Player.X, (winStatus as GameStatus.Win).winner)
        assertEquals(listOf(60, 61, 62, 63, 64), winStatus.winningLine)

        // Тактический слой BotEngine подтверждает: UNBEATABLE-бот на этой позиции
        // немедленно выигрывает (приоритет 1) — победа X достижима и для эвристики
        val botMove = BotEngine(Random(0)).chooseMove(
            afterFourth, Difficulty.UNBEATABLE, Player.X, LevelType.GOMOKU,
            moveHistory = xHistory + 63, opponentHistory = oHistory
        )
        assertEquals(59, botMove, "Немедленная победа X в 59 — приоритет тактического слоя")
    }
}