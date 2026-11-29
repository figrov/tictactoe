package com.example.game.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.presentation.GameUiState
import com.example.game.presentation.GameViewModel
import com.example.game.presentation.UiIntent

@Composable
fun TicTacToeScreen(
    viewModel: GameViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    TicTacToeContent(
        state = state,
        onIntent = viewModel::onIntent
    )
}

@Composable
fun TicTacToeContent(
    state: GameUiState,
    onIntent: (UiIntent) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = Color(0xFF101820)
    ) {
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Text(
                text = "Крестики-нолики",
                style = MaterialTheme.typography.headlineMedium,
                color = Color(0xFFFEE715),
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(16.dp))

            if (state.showModeSelection) {
                ModeSelection(onIntent = onIntent)
            } else if (state.showDifficultySelection) {
                DifficultySelection(onIntent = onIntent)
            } else {
                GameBoardSection(state = state, onIntent = onIntent)
            }
        }
    }
}

@Composable
private fun ModeSelection(onIntent: (UiIntent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.MODE_SELECTION),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2733))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Выберите режим игры",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(20.dp))
            Button(
                onClick = { onIntent(UiIntent.SelectMode(GameMode.PVP)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(UiTags.MODE_PVP),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFFFEE715), contentColor = Color(0xFF101820))
            ) {
                Text("2 игрока", fontWeight = FontWeight.Bold)
            }
            Spacer(modifier = Modifier.height(12.dp))
            Button(
                onClick = { onIntent(UiIntent.SelectMode(GameMode.PVE)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .testTag(UiTags.MODE_PVE),
                colors = ButtonDefaults.buttonColors(containerColor = Color(0xFF4FC3F7), contentColor = Color(0xFF101820))
            ) {
                Text("Против ИИ", fontWeight = FontWeight.Bold)
            }
        }
    }
}

@Composable
private fun DifficultySelection(onIntent: (UiIntent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.DIFFICULTY_SELECTION),
        colors = CardDefaults.cardColors(containerColor = Color(0xFF1C2733))
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Выберите сложность",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(20.dp))
            DifficultyButton(
                text = "Лёгкий",
                tag = UiTags.DIFF_EASY,
                color = Color(0xFF81C784),
                onClick = { onIntent(UiIntent.SelectDifficulty(Difficulty.EASY)) }
            )
            Spacer(modifier = Modifier.height(12.dp))
            DifficultyButton(
                text = "Средний",
                tag = UiTags.DIFF_MEDIUM,
                color = Color(0xFFFFB74D),
                onClick = { onIntent(UiIntent.SelectDifficulty(Difficulty.MEDIUM)) }
            )
            Spacer(modifier = Modifier.height(12.dp))
            DifficultyButton(
                text = "Непобедимый",
                tag = UiTags.DIFF_UNBEATABLE,
                color = Color(0xFFE57373),
                onClick = { onIntent(UiIntent.SelectDifficulty(Difficulty.UNBEATABLE)) }
            )
        }
    }
}

@Composable
private fun DifficultyButton(
    text: String,
    tag: String,
    color: Color,
    onClick: () -> Unit
) {
    Button(
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .testTag(tag),
        colors = ButtonDefaults.buttonColors(containerColor = color, contentColor = Color(0xFF101820))
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun GameBoardSection(
    state: GameUiState,
    onIntent: (UiIntent) -> Unit
) {
    state.difficultyText?.let { diff ->
        Text(
            text = diff,
            modifier = Modifier.testTag(UiTags.INDICATOR_DIFFICULTY),
            color = Color(0xFFB0BEC5),
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    Text(
        text = state.statusText,
        modifier = Modifier.testTag(UiTags.STATUS_TEXT),
        color = Color.White,
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(20.dp))

    BoardGrid(
        board = state.board,
        winningLine = state.winningLine,
        isLocked = state.isBoardLocked || !state.isGameActive || state.status is com.example.game.domain.model.GameStatus.Win || state.status is com.example.game.domain.model.GameStatus.Draw,
        onCellClick = { onIntent(UiIntent.CellClicked(it)) }
    )

    Spacer(modifier = Modifier.height(24.dp))
    OutlinedButton(
        onClick = { onIntent(UiIntent.NewGame) },
        modifier = Modifier.testTag(UiTags.BTN_NEW_GAME)
    ) {
        Text("Новая игра", color = Color(0xFFFEE715))
    }
}

@Composable
private fun BoardGrid(
    board: List<CellState>,
    winningLine: List<Int>?,
    isLocked: Boolean,
    onCellClick: (Int) -> Unit
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag(UiTags.BOARD)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            for (row in 0 until 3) {
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    for (col in 0 until 3) {
                        val index = row * 3 + col
                        BoardCell(
                            index = index,
                            cellState = board[index],
                            enabled = !isLocked && board[index] == CellState.EMPTY,
                            onClick = { onCellClick(index) },
                            modifier = Modifier.weight(1f).fillMaxSize()
                        )
                    }
                }
            }
        }

        if (winningLine != null) {
            WinLineOverlay(winningLine = winningLine)
        }
    }
}

@Composable
private fun BoardCell(
    index: Int,
    cellState: CellState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val symbolColor = when (cellState) {
        CellState.X -> Color(0xFFFEE715)
        CellState.O -> Color(0xFF4FC3F7)
        CellState.EMPTY -> Color.Transparent
    }
    Box(
        modifier = modifier
            .testTag(UiTags.CELL_PREFIX + index)
            .padding(4.dp)
            .background(Color(0xFF243447), RoundedCornerShape(12.dp))
            .border(2.dp, Color(0xFF90A4AE), RoundedCornerShape(12.dp))
            .clickable(enabled = enabled, onClick = onClick),
        contentAlignment = Alignment.Center
    ) {
        if (cellState != CellState.EMPTY) {
            Text(
                text = cellState.name,
                color = symbolColor,
                fontSize = 48.sp,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
private fun WinLineOverlay(winningLine: List<Int>) {
    // Non-interactive overlay; no clickable modifiers.
    androidx.compose.foundation.Canvas(
        modifier = Modifier.fillMaxSize()
    ) {
        if (winningLine.size < 2) return@Canvas
        val cellW = size.width / 3f
        val cellH = size.height / 3f
        fun center(index: Int): Offset {
            val r = index / 3
            val c = index % 3
            return Offset(c * cellW + cellW / 2f, r * cellH + cellH / 2f)
        }
        val start = center(winningLine.first())
        val end = center(winningLine.last())
        drawLine(
            color = Color(0xFFFF5252),
            start = start,
            end = end,
            strokeWidth = 12f,
            cap = StrokeCap.Round
        )
    }
}
