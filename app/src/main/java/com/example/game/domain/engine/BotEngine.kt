package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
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
     */
    fun chooseMove(
        board: List<CellState>,
        difficulty: Difficulty,
        botPlayer: Player = Player.O,
        levelType: LevelType? = null,
        moveHistory: List<Int> = emptyList()
    ): Int? {
        val moves = availableMoves(board)
        if (moves.isEmpty()) return null
        
        // AC-03 / AC-05: Fallback на первый ход при отсутствии результата
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves, botPlayer, levelType, moveHistory) ?: moves.first()
            Difficulty.UNBEATABLE -> minimaxBestMove(board, botPlayer, levelType, moveHistory) ?: moves.first()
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
        moveHistory: List<Int>
    ): Int {
        val opponent = botPlayer.opponent()
        
        // 1. Выиграть сейчас
        findWinningMove(board, botPlayer, levelType, moveHistory)?.let { return it }
        
        // 2. Заблокировать угрозу противника
        val opponentHistory = historyFromBoard(board, opponent)
        findWinningMove(board, opponent, levelType, opponentHistory)?.let { return it }
        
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
     */
    private fun minimaxBestMove(
        board: List<CellState>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): Int? {
        val opponent = botPlayer.opponent()
        val initialBotHistory = moveHistory
        val initialOppHistory = historyFromBoard(board, opponent)
        val winCond = getWinCondition(levelType)
        
        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null
        
        // AC-05: приоритет центра для быстреего поиска
        val moves = prioritizedMoves(board, botPlayer)
        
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
                beta = Int.MAX_VALUE
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    /**
     * Minimax с Alpha-Beta pruning. Глубина ограничена MINIMAX_MAX_DEPTH (=3).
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
        beta: Int
    ): Int {
        val status = GameRules.evaluate(board, getWinCondition(levelType))
        
        // Terminal states
        when (status) {
            is GameStatus.Win -> return if (status.winner == botPlayer) WIN_SCORE - depth else depth - WIN_SCORE
            GameStatus.Draw -> return 0
            else -> Unit
        }
        
        // AC-05: Ограничение глубины для производительности на больших полях
        if (depth >= MINIMAX_MAX_DEPTH) {
            return evaluatePosition(board, botPlayer, getWinCondition(levelType))
        }

        return if (isMaximizing) {
            var best = Int.MIN_VALUE
            var currentAlpha = alpha
            for (index in availableMoves(board)) {
                val next = simulateMove(board, index, botPlayer, levelType, botHistory) ?: continue
                best = maxOf(best, minimax(next, false, botPlayer, opponent, depth + 1, levelType, botHistory + index, oppHistory, currentAlpha, beta))
                currentAlpha = maxOf(currentAlpha, best)
                if (beta <= currentAlpha) break // Alpha-beta pruning
            }
            best
        } else {
            var best = Int.MAX_VALUE
            var currentBeta = beta
            for (index in availableMoves(board)) {
                val next = simulateMove(board, index, opponent, levelType, oppHistory) ?: continue
                best = minOf(best, minimax(next, true, botPlayer, opponent, depth + 1, levelType, botHistory, oppHistory + index, alpha, currentBeta))
                currentBeta = minOf(currentBeta, best)
                if (currentBeta <= alpha) break // Alpha-beta pruning
            }
            best
        }
    }

    /**
     * Эвристическая оценка позиции (используется при достижении максимальной глубины).
     * Score = (Свои_почти_готовые * 10) + (Свои_открытые * 5) - (Враги_почти_готовые * 15)
     */
    private fun evaluatePosition(board: List<CellState>, player: Player, winCondition: Int): Int {
        val opponent = player.opponent()
        val lines = WinLines.generateWinLines(board.size, winCondition)
        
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
     * Приоритезированные ходы: центр, углы, затем остальные.
     */
    private fun prioritizedMoves(board: List<CellState>, player: Player): List<Int> {
        val moves = availableMoves(board)
        val center = board.size / 2
        
        val sorted = moves.sortedWith(compareBy({ it != center }, { 
            // Углы
            val side = sqrt(board.size.toDouble()).toInt()
            val corners = setOf(0, side - 1, (side - 1) * side, side * side - 1)
            it !in corners
        }))
        return sorted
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
        private const val WIN_SCORE = 1000
    }
}
