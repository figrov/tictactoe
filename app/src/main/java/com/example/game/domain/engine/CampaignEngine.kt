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

object CampaignEngine {
    
    fun applyLevelResult(
        current: CampaignState,
        result: LevelResult,
        levelNumber: Int
    ): CampaignState {
        require(levelNumber == current.currentLevel) { "Level mismatch" }
        
        // Защита при 0 жизней - не начисляем жизни и не открываем уровни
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
    
    fun evaluateVanishingBoard(
        board: List<CellState>,
        player: Player,
        index: Int,
        levelType: LevelType,
        moveHistory: List<Int> = emptyList()
    ): List<CellState>? {
        // Для классического уровня 1 механика FIFO не применяется
        if (levelType == LevelType.CLASSIC_3X3) {
            return GameRules.applyMove(board, index, player)
        }
        
        // Для исчезающих уровней применяем механику FIFO при необходимости
        if (levelType !in listOf(
            LevelType.VANISHING_3X3,
            LevelType.VANISHING_5X5,
            LevelType.VANISHING_9X9
        )) {
            return GameRules.applyMove(board, index, player)
        }
        
        val levelInfo = getLevelInfo(
            when (levelType) {
                LevelType.VANISHING_3X3 -> 2
                LevelType.VANISHING_5X5 -> 4
                LevelType.VANISHING_9X9 -> 6
                else -> throw IllegalArgumentException("Invalid vanishing level")
            }
        )
        
        val maxFigures = levelInfo.maxFigures ?: return null
        val playerFigures = board.withIndex().filter { it.value == CellState.fromPlayer(player) }
        
        if (playerFigures.size < maxFigures) {
            return GameRules.applyMove(board, index, player)
        }
        
        val boardCopy = board.toMutableList()
        // На Уровне 2 при 4-м ходе удаляем самый ранний ход из истории
        val vanishingIndex = if (moveHistory.isNotEmpty()) {
            moveHistory.first()
        } else {
            playerFigures.first().index
        }
        
        boardCopy[vanishingIndex] = CellState.EMPTY
        boardCopy[index] = when (player) {
            Player.X -> CellState.X
            Player.O -> CellState.O
        }
        
        return boardCopy
    }
    
    private fun List<CellState>.applyMove(index: Int, player: Player): List<CellState> {
        if (index !in indices) return this
        if (this[index] != CellState.EMPTY) return this
        
        return toMutableList().also { it[index] = CellState.fromPlayer(player) }
    }
}