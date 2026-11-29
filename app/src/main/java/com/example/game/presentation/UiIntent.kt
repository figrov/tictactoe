package com.example.game.presentation

import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode

sealed interface UiIntent {
    data class SelectMode(val mode: GameMode) : UiIntent
    data class SelectDifficulty(val difficulty: Difficulty) : UiIntent
    data class CellClicked(val index: Int) : UiIntent
    data object NewGame : UiIntent
}
