package com.example.game.domain.engine

import com.example.game.domain.model.CampaignState
import com.example.game.domain.model.LevelResult
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import com.example.game.domain.model.CellState
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.engine.GameRules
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
     */
    fun evaluateVanishingBoard(
        board: List<CellState>,
        player: Player,
        index: Int,
        levelType: LevelType,
        moveHistory: List<Int> = emptyList()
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
        val maxFigures = levelInfo.maxFigures ?: return null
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
            // FIFO: удаляем самую старую фигуру из истории
            val validHistory = moveHistory.filter { 
                it in boardCopy.indices && boardCopy[it] == playerCell 
            }
            
            if (validHistory.isNotEmpty()) {
                val vanishingIndex = validHistory.first()
                boardCopy[vanishingIndex] = CellState.EMPTY
                removedFigureIndex = vanishingIndex
            } else {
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
            
            // AC-01: если после удаления не осталось фигур игрока — игра завершена
            if (!boardCopy.any { it == playerCell }) {
                isGameOver = true
            }
        }
        
        return CampaignEngineResult(boardCopy.toList(), removedFigureIndex, isGameOver)
    }
}