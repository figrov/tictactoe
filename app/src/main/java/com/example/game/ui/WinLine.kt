package com.example.game.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.zIndex
import com.example.game.domain.GameBoard

/**
 * Линия победы: рисуется поверх сетки, цвет Error, не перехватывает клики.
 * Отрисовывается только при наличии победителя.
 */
@Composable
fun WinLine(
    board: GameBoard,
    modifier: Modifier = Modifier
) {
    val winningCells = board.isWinningCells ?: return
    if (winningCells.isEmpty()) return

    val errorColor = MaterialTheme.colorScheme.error
    val density = LocalDensity.current
    val strokeWidth = with(density) { 12.dp.toPx() }

    Canvas(
        modifier = modifier
            .fillMaxSize()
            .zIndex(1f)
    ) {
        val cellW = size.width / 3f
        val cellH = size.height / 3f

        fun center(index: Int): Offset {
            val row = index / 3
            val col = index % 3
            return Offset(
                x = col * cellW + cellW / 2f,
                y = row * cellH + cellH / 2f
            )
        }

        val start = center(winningCells.first())
        val end = center(winningCells.last())

        drawLine(
            color = errorColor,
            start = start,
            end = end,
            strokeWidth = strokeWidth,
            cap = StrokeCap.Round
        )
    }
}
