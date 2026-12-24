package io.github.figrov.tictactoe.ui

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
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.GameUiState
import io.github.figrov.tictactoe.presentation.GameViewModel
import io.github.figrov.tictactoe.presentation.UiIntent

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
            BackButton(onClick = { onIntent(UiIntent.BackToMenu) })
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
            BackButton(onClick = { onIntent(UiIntent.BackToMenu) })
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
            .testTag(UiTags.BTN_BACK), // FEAT-06-FIX (AC-G6): константа из единого справочника вместо литерала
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
        onCellClick = { onIntent(UiIntent.CellClicked(it)) },
        // FEAT-06-FIX (AC-F1): размер задаёт вызывающая сторона явным modifier
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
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




