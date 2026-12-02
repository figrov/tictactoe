package com.example.game.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.example.game.domain.model.CellState
import com.example.game.domain.model.Difficulty
import com.example.game.domain.model.GameMode
import com.example.game.domain.model.GameStatus
import com.example.game.domain.model.Player
import com.example.game.presentation.GameUiState
import com.example.game.presentation.GameViewModel
import com.example.game.presentation.UiIntent

private val BgDark = Color(0xFF101820)
private val CardDark = Color(0xFF1C2733)
private val CellDark = Color(0xFF243447)
private val AccentYellow = Color(0xFFFEE715)
private val AccentBlue = Color(0xFF4FC3F7)
private val WinRed = Color(0xFFFF5252)
private val SecondaryText = Color(0xFFCFD8DC)
private val BorderLight = Color(0xFF90A4AE)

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
        color = BgDark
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
                color = AccentYellow,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(12.dp))

            if (state.gameMode != null || state.xWins + state.oWins + state.draws > 0) {
                Scoreboard(state = state)
                Spacer(modifier = Modifier.height(12.dp))
            }

            when {
                state.showModeSelection -> ModeSelection(onIntent = onIntent)
                state.showDifficultySelection -> DifficultySelection(onIntent = onIntent)
                state.showSideSelection -> SideSelection(onIntent = onIntent)
                else -> GameBoardSection(state = state, onIntent = onIntent)
            }
        }
    }
}

@Composable
private fun Scoreboard(state: GameUiState) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp)
    ) {
        ScoreCard(
            label = "X",
            score = state.xWins,
            color = AccentYellow,
            tag = UiTags.SCORE_X,
            modifier = Modifier.weight(1f)
        )
        ScoreCard(
            label = "Ничьи",
            score = state.draws,
            color = Color.White,
            tag = UiTags.SCORE_DRAW,
            modifier = Modifier.weight(1f)
        )
        ScoreCard(
            label = "O",
            score = state.oWins,
            color = AccentBlue,
            tag = UiTags.SCORE_O,
            modifier = Modifier.weight(1f)
        )
    }
}

@Composable
private fun ScoreCard(
    label: String,
    score: Int,
    color: Color,
    tag: String,
    modifier: Modifier = Modifier
) {
    Card(
        modifier = modifier.testTag(tag),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(12.dp)
    ) {
        Column(
            modifier = Modifier
                .fillMaxWidth()
                .padding(vertical = 8.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(text = label, color = color, fontWeight = FontWeight.SemiBold, fontSize = 14.sp)
            Text(
                text = score.toString(),
                color = Color.White,
                fontWeight = FontWeight.Bold,
                fontSize = 22.sp,
                style = MaterialTheme.typography.titleLarge.copy(fontFeatureSettings = "tnum")
            )
        }
    }
}

@Composable
private fun ModeSelection(onIntent: (UiIntent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.MODE_SELECTION),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(20.dp)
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
            PressableButton(
                text = "2 игрока",
                onClick = { onIntent(UiIntent.SelectMode(GameMode.PVP)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.MODE_PVP),
                containerColor = AccentYellow,
                contentColor = BgDark
            )
            Spacer(modifier = Modifier.height(12.dp))
            PressableButton(
                text = "Против ИИ",
                onClick = { onIntent(UiIntent.SelectMode(GameMode.PVE)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.MODE_PVE),
                containerColor = AccentBlue,
                contentColor = BgDark
            )
        }
    }
}

@Composable
private fun DifficultySelection(onIntent: (UiIntent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.DIFFICULTY_SELECTION),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(20.dp)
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
            DifficultyButton("Лёгкий", UiTags.DIFF_EASY, Color(0xFF81C784)) {
                onIntent(UiIntent.SelectDifficulty(Difficulty.EASY))
            }
            Spacer(modifier = Modifier.height(12.dp))
            DifficultyButton("Средний", UiTags.DIFF_MEDIUM, Color(0xFFFFB74D)) {
                onIntent(UiIntent.SelectDifficulty(Difficulty.MEDIUM))
            }
            Spacer(modifier = Modifier.height(12.dp))
            DifficultyButton("Непобедимый", UiTags.DIFF_UNBEATABLE, Color(0xFFE57373)) {
                onIntent(UiIntent.SelectDifficulty(Difficulty.UNBEATABLE))
            }
            Spacer(modifier = Modifier.height(16.dp))
            BackButton(onClick = { onIntent(UiIntent.BackToModeSelection) })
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
    PressableButton(
        text = text,
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(tag),
        containerColor = color,
        contentColor = BgDark
    )
}

@Composable
private fun SideSelection(onIntent: (UiIntent) -> Unit) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.SIDE_SELECTION),
        colors = CardDefaults.cardColors(containerColor = CardDark),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier.padding(20.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            Text(
                text = "Выберите сторону",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.SemiBold
            )
            Spacer(modifier = Modifier.height(20.dp))
            PressableButton(
                text = "Играть за X (Первый ход)",
                onClick = { onIntent(UiIntent.SelectSide(Player.X)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.PVE_SIDE_X),
                containerColor = AccentYellow,
                contentColor = BgDark
            )
            Spacer(modifier = Modifier.height(12.dp))
            PressableButton(
                text = "Играть за O (Ход бота)",
                onClick = { onIntent(UiIntent.SelectSide(Player.O)) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.PVE_SIDE_O),
                containerColor = AccentBlue,
                contentColor = BgDark
            )
            Spacer(modifier = Modifier.height(16.dp))
            BackButton(onClick = { onIntent(UiIntent.BackToModeSelection) })
        }
    }
}

