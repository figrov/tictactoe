package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import kotlin.math.abs
import kotlin.random.Random

class BotEngine(
    private val random: Random = Random.Default
) {
    /**
     * Выбор хода бота для поля любого размера.
     *
     * Для VANISHING уровней симуляция FIFO через [CampaignEngine.evaluateVanishingBoard].
     *
     * @param boardSize размер поля (9 для 3×3, 25 для 5×5, 81 для 9×9)
     * @param winCondition количество символов в ряд для победы
     * @param maxFigures лимит фигур игрока на поле (null для CLASSIC)
     * @param opponentHistory AC-B4: реальная история ходов оппонента (xMoves/oMoves)
     *   для точной FIFO-симуляции в minimax; при пустой списке — fallback из доски
     */
    fun chooseMove(
        board: List<CellState>,
        difficulty: Difficulty,
        botPlayer: Player = Player.O,
        levelType: LevelType? = null,
        moveHistory: List<Int> = emptyList(),
        opponentHistory: List<Int> = emptyList()
    ): Int? {
        val moves = availableMoves(board)
        if (moves.isEmpty()) return null
        
        // AC-03 / AC-05: Fallback на первый ход при отсутствии результата
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves, botPlayer, levelType, moveHistory, opponentHistory) ?: moves.first()
            Difficulty.UNBEATABLE -> minimaxBestMove(board, botPlayer, levelType, moveHistory, opponentHistory) ?: moves.first()
        }
    }

    /**
     * Эвристика среднего уровня: победа → блокировка → случайный ход.
     */
    private fun mediumMove(
        board: List<CellState>,
        moves: List<Int>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        opponentHistory: List<Int>
    ): Int {
        val opponent = botPlayer.opponent()
        
        // 1. Выиграть сейчас
        findWinningMove(board, botPlayer, levelType, moveHistory)?.let { return it }
        
        // 2. Заблокировать угрозу противника (AC-B4: реальная история оппонента для FIFO)
        val oppHistory = opponentHistory.ifEmpty { historyFromBoard(board, opponent) }
        findWinningMove(board, opponent, levelType, oppHistory)?.let { return it }
        
        // 3. Приоритет центру (если доступен)
        val center = board.size / 2
        if (center in moves) return center
        
        // 4. Случайный ход
        return moves[random.nextInt(moves.size)]
    }

    /**
     * Поиск победного хода.
     */
    private fun findWinningMove(
        board: List<CellState>,
        player: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): Int? {
        for (index in availableMoves(board)) {
            val next = simulateMove(board, index, player, levelType, moveHistory) ?: continue
            val status = GameRules.evaluate(next, getWinCondition(levelType), player.opponent())
            if (status is GameStatus.Win && status.winner == player) return index
        }
        return null
    }

    /**
     * Минимакс с Alpha-Beta отсечением, глубина ≤3 для производительности на 5×5.
     * AC-B4 (FEAT-06): на 9×9 глубина 2 + кандидаты в радиусе 2 клеток от фигур,
     * чтобы уложиться в бюджет < 300 мс на ход.
     */
    private fun minimaxBestMove(
        board: List<CellState>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>,
        opponentHistory: List<Int>
    ): Int? {
        val opponent = botPlayer.opponent()
        val initialBotHistory = moveHistory
        // AC-B4: реальная история оппонента вместо historyFromBoard — точный FIFO в ветках симуляции
        val initialOppHistory = opponentHistory.ifEmpty { historyFromBoard(board, opponent) }
        val maxDepth = depthLimit(board.size)

        // AC-G4 (FEAT-07): Гомоку — открытая/закрытая четвёрка есть критический приоритет:
        // сразу выигрываем, иначе блокируем победный ход противника.
        if (levelType == LevelType.GOMOKU) {
            findWinningMove(board, botPlayer, levelType, initialBotHistory)?.let { return it }
            findWinningMove(board, opponent, levelType, initialOppHistory)?.let { return it }
        }

        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null

        // AC-05: приоритет центра для более раннего отсева; AC-B4: сужение до кандидатов
        // AC-G4: на Гомоку дополнительно режем ветвление по активности соседних клеток
        val moves = if (levelType == LevelType.GOMOKU) {
            gomokuCandidates(board, GOMOKU_ROOT_BRANCHING)
        } else {
            prioritizedMoves(board, candidateMoves(board))
        }

        for (index in moves) {
            val next = simulateMove(board, index, botPlayer, levelType, initialBotHistory) ?: continue
            val score = minimax(
                board = next,
                isMaximizing = false,
                botPlayer = botPlayer,
                opponent = opponent,
                depth = 1,
                levelType = levelType,
                botHistory = initialBotHistory + index,
                oppHistory = initialOppHistory,
                alpha = Int.MIN_VALUE,
                beta = Int.MAX_VALUE,
                maxDepth = maxDepth
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    /**
     * Minimax с Alpha-Beta pruning. Глубина ограничена [maxDepth] (3 для малых полей, 2 для 9×9).
     */
    private fun minimax(
        board: List<CellState>,
        isMaximizing: Boolean,
        botPlayer: Player,
        opponent: Player,
        depth: Int,
        levelType: LevelType?,
        botHistory: List<Int>,
        oppHistory: List<Int>,
        alpha: Int,
        beta: Int,
        maxDepth: Int
    ): Int {
        val status = GameRules.evaluate(board, getWinCondition(levelType))
        
        // Terminal states
        when (status) {
            is GameStatus.Win -> return if (status.winner == botPlayer) WIN_SCORE - depth else depth - WIN_SCORE
            GameStatus.Draw -> return 0
            else -> Unit
        }
        
        // AC-05: Ограничение глубины для производительности на больших полях
        if (depth >= maxDepth) {
            return evaluatePosition(board, botPlayer, getWinCondition(levelType), levelType)
        }

        return if (isMaximizing) {
            var best = Int.MIN_VALUE
            var currentAlpha = alpha
            for (index in nodeCandidates(board, levelType)) {
                val next = simulateMove(board, index, botPlayer, levelType, botHistory) ?: continue
                best = maxOf(best, minimax(next, false, botPlayer, opponent, depth + 1, levelType, botHistory + index, oppHistory, currentAlpha, beta, maxDepth))
                currentAlpha = maxOf(currentAlpha, best)
                if (beta <= currentAlpha) break // Alpha-beta pruning
            }
            best
        } else {
            var best = Int.MAX_VALUE
            var currentBeta = beta
            for (index in nodeCandidates(board, levelType)) {
                val next = simulateMove(board, index, opponent, levelType, oppHistory) ?: continue
                best = minOf(best, minimax(next, true, botPlayer, opponent, depth + 1, levelType, botHistory, oppHistory + index, alpha, currentBeta, maxDepth))
                currentBeta = minOf(currentBeta, best)
                if (currentBeta <= alpha) break // Alpha-beta pruning
            }
            best
        }
    }

    /**
     * Эвристическая оценка позиции (используется при достижении максимальной глубины).
     * Score = (Свои_почти_готовые * 10) + (Свои_открытые * 5) - (Враги_почти_готовые * 15)
     * AC-B4: линии берутся из кэша WinLines, а не генерируются заново.
     * AC-G4: для Гомоку — отдельная эвристика (четвёрки/тройки с весами угроз).
     */
    private fun evaluatePosition(
        board: List<CellState>,
        player: Player,
        winCondition: Int,
        levelType: LevelType? = null
    ): Int {
        if (levelType == LevelType.GOMOKU) return evaluateGomokuPosition(board, player)
        val opponent = player.opponent()
        val lines = WinLines.cachedWinLines(board.size, winCondition)
        
        var score = 0
        
        for (line in lines) {
            if (line.any { it >= board.size }) continue
            
            val playerCount = line.count { board[it] == CellState.fromPlayer(player) }
            val opponentCount = line.count { board[it] == CellState.fromPlayer(opponent) }
            val emptyCount = line.count { board[it] == CellState.EMPTY }
            
            // Свои почти готовые линии (3 из 4, с пустым концом)
            if (playerCount >= winCondition - 1 && emptyCount > 0 && opponentCount == 0) {
                score += 10 * playerCount
            }
            
            // Свои открытые линии (2 из 4, нет врага)
            if (playerCount >= 2 && emptyCount >= 2 && opponentCount == 0) {
                score += 5 * playerCount
            }
            
            // Враги почти готовые — блокируем!
            if (opponentCount >= winCondition - 1 && emptyCount > 0 && playerCount == 0) {
                score -= 15 * opponentCount
            }
        }
        
        return score
    }

    /**
     * AC-G4 (FEAT-07): эвристика Гомоку по кэшированным линиям «5 в ряд»:
     * - своя/вражеская четвёрка (4 + пустая) — критический приоритет (выигрывает/блокирует);
     * - открытая тройка (3 + 2 пустых) — высокий приоритет;
     * - закрытая четвёрка с упором в край — чуть ниже открытой.
     */
    private fun evaluateGomokuPosition(board: List<CellState>, player: Player): Int {
        val opponent = player.opponent()
        val mine = CellState.fromPlayer(player)
        val theirs = CellState.fromPlayer(opponent)
        val lines = WinLines.cachedWinLines(board.size, GOMOKU_WIN_CONDITION)

        var score = 0
        for (line in lines) {
            if (line.any { it >= board.size }) continue

            var mineCount = 0
            var theirsCount = 0
            var emptyCount = 0
            for (i in line) {
                val cell = board[i]
                if (cell == mine) {
                    mineCount++
                } else if (cell == theirs) {
                    theirsCount++
                } else {
                    emptyCount++
                }
            }

            when {
                // Свои четвёрки — критический приоритет
                mineCount == 4 && theirsCount == 0 ->
                    score += if (emptyCount == 1) OPEN_FOUR_SCORE else CLOSED_FOUR_SCORE
                // Открытая тройка
                mineCount == 3 && theirsCount == 0 && emptyCount == 2 -> score += OPEN_THREE_SCORE
                mineCount == 2 && theirsCount == 0 && emptyCount == 3 -> score += 60
                mineCount == 1 && theirsCount == 0 -> score += 10
            }

            when {
                // Вражеские четвёрки — блокируем обязательно
                theirsCount == 4 && mineCount == 0 ->
                    score -= if (emptyCount == 1) OPEN_FOUR_SCORE - 1000 else CLOSED_FOUR_SCORE - 1000
                theirsCount == 3 && mineCount == 0 && emptyCount == 2 -> score -= OPEN_THREE_SCORE + 100
                theirsCount == 2 && mineCount == 0 && emptyCount == 3 -> score -= 50
            }
        }

        return score
    }

    /**
     * Симуляция хода с учётом FIFO для VANISHING уровней.
     */
    private fun simulateMove(
        board: List<CellState>,
        index: Int,
        player: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): List<CellState>? {
        return if (levelType != null && levelType in VANISHING_TYPES) {
            CampaignEngine.evaluateVanishingBoard(board, player, index, levelType, moveHistory)?.board
        } else {
            GameRules.applyMove(board, index, player)
        }
    }

    /**
     * История ходов из текущих позиций на доске (для оппонента).
     */
    private fun historyFromBoard(board: List<CellState>, player: Player): List<Int> {
        val cell = CellState.fromPlayer(player)
        return board.indices.filter { board[it] == cell }
    }

    /**
     * AC-B4: кандидаты хода для больших полей (сторона ≥ 5) — пустые клетки в радиусе
     * [CANDIDATE_RADIUS] ( Чебышёвское расстояние) от уже стоящих фигур.
     * На 9×9 это срезает перебор всех 81 клетки на каждом узле minimax.
     * Для 3×3 и пустой доски возвращаются все пустые клетки.
     */
    private fun candidateMoves(board: List<CellState>): List<Int> {
        val empty = availableMoves(board)
        if (empty.isEmpty()) return empty
        val side = sqrt(board.size.toDouble()).toInt()
        if (side < CANDIDATE_RADIUS_MIN_SIDE) return empty
        val occupied = board.withIndex().filter { it.value != CellState.EMPTY }.map { it.index }
        if (occupied.isEmpty()) return empty
        val candidates = empty.filter { idx ->
            val r = idx / side
            val c = idx % side
            occupied.any { o ->
                maxOf(abs(r - o / side), abs(c - o % side)) <= CANDIDATE_RADIUS
            }
        }
        // Safety-fallback: если радиус ничего не поймал — все пустые клетки
        return candidates.ifEmpty { empty }
    }

    /**
     * AC-B4: бюджет глубины — 3 для 3×3/5×5, 2 для 9×9/11×11/15×15 (< 300 мс на ход).
     */
    private fun depthLimit(boardCells: Int): Int =
        if (boardCells >= LARGE_BOARD_SIZE) MINIMAX_MAX_DEPTH_LARGE else MINIMAX_MAX_DEPTH

    /**
     * AC-G4: кандидаты для узлов minimax на Гомоку — с резкой ветвления,
     * чтобы 11×11/15×15 уложились в бюджет < 300 мс.
     */
    private fun nodeCandidates(board: List<CellState>, levelType: LevelType?): List<Int> {
        val candidates = candidateMoves(board)
        return if (levelType == LevelType.GOMOKU && candidates.size > GOMOKU_NODE_BRANCHING) {
            gomokuCandidates(board, GOMOKU_NODE_BRANCHING)
        } else {
            candidates
        }
    }

    /**
     * AC-G4: отбор кандидатов Гомоку по «активности соседей» (число занятых клеток
     * в радиусе 1 по Чебышёву) с привязкой к центру — детерминированно, без Random.
     */
    private fun gomokuCandidates(board: List<CellState>, limit: Int): List<Int> {
        val candidates = candidateMoves(board)
        if (candidates.size <= limit) return candidates
        val side = sqrt(board.size.toDouble()).toInt()
        val center = board.size / 2
        return candidates
            .map { idx -> idx to neighborActivity(board, idx, side) }
            .sortedWith(
                compareByDescending<Pair<Int, Int>> { it.second }
                    .thenBy { abs(it.first - center) }
            )
            .take(limit)
            .map { it.first }
    }

    private fun neighborActivity(board: List<CellState>, index: Int, side: Int): Int {
        val r = index / side
        val c = index % side
        var count = 0
        for (dr in -1..1) {
            for (dc in -1..1) {
                if (dr == 0 && dc == 0) continue
                val rr = r + dr
                val cc = c + dc
                if (rr in 0 until side && cc in 0 until side &&
                    board[rr * side + cc] != CellState.EMPTY
                ) {
                    count++
                }
            }
        }
        return count
    }

    /**
     * Приоритезированные кандидаты: центр, углы, затем остальные.
     */
    private fun prioritizedMoves(board: List<CellState>, candidates: List<Int>): List<Int> {
        val center = board.size / 2
        val side = sqrt(board.size.toDouble()).toInt()
        val corners = setOf(0, side - 1, (side - 1) * side, side * side - 1)
        return candidates.sortedWith(compareBy({ it != center }, { it !in corners }))
    }

    private fun availableMoves(board: List<CellState>): List<Int> =
        board.indices.filter { board[it] == CellState.EMPTY }
    
    private fun getWinCondition(levelType: LevelType?): Int {
        if (levelType == null) return 3
        return LevelInfo.all().find { it.type == levelType }?.winCondition ?: 3
    }

    private fun sqrt(x: Double): Double = kotlin.math.sqrt(x)

    companion object {
        private val VANISHING_TYPES = setOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )
        private const val MINIMAX_MAX_DEPTH = 3 // AC-05: ограничение глубины для 5×5
        private const val MINIMAX_MAX_DEPTH_LARGE = 2 // AC-B4: 9×9+ — глубина 2 в рамках бюджета 300 мс
        private const val LARGE_BOARD_SIZE = 81 // 9×9 (и больше: 11×11, 15×15)
        private const val CANDIDATE_RADIUS = 2 // AC-B4: радиус кандидатов в клетках
        private const val CANDIDATE_RADIUS_MIN_SIDE = 5 // сужение кандидатов только для полей ≥ 5×5
        private const val WIN_SCORE = 1000
        // AC-G4 (FEAT-07): Гомоку — веса эвристики и резание ветвления для бюджета < 300 мс
        private const val GOMOKU_WIN_CONDITION = 5
        private const val OPEN_FOUR_SCORE = 10000
        private const val CLOSED_FOUR_SCORE = 8000
        private const val OPEN_THREE_SCORE = 600
        private const val GOMOKU_ROOT_BRANCHING = 16
        private const val GOMOKU_NODE_BRANCHING = 12
    }
}
