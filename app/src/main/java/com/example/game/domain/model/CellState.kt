package com.example.game.domain.model

enum class CellState {
    EMPTY, X, O;

    companion object {
        fun fromPlayer(player: Player): CellState = when (player) {
            Player.X -> X
            Player.O -> O
        }
    }

    fun toPlayer(): Player? = when (this) {
        X -> Player.X
        O -> Player.O
        EMPTY -> null
    }
}
