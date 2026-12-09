package com.example.game.ui

import android.view.HapticFeedbackConstants
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.animation.core.animateFloatAsState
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
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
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
import com.example.game.domain.model.LevelInfo
import com.example.game.domain.model.LevelType
import com.example.game.domain.model.Player
import com.example.game.presentation.CampaignUiState
import com.example.game.presentation.CampaignViewModel
import com.example.game.presentation.UiIntent
import com.example.game.presentation.GameScreen

private val BgDark = Color(0xFF101820)
private val CardDark = Color(0xFF1C2733)
private val CellDark = Color(0xFF243447)
private val AccentYellow = Color(0xFFFEE715)
private val AccentBlue = Color(0xFF4FC3F7)
private val WinRed = Color(0xFFFF5252)
private val SecondaryText = Color(0xFFCFD8DC)
private val BorderLight = Color(0xFF90A4AE)

@Composable
fun CampaignScreen(
    viewModel: CampaignViewModel = viewModel()
) {
    val state by viewModel.uiState.collectAsStateWithLifecycle()
    CampaignContent(
        state = state,
        onIntent = viewModel::onIntent
    )
}

@Composable
fun CampaignContent(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    Surface(
        modifier = Modifier.fillMaxSize(),
        color = BgDark
    ) {
        when (state.currentScreen) {
            GameScreen.CampaignMap -> CampaignMapScreen(state, onIntent)
            GameScreen.ModeSelection -> ModeSelection(onIntent = onIntent)
            GameScreen.DifficultySelection -> DifficultySelection(onIntent = onIntent)
            GameScreen.SideSelection -> SideSelection(onIntent = onIntent)
            GameScreen.GameBoard -> GameBoardSection(state = state, onIntent = onIntent)
        }
    }
}

@Composable
fun CampaignMapScreen(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    Box(modifier = Modifier.fillMaxSize()) {
        // Background
        Image(
            painter = painterResource(id = com.example.game.R.drawable.bg_saga_map),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        
        // HUD
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // Hearts and progress
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.SpaceBetween,
                verticalAlignment = Alignment.CenterVertically
            ) {
                Row(
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = com.example.game.R.drawable.heart),
                        contentDescription = "Сердце",
                        modifier = Modifier.size(24.dp)
                    )
                    Text(
                        text = state.heartsCount,
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold,
                        modifier = Modifier.testTag(UiTags.HEARTS_COUNT)
                    )
                }
                Text(
                    text = state.levelsProgress,
                    color = SecondaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(UiTags.LEVELS_PROGRESS)
                )
            }
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Level nodes
            CampaignLevelNodes(state, onIntent)
            
            Spacer(modifier = Modifier.height(32.dp))
            
            // Play button
            PressableButton(
                text = "Играть",
                onClick = { onIntent(UiIntent.CampaignPlayCurrent) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 56.dp)
                    .testTag(UiTags.BTN_PLAY_CURRENT),
                enabled = state.campaignState.canPlayCurrent,
                containerColor = AccentYellow,
                contentColor = BgDark
            )
        }
    }
}

@Composable
fun CampaignLevelNodes(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    Box(
        modifier = Modifier.fillMaxSize()
    ) {
        // Level 1 - Active
        CampaignLevelNode(
            levelNumber = 1,
            isActive = true,
            isCompleted = state.campaignState.completedLevels.contains(1),
            position = Pair(0.48f, 0.86f),
            onClick = { onIntent(UiIntent.CampaignLevelSelect(1)) },
            modifier = Modifier.testTag(UiTags.LEVEL_NODE_1)
        )
        
        // Level 2 - Active
        CampaignLevelNode(
            levelNumber = 2,
            isActive = true,
            isCompleted = state.campaignState.completedLevels.contains(2),
            position = Pair(0.38f, 0.75f),
            onClick = { onIntent(UiIntent.CampaignLevelSelect(2)) },
            modifier = Modifier.testTag(UiTags.LEVEL_NODE_2)
        )
        
        // Levels 3-7 - Locked
        for (i in 3..7) {
            CampaignLevelNode(
                levelNumber = i,
                isActive = i <= state.campaignState.maxCompleted,
                isCompleted = state.campaignState.completedLevels.contains(i),
                position = getLevelPosition(i),
                onClick = { if (i <= state.campaignState.maxCompleted) onIntent(UiIntent.CampaignLevelSelect(i)) },
                modifier = Modifier.testTag(UiTags.LEVEL_NODE_1.replace("1", i.toString()))
            )
        }
    }
}