@Composable
private fun BackButton(onClick: () -> Unit) {
    PressableOutlinedButton(
        text = "← Назад",
        onClick = onClick,
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(UiTags.BTN_BACK),
        color = SecondaryText
    )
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
            color = SecondaryText,
            fontSize = 16.sp
        )
        Spacer(modifier = Modifier.height(8.dp))
    }

    Text(
        text = state.statusText,
        modifier = Modifier
            .testTag(UiTags.STATUS_TEXT)
            .semantics { liveRegion = LiveRegionMode.Polite },
        color = Color.White,
        fontSize = 24.sp,
        fontWeight = FontWeight.SemiBold,
        textAlign = TextAlign.Center
    )

    if (state.isBotThinking) {
        Spacer(modifier = Modifier.height(8.dp))
        LinearProgressIndicator(
            modifier = Modifier
                .fillMaxWidth(0.6f)
                .height(4.dp)
                .clip(RoundedCornerShape(2.dp))
                .testTag(UiTags.BOT_THINKING_INDICATOR),
            color = AccentBlue,
            trackColor = Color(0xFF2C3E50)
        )
    } else {
        Spacer(modifier = Modifier.height(12.dp))
    }

    Spacer(modifier = Modifier.height(12.dp))

    BoardGrid(
        board = state.board,
        winningLine = state.winningLine,
        isLocked = state.isBoardLocked || !state.isGameActive || state.status is GameStatus.Win || state.status is GameStatus.Draw,
        onCellClick = { onIntent(UiIntent.CellClicked(it)) }
    )

    Spacer(modifier = Modifier.height(24.dp))

    if (state.isGameOver) {
        PressableButton(
            text = "Сыграть ещё",
            onClick = { onIntent(UiIntent.Rematch) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(UiTags.BTN_REMATCH),
            containerColor = AccentYellow,
            contentColor = BgDark
        )
        Spacer(modifier = Modifier.height(12.dp))
        PressableOutlinedButton(
            text = "В меню",
            onClick = { onIntent(UiIntent.BackToMenu) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(UiTags.BTN_MENU),
            color = AccentYellow
        )
    } else {
        PressableOutlinedButton(
            text = "Новая игра",
            onClick = { onIntent(UiIntent.NewGame) },
            modifier = Modifier
                .fillMaxWidth()
                .heightIn(min = 48.dp)
                .testTag(UiTags.BTN_NEW_GAME),
            color = AccentYellow
        )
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
                            row = row,
                            col = col,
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
    row: Int,
    col: Int,
    cellState: CellState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed && enabled) 0.96f else 1f, label = "cell_scale")
    val symbolColor = when (cellState) {
        CellState.X -> AccentYellow
        CellState.O -> AccentBlue
        CellState.EMPTY -> Color.Transparent
    }
    val stateLabel = when (cellState) {
        CellState.EMPTY -> "пусто"
        CellState.X -> "X"
        CellState.O -> "O"
    }

    Box(
        modifier = modifier
            .testTag(UiTags.CELL_PREFIX + index)
            .semantics { contentDescription = "Ряд ${row + 1}, колонка ${col + 1}, $stateLabel" }
            .padding(4.dp)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
            }
            .clip(RoundedCornerShape(12.dp))
            .background(CellDark)
            .border(2.dp, BorderLight, RoundedCornerShape(12.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                enabled = enabled,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onClick()
                }
            ),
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
    Canvas(modifier = Modifier.fillMaxSize()) {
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
            color = WinRed,
            start = start,
            end = end,
            strokeWidth = 12f,
            cap = StrokeCap.Round
        )
    }
}

@Composable
private fun PressableButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    containerColor: Color,
    contentColor: Color
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "btn_scale")
    Button(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        },
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
private fun PressableOutlinedButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    color: Color
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "obtn_scale")
    OutlinedButton(
        onClick = {
            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
            onClick()
        },
        modifier = modifier.graphicsLayer { scaleX = scale; scaleY = scale },
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}
