package io.github.figrov.tictactoe.domain.engine

import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.LevelResult
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.engine.GameRules
import kotlin.random.Random

data class CampaignEngineResult(
    val board: List<CellState>,
    val removedFigureIndex: Int? = null,
    val isGameOver: Boolean = false // AC-01: флаг завершения игры (все фигуры удалены)
)

object CampaignEngine {
    
    fun applyLevelResult(
        current: CampaignState,
        result: LevelResult,
        levelNumber: Int
    ): CampaignState {
        if (current.lives <= 0) {
            return current
        }
        
        val newLives = when (result) {
            LevelResult.WIN -> current.lives + 1
            LevelResult.DRAW -> current.lives
            LevelResult.LOSS -> current.lives - 1
        }
        
        val newCompleted = if (result == LevelResult.WIN) {
            current.completedLevels + levelNumber
        } else {
            current.completedLevels
        }
        
        val newScores = current.levelScores + (levelNumber to result)
        
        val nextLevel = if (result == LevelResult.WIN) {
            levelNumber + 1
        } else {
            levelNumber
        }
        
        return current.copy(
            lives = newLives,
            currentLevel = nextLevel,
            completedLevels = newCompleted,
            levelScores = newScores
        )
    }
    
    fun createInitialCampaignState(): CampaignState = CampaignState()
    
    fun getLevelInfo(levelNumber: Int): LevelInfo {
        return LevelInfo.all().first { it.number == levelNumber }
    }
    
/**
      * Оценка доски с FIFO-удалением фигур для VANISHING уровней.
      * Поддерживает boardSize = 3, 5, 9 с соответствующими лимитами фигур.
      *
      * FEAT-14 (SPEC §10.4, AC-GIFT-10): [maxFiguresOverride] — бафф «Запасная фигура +1»
      * временно расширяет лимит на +1 для ТЕКУЩЕЙ партии (по умолчанию null — базовый
      * лимит из LevelInfo, поведение FEAT-08 не меняется). [moveHistory] — полная история
      * ходов игрока (включая все предыдущие ходы, даже если фигуры исчезнули).
      * [presetFigures] — пресеты форы на старте: при срабатывании FIFO они считаются 
      * СТАНЕЙШИМИ фигурами и удаляются первыми (не входят в историю ходов).
      */
    fun evaluateVanishingBoard(
        board: List<CellState>,
        player: Player,
        index: Int,
        levelType: LevelType,
        moveHistory: List<Int> = emptyList(),
        maxFiguresOverride: Int? = null,
        presetFigures: List<Int> = emptyList()
    ): CampaignEngineResult? {
        // Классический уровень без FIFO
        if (levelType == LevelType.CLASSIC_3X3) {
            return GameRules.applyMove(board, index, player)?.let { CampaignEngineResult(it, null, false) }
        }
        
        // Только VANISHING уровни
        if (levelType !in listOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )) {
            return GameRules.applyMove(board, index, player)?.let { CampaignEngineResult(it, null, false) }
        }
        
        val levelInfo = LevelInfo.all().first { it.type == levelType }
        // FEAT-14 (AC-GIFT-10): бафф «Запасная фигура +1» расширяет лимит на +1 для текущей партии
        val maxFigures = maxFiguresOverride ?: levelInfo.maxFigures ?: return null
        val boardSize = levelInfo.boardSize
        
        // Проверка валидности индекса
        if (index !in board.indices || board[index] != CellState.EMPTY) {
            return null
        }
        
        // Создаем копию и ставим новую фигуру
        val boardCopy = board.toMutableList()
        boardCopy[index] = CellState.fromPlayer(player)
        
        var removedFigureIndex: Int? = null
        var isGameOver = false
        
        // Проверяем лимит фигур и применяем FIFO при необходимости
        val playerCell = CellState.fromPlayer(player)
        val playerFiguresAfter = boardCopy.count { it == playerCell }
        