@Composable
fun CampaignLevelNode(
    levelNumber: Int,
    isActive: Boolean,
    isCompleted: Boolean,
    position: Pair<Float, Float>,
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier
            .offset(
                x = (position.first * 300 - 24).dp,
                y = (position.second * 400 - 24).dp
            )
            .size(48.dp)
            .clickable(
                enabled = isActive,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        val iconRes = when {
            isCompleted -> com.example.game.R.drawable.check
            !isActive -> com.example.game.R.drawable.lock
            else -> com.example.game.R.drawable.house
        }
        
        Box(
            modifier = Modifier.size(32.dp),
            contentAlignment = Alignment.Center
        ) {
            Image(
                painter = painterResource(id = iconRes),
                contentDescription = when {
                    isCompleted -> "Уровень пройден"
                    !isActive -> "Уровень заблокирован"
                    else -> "Текущий уровень"
                },
                modifier = Modifier.size(24.dp)
            )
        }
    }
}

fun getLevelPosition(levelNumber: Int): Pair<Float, Float> {
    return when (levelNumber) {
        3 -> Pair(0.28f, 0.64f)
        4 -> Pair(0.18f, 0.53f)
        5 -> Pair(0.08f, 0.42f)
        6 -> Pair(0.12f, 0.31f)
        7 -> Pair(0.22f, 0.20f)
        else -> Pair(0f, 0f)
    }
}

@Composable
private fun ModeSelection(
    onIntent: (UiIntent) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Выберите режим игры",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(UiTags.MODE_SELECTION)
        )
    }
}

@Composable
private fun DifficultySelection(
    onIntent: (UiIntent) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Выберите сложность",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(UiTags.DIFFICULTY_SELECTION)
        )
    }
}

@Composable
private fun SideSelection(
    onIntent: (UiIntent) -> Unit
) {
    Column(
        modifier = Modifier.fillMaxSize(),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Center
    ) {
        Text(
            text = "Выберите сторону",
            color = Color.White,
            fontSize = 24.sp,
            fontWeight = FontWeight.Bold,
            modifier = Modifier.testTag(UiTags.SIDE_SELECTION)
        )
    }
}

@Composable
fun GameBoardSection(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    Column(
        modifier = Modifier
            .fillMaxSize()
            .padding(24.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
        verticalArrangement = Arrangement.Top
    ) {
        // Level info
        state.selectedLevel?.let { level ->
            Text(
                text = level.name,
                style = MaterialTheme.typography.headlineMedium,
                color = AccentYellow,
                fontWeight = FontWeight.Bold
            )
            Spacer(modifier = Modifier.height(8.dp))
        }
        
        // Status text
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

        // Game board
        BoardGrid(
            board = state.board,
            winningLine = (state.status as? GameStatus.Win)?.winningLine,
            isLocked = state.isBoardLocked || !state.isGameActive || state.isGameOver,
            onCellClick = { onIntent(UiIntent.CellClicked(it)) }
        )

        Spacer(modifier = Modifier.height(24.dp))

        // Action buttons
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
                text = "К карте",
                onClick = { onIntent(UiIntent.CampaignBackToMap) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.BTN_MENU),
                color = AccentYellow
            )
        } else {
            PressableOutlinedButton(
                text = "К карте",
                onClick = { onIntent(UiIntent.CampaignBackToMap) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.BTN_MENU),
                color = AccentYellow
            )
        }
    }
}

@Composable
fun BoardGrid(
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
fun BoardCell(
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
fun WinLineOverlay(winningLine: List<Int>) {
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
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
fun PressableButton(
    text: String,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    enabled: Boolean = true,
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
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .testTag(UiTags.BTN_PLAY_CURRENT),
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun PressableOutlinedButton(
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
        modifier = modifier
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .testTag("btn_back"),
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}