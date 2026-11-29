package com.example.game.domain.model

enum class Player {
    X, O;

    fun opponent(): Player = if (this == X) O else X
}
