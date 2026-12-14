package com.example.game.domain.engine

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import kotlin.random.Random

class BotEngine(
    private val random: Random = Random.Default
) {
    /**
     * Выбор хода бота.
     *
     * Для обычных уровней [levelType] == null: классический минимакс/эвристика
     * без учёта исчезающих фигур.
     *
     * Для уровней VANISHING_* симуляция хода делегируется в [CampaignEngine.evaluateVanishingBoard],
     * чтобы бот видел поле ПОСЛЕ удаления самой старой фигуры и не пытался
     * достроить линию из клетки, которая исчезнет в момент хода.
     *
     * @param moveHistory упорядоченная история ходов ТЕКУЩЕГО игрока (бота).
     *        Используется для корректной FIFO-симуляции собственного хода бота.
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
        
        // AC-03: Fallback — если алгоритм не нашёл хода при наличии свободных клеток, 
        // вернуть первый доступный. Игра никогда не зависает в «Ход: O».
        return when (difficulty) {
            Difficulty.EASY -> moves[random.nextInt(moves.size)]
            Difficulty.MEDIUM -> mediumMove(board, moves, botPlayer, levelType, moveHistory) ?: moves.first()
            Difficulty.UNBEATABLE -> minimaxBestMove(board, botPlayer, levelType, moveHistory) ?: moves.first()
        }
    }

    private fun mediumMove(
        board: List<CellState>,
        moves: List<Int>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): Int {
        val opponent = botPlayer.opponent()
        // 1. Выиграть прямо сейчас (с учётом исчезающих фигур).
        findWinningMove(board, botPlayer, levelType, moveHistory)?.let { return it }
        // 2. Заблокировать победный ход оппонента. История оппонента восстанавливается
        //    из текущего поля (Семёныч передал только одну историю — текущего игрока),
        //    поэтому для блокировки берём позиции фигур оппонента на доске как FIFO-аппроксимацию.
        val opponentHistory = historyFromBoard(board, opponent)
        findWinningMove(board, opponent, levelType, opponentHistory)?.let { return it }
        // 3. Случайный допустимый ход.
        return moves[random.nextInt(moves.size)]
    }

    private fun findWinningMove(
        board: List<CellState>,
        player: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): Int? {
        for (index in availableMoves(board)) {
            val next = simulateMove(board, index, player, levelType, moveHistory) ?: continue
            val status = GameRules.evaluate(next)
            if (status is GameStatus.Win && status.winner == player) return index
        }
        return null
    }

    private fun minimaxBestMove(
        board: List<CellState>,
        botPlayer: Player,
        levelType: LevelType?,
        moveHistory: List<Int>
    ): Int? {
        val opponent = botPlayer.opponent()
        val initialBotHistory = moveHistory
        val initialOppHistory = historyFromBoard(board, opponent)
        var bestScore = Int.MIN_VALUE
        var bestMove: Int? = null
        for (index in availableMoves(board)) {
            val next = simulateMove(board, index, botPlayer, levelType, initialBotHistory) ?: continue
            val score = minimax(
                board = next,
                isMaximizing = false,
                botPlayer = botPlayer,
                opponent = opponent,
                depth = 1,
                levelType = levelType,
                botHistory = initialBotHistory + index,
                oppHistory = initialOppHistory
            )
            if (score > bestScore) {
                bestScore = score
                bestMove = index
            }
        }
        return bestMove
    }

    private fun minimax(
        board: List<CellState>,
        isMaximizing: Boolean,
        botPlayer: Player,
        opponent: Player,
        depth: Int,
        levelType: LevelType?,
        botHistory: List<Int>,
        oppHistory: List<Int>
    ): Int {
        when (val status = GameRules.evaluate(board)) {
            is GameStatus.Win -> return if (status.winner == botPlayer) 10 - depth else depth - 10
            GameStatus.Draw -> return 0
            GameStatus.Idle -> return 0
            is GameStatus.Playing -> Unit
        }
        // На исчезающих уровнях партия может не завершиться (фигуры удаляются),
        // поэтому ограничиваем глубину рекурсии.
        if (depth >= MINIMAX_MAX_DEPTH) return 0

        return if (isMaximizing) {
            var best = Int.MIN_VALUE
            for (index in availableMoves(board)) {
                val next = simulateMove(board, index, botPlayer, levelType, botHistory) ?: continue
                best = maxOf(
                    best,
                    minimax(next, false, botPlayer, opponent, depth + 1, levelType, botHistory + index, oppHistory)
                )
                if (best == 10 - (depth + 1)) break
            }
            best
        } else {
            var best = Int.MAX_VALUE
            for (index in availableMoves(board)) {
                val next = simulateMove(board, index, opponent, levelType, oppHistory) ?: continue
                best = minOf(
                    best,
                    minimax(next, true, botPlayer, opponent, depth + 1, levelType, botHistory, oppHistory + index)
                )
                if (best == depth + 1 - 10) break
            }
            best
        }
    }

    /**
     * Симуляция хода: для VANISHING-уровней делегирует FIFO-логику в [CampaignEngine],
     * для остальных — обычная расстановка фигуры через [GameRules].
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
     * FIFO-аппроксимация истории ходов игрока по позициям его фигур на доске.
     * Используется для оппонента, чья упорядоченная история недоступна
     * (в контракт передаётся только история текущего игрока).
     */
    private fun historyFromBoard(board: List<CellState>, player: Player): List<Int> {
        val cell = CellState.fromPlayer(player)
        return board.indices.filter { board[it] == cell }
    }

    private fun availableMoves(board: List<CellState>): List<Int> =
        board.indices.filter { board[it] == CellState.EMPTY }

    companion object {
        private val VANISHING_TYPES = setOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )
        private const val MINIMAX_MAX_DEPTH = 9
    }
}
