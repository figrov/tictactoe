package com.example.game.presentation

import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.Player

sealed interface UiIntent {
    data class SelectMode(val mode: GameMode) : UiIntent
    data class SelectDifficulty(val difficulty: Difficulty) : UiIntent
    data class SelectSide(val side: Player) : UiIntent
    data class CellClicked(val index: Int) : UiIntent
    data object NewGame : UiIntent
    data object Rematch : UiIntent
    data object BackToMenu : UiIntent
    data object BackToModeSelection : UiIntent
}