        if (playerFiguresAfter > maxFigures) {
            // FEAT-14 (SPEC §10.4/AC-GIFT-09): пресеты форы на старте — СТАНЕЙШИЕ фигуры,
            // не входящие в историю ходов; при срабатывании FIFO удаляются ПЕРВЫМИ
            val presetOnBoard = presetFigures.firstOrNull {
                it != index && it in boardCopy.indices && boardCopy[it] == playerCell
            }
            // FIFO: удаляем самую старую фигуру из истории
            // ВАЖНО: используем ПОЛНУЮ историю ходов, даже если фигуры исчезли
            // (это нужно для корректного Undo и восстановления фигур)
            when {
                presetOnBoard != null -> {
                    boardCopy[presetOnBoard] = CellState.EMPTY
                    removedFigureIndex = presetOnBoard
                }
                moveHistory.isNotEmpty() -> {
                    // QA-14-02: используем ПОЛНУЮ историю без фильтрации
                    // Это критично для корректного Undo - при отмене нужно восстановить
                    // именно ту фигуру, которая была удалена
                    val vanishingIndex = moveHistory.firstOrNull {
                        it != index && it in boardCopy.indices && boardCopy[it] == playerCell
                    }
                    if (vanishingIndex != null) {
                        boardCopy[vanishingIndex] = CellState.EMPTY
                        removedFigureIndex = vanishingIndex
                    }
                }
                else -> {
                    // Fallback: ищем фигуры на доске (кроме новой)
                    val currentFigures = boardCopy.withIndex()
                        .filter { it.value == playerCell && it.index != index }
                        .map { it.index }
                        .sorted()
                    
                    if (currentFigures.isNotEmpty()) {
                        val vanishingIndex = currentFigures.first()
                        boardCopy[vanishingIndex] = CellState.EMPTY
                        removedFigureIndex = vanishingIndex
                    }
                }
            }
            
            // AC-01: если после удаления не осталось фигур игрока — игра завершена
            if (!boardCopy.any { it == playerCell }) {
                isGameOver = true
            }
        }
        
        return CampaignEngineResult(boardCopy.toList(), removedFigureIndex, isGameOver)
    }

    // ===== AC-G2 (FEAT-07): расширение поля Гомоку 11×11 → 15×15 =====

    /**
     * Сторона квадратного поля по длине списка клеток (0 — если доска не квадратная).
     */
    fun sideOf(board: List<CellState>): Int {
        val side = kotlin.math.sqrt(board.size.toDouble()).toInt()
        return if (side * side == board.size) side else 0
    }

    /**
     * AC-G2: нужен ли расширение доски после хода [index] на поле со стороной [side].
     * Условие: ход совершён в ≤ [EXPANSION_EDGE_MARGIN] клетках от границы ТЕКУЩЕЙ
     * видимой области (ряд/колонка ≤ margin или ≥ side − 1 − margin).
     * Расширяется только базовое поле Гомоку 11×11; 15×15 — максимум, назад не сжимается.
     */
    fun needsBoardExpansion(index: Int, side: Int): Boolean {
        if (side != GOMOKU_BASE_SIDE || index !in 0 until side * side) return false
        val row = index / side
        val col = index % side
        val nearEdge = row <= EXPANSION_EDGE_MARGIN || row >= side - 1 - EXPANSION_EDGE_MARGIN ||
            col <= EXPANSION_EDGE_MARGIN || col >= side - 1 - EXPANSION_EDGE_MARGIN
        return nearEdge
    }

    /**
     * AC-G2: расширить доску до [newSide]×[newSide] с центрированием существующих фигур.
     * Возвращает null, если [newSide] ≤ текущей стороны (доска никогда не сжимается).
     */
    fun expandBoard(board: List<CellState>, newSide: Int): List<CellState>? {
        val oldSide = sideOf(board)
        if (oldSide <= 0 || newSide <= oldSide) return null
        val offset = (newSide - oldSide) / 2
        val newBoard = MutableList(newSide * newSide) { CellState.EMPTY }
        board.forEachIndexed { index, cell ->
            if (cell != CellState.EMPTY) {
                val r = index / oldSide + offset
                val c = index % oldSide + offset
                newBoard[r * newSide + c] = cell
            }
        }
        return newBoard
    }

    /**
     * AC-G2: смещение индексов истории ходов после центрирующего расширения
     * oldSide×oldSide → newSide×newSide (offset строк и offset колонок).
     */
    fun expansionHistoryShift(oldSide: Int, newSide: Int): Int {
        val offset = (newSide - oldSide) / 2
        return offset * newSide + offset
    }

    const val GOMOKU_BASE_SIDE = 11
    const val GOMOKU_EXPANDED_SIDE = 15
    const val EXPANSION_EDGE_MARGIN = 2
}