package com.example.game.presentation

import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.GameStatus

data class GameUiState(
    val board: List<CellState> = List(9) { CellState.EMPTY },
    val status: GameStatus = GameStatus.Idle,
    val gameMode: GameMode? = null,
    val difficulty: Difficulty? = null,
    val isBoardLocked: Boolean = false
) {
    val showModeSelection: Boolean get() = gameMode == null
    val showDifficultySelection: Boolean get() = gameMode == GameMode.PVE && difficulty == null
    val isGameActive: Boolean get() = gameMode != null && (gameMode == GameMode.PVP || difficulty != null)

    val statusText: String
        get() = when (val s = status) {
            GameStatus.Idle -> "Выберите режим игры"
            is GameStatus.Playing -> "Ход: ${s.currentPlayer.name}"
            is GameStatus.Win -> "Победил ${s.winner.name}!"
            GameStatus.Draw -> "Ничья!"
        }

    val difficultyText: String?
        get() = when (difficulty) {
            Difficulty.EASY -> "Сложность: Лёгкий"
            Difficulty.MEDIUM -> "Сложность: Средний"
            Difficulty.UNBEATABLE -> "Сложность: Непобедимый"
            null -> null
        }

    val winningLine: List<Int>? get() = (status as? GameStatus.Win)?.winningLine
}
