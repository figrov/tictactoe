package com.example.game.domain.model

sealed interface GameStatus {
    data object Idle : GameStatus
    data class Playing(val currentPlayer: Player) : GameStatus
    data class Win(val winner: Player, val winningLine: List<Int>) : GameStatus
    data object Draw : GameStatus
}
