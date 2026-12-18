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
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.tween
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
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.draw.shadow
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
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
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
        
        // HUD Layer
        Column(
            modifier = Modifier
                .align(Alignment.TopCenter)
                .statusBarsPadding()
                .padding(16.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            Card(
                modifier = Modifier.fillMaxWidth(),
                colors = CardDefaults.cardColors(containerColor = Color(0xCC101820)),
                shape = RoundedCornerShape(16.dp)
            ) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(16.dp),
                    horizontalArrangement = Arrangement.spacedBy(16.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    Row(
                        verticalAlignment = Alignment.CenterVertically,
                        horizontalArrangement = Arrangement.spacedBy(8.dp)
                    ) {
                        Image(
                            painter = painterResource(id = com.example.game.R.drawable.heart),
                            contentDescription = "Жизни",
                            modifier = Modifier.size(24.dp)
                        )
                        Text(
                            text = state.heartsCount,
                            color = Color.White,
                            fontSize = 20.sp,
                            fontWeight = FontWeight.Bold,
                            modifier = Modifier.testTag(UiTags.HEARTS_COUNT)
                        )
                        val livesBadge = state.livesLostBadge
                        if (livesBadge != null) {
                            Text(
                                text = livesBadge,
                                color = WinRed,
                                fontSize = 14.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag(UiTags.LIVES_LOST_BADGE)
                            )
                        }
                    }
                    Spacer(modifier = Modifier.weight(1f))
                    Text(
                        text = state.levelsProgress,
                        color = SecondaryText,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.SemiBold,
                        modifier = Modifier.testTag(UiTags.LEVELS_PROGRESS)
                    )
                }
            }
        }
        
        // Level nodes layer
        CampaignLevelNodes(state, onIntent)
        
        // Play button layer / Game over overlay
        if (state.campaignState.lives <= 0) {
            // AC-06: экран «Жизни закончились!»
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .fillMaxWidth()
            ) {
                Card(
                    modifier = Modifier.fillMaxWidth(),
                    colors = CardDefaults.cardColors(containerColor = WinRed.copy(alpha = 0.9f)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Column(
                        modifier = Modifier.padding(24.dp),
                        horizontalAlignment = Alignment.CenterHorizontally
                    ) {
                        Text(
                            text = "Жизни закончились!",
                            color = Color.White,
                            fontSize = 22.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        PressableButton(
                            text = "Начать заново",
                            onClick = { onIntent(UiIntent.ResetCampaign) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp),
                            containerColor = AccentYellow,
                            contentColor = BgDark
                        )
                    }
                }
            }
        } else {
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .fillMaxWidth()
            ) {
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
}

@Composable
fun CampaignLevelNodes(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    val campaign = state.campaignState
    fun isCurrent(level: Int): Boolean =
        !campaign.completedLevels.contains(level) &&
            level == campaign.currentLevel &&
            campaign.lives > 0

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        val positions = listOf(
            Triple(1, 0.45f, 0.82f),
            Triple(2, 0.33f, 0.67f),
            Triple(3, 0.49f, 0.54f),
            Triple(4, 0.63f, 0.42f),
            Triple(5, 0.48f, 0.34f),
            Triple(6, 0.76f, 0.31f),
            Triple(7, 0.68f, 0.25f)
        )
        val tags = listOf(
            UiTags.LEVEL_NODE_1, UiTags.LEVEL_NODE_2, UiTags.LEVEL_NODE_3,
            UiTags.LEVEL_NODE_4, UiTags.LEVEL_NODE_5, UiTags.LEVEL_NODE_6,
            UiTags.LEVEL_NODE_7
        )
        positions.forEachIndexed { idx, (number, px, py) ->
            CampaignLevelNode(
                levelNumber = number,
                isActive = isCurrent(number),
                isCompleted = campaign.completedLevels.contains(number),
                position = Pair(px, py),
                onClick = { if (isCurrent(number)) onIntent(UiIntent.CampaignLevelSelect(number)) },
                modifier = Modifier
                    .offset(
                        x = (maxWidth * px - 28.dp),
                        y = (maxHeight * py - 28.dp)
                    )
                    .testTag(tags[idx])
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
    BoxWithConstraints(
        modifier = modifier
            .size(56.dp)
            .clickable(
                enabled = isActive,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Background circle with border
        Box(
            modifier = Modifier
                .size(56.dp)
                .background(
                    color = when {
                        isCompleted -> Color(0xFF4FC3F7) // Blue for completed
                        isActive -> Color(0xFFFEE715) // Yellow for available
                        else -> Color(0xFF37474F) // Dark gray for locked
                    },
                    shape = RoundedCornerShape(50)
                )
                .border(
                    width = 3.dp,
                    color = Color.White,
                    shape = RoundedCornerShape(50)
                ),
            contentAlignment = Alignment.Center
        ) {
            when {
                isCompleted -> {
                    // Checkmark for completed levels
                    Image(
                        painter = painterResource(id = com.example.game.R.drawable.ic_saga_check),
                        contentDescription = "Уровень пройден",
                        modifier = Modifier.size(32.dp)
                    )
                }
                !isActive -> {
                    // Lock for locked levels
                    Image(
                        painter = painterResource(id = com.example.game.R.drawable.ic_saga_lock),
                        contentDescription = "Уровень заблокирован",
                        modifier = Modifier.size(24.dp)
                    )
                }
                else -> {
                    // Level number for available levels
                    Text(
                        text = levelNumber.toString(),
                        color = Color.Black,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
        }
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
    Box(modifier = Modifier.fillMaxSize()) {
        // AC-04: Фон с картой-сагой + тёмный оверлей вместо #101820
        Image(
            painter = painterResource(id = com.example.game.R.drawable.bg_saga_map),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Темный оверлей для контраста X/O и сетки
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0xA6101820))
        )
        
        // Main content column
        Column(
            modifier = Modifier
                .fillMaxSize()
                .padding(24.dp)
                .navigationBarsPadding(), // системная панель не перекрывает кнопку «К карте»
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Top
        ) {
            // HUD Layer
            Column(
                modifier = Modifier
                    .fillMaxWidth()
                    .statusBarsPadding()
                    .padding(bottom = 16.dp),
                horizontalAlignment = Alignment.CenterHorizontally,
                verticalArrangement = Arrangement.Top
            ) {
                Card(
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(UiTags.HUD_LIVES_CONTAINER),
                    colors = CardDefaults.cardColors(containerColor = Color(0xCC101820)),
                    shape = RoundedCornerShape(16.dp)
                ) {
                    Row(
                        modifier = Modifier
                            .fillMaxWidth()
                            .padding(16.dp),
                        horizontalArrangement = Arrangement.spacedBy(16.dp),
                        verticalAlignment = Alignment.CenterVertically
                    ) {
                        Row(
                            verticalAlignment = Alignment.CenterVertically,
                            horizontalArrangement = Arrangement.spacedBy(8.dp)
                        ) {
                            Image(
                                painter = painterResource(id = com.example.game.R.drawable.heart),
                                contentDescription = "Жизни",
                                modifier = Modifier.size(24.dp)
                            )
                            Text(
                                text = state.heartsCount,
                                color = Color.White,
                                fontSize = 20.sp,
                                fontWeight = FontWeight.Bold,
                                modifier = Modifier.testTag(UiTags.HEARTS_COUNT)
                            )
                            val livesBadge = state.livesLostBadge
                            if (livesBadge != null) {
                                Text(
                                    text = livesBadge,
                                    color = WinRed,
                                    fontSize = 14.sp,
                                    fontWeight = FontWeight.Bold,
                                    modifier = Modifier.testTag(UiTags.LIVES_LOST_BADGE)
                                )
                            }
                        }
                        Spacer(modifier = Modifier.weight(1f))
                        Text(
                            text = state.levelInfoText,
                            color = SecondaryText,
                            fontSize = 18.sp,
                            fontWeight = FontWeight.SemiBold,
                            maxLines = 1,
                            overflow = TextOverflow.Ellipsis,
                            modifier = Modifier.testTag(UiTags.HUD_LEVEL_INFO)
                        )
                    }
                }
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
        val boardSize = state.selectedLevel?.boardSize ?: 3
        BoardGrid(
            board = state.board,
            boardSize = boardSize,
            winningLine = (state.status as? GameStatus.Win)?.winningLine,
            isLocked = state.isBoardLocked || !state.isGameActive || state.isGameOver,
            onCellClick = { onIntent(UiIntent.CellClicked(it)) },
            vanishingOldestFigureIndex = state.vanishingOldestFigureIndex
        )

            Spacer(modifier = Modifier.height(24.dp))

            // Action buttons
            if (!state.isGameOver) {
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

        // Modal dialog overlay (AC-05 / AC-B1 FEAT-06: строгое центрирование диалогов)
        if (state.isGameOver) {
            val scrimInteraction = remember { MutableInteractionSource() }
            // Dark overlay: затемнение 0xB8000000 + строгое центрирование диалога (AC-B1)
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .background(Color(0xB8000000))
                    .clickable(
                        interactionSource = scrimInteraction,
                        indication = null,
                        enabled = true
                    ) {}, // реально блокируем клики под модалкой, без ripple
                contentAlignment = Alignment.Center
            ) {
                when (val status = state.status) {
                    is GameStatus.Win -> {
                        if (status.winner == state.playerSide) {
                            WinDialog(onIntent = onIntent)
                        } else {
                            LossDialog(
                                onIntent = onIntent,
                                canRematch = state.campaignState.lives > 0,
                                livesRemaining = state.campaignState.lives
                            )
                        }
                    }
                    is GameStatus.Draw -> {
                        DrawDialog(onIntent = onIntent)
                    }
                    else -> {
                        // Should not happen but fallback
                    }
                }
            }
        }
    }
}

@Composable
fun BoardGrid(
    board: List<CellState>,
    boardSize: Int = 3,
    winningLine: List<Int>?,
    isLocked: Boolean,
    onCellClick: (Int) -> Unit,
    vanishingOldestFigureIndex: Int? = null
) {
    Box(
        modifier = Modifier
            .fillMaxWidth()
            .aspectRatio(1f)
            .testTag(UiTags.BOARD)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            repeat(boardSize) { row ->
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    repeat(boardSize) { col ->
                        val index = row * boardSize + col
                        val cellPadding = when (boardSize) {
                            5 -> 6.dp
                            9 -> 2.dp
                            else -> 4.dp // 3x3
                        }
                        val cellRadius = when (boardSize) {
                            5 -> 8.dp
                            9 -> 4.dp
                            else -> 12.dp // 3x3
                        }
                        BoardCell(
                            index = index,
                            row = row,
                            col = col,
                            boardSize = boardSize,
                            cellState = board.getOrElse(index) { CellState.EMPTY },
                            enabled = !isLocked && index < board.size && board[index] == CellState.EMPTY,
                            onClick = { onCellClick(index) },
                            modifier = Modifier.weight(1f).fillMaxSize(),
                            padding = cellPadding,
                            radius = cellRadius,
                            isVanishingCandidate = (index == vanishingOldestFigureIndex)
                        )
                    }
                }
            }
        }

        if (winningLine != null) {
            WinLineOverlay(winningLine = winningLine, boardSize = boardSize)
        }
    }
}

@Composable
fun BoardCell(
    index: Int,
    row: Int,
    col: Int,
    boardSize: Int = 3,
    cellState: CellState,
    enabled: Boolean,
    onClick: () -> Unit,
    modifier: Modifier = Modifier,
    padding: Dp = 4.dp,
    radius: Dp = 12.dp,
    isVanishingCandidate: Boolean = false
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed && enabled) 0.96f else 1f, label = "cell_scale")
    
    // AC-04: Пульсация старейшей фигуры (опции от 0.4 до 1.0 opacity)
    val alpha by if (isVanishingCandidate && cellState != CellState.EMPTY) {
        androidx.compose.animation.core.animateFloatAsState(
            targetValue = 0.6f,
            animationSpec = infiniteRepeatable(
                animation = tween(800),
                repeatMode = androidx.compose.animation.core.RepeatMode.Reverse
            ),
            label = "vanish_alpha"
        )
    } else androidx.compose.animation.core.animateFloatAsState(1f, label = "static_alpha")
    
    val symbolColor = when (cellState) {
        CellState.X -> AccentYellow
        CellState.O -> AccentBlue
        CellState.EMPTY -> Color.Transparent
    }
    // AC-07: адаптивный шрифт для разных размеров поля
    val fontSize = when (boardSize) {
        5 -> 28.sp
        9 -> 16.sp
        else -> 48.sp // 3x3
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
            .padding(padding)
            .graphicsLayer {
                scaleX = scale
                scaleY = scale
                this.alpha = alpha
            }
            .clip(RoundedCornerShape(radius))
            .background(if (isVanishingCandidate && cellState != CellState.EMPTY) CellDark.copy(alpha = 0.7f) else CellDark)
            .border(
                2.dp, 
                if (isVanishingCandidate) WinRed.copy(alpha = 0.6f) else BorderLight, 
                RoundedCornerShape(radius)
            )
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
                fontSize = fontSize,
                fontWeight = FontWeight.ExtraBold
            )
        }
    }
}

@Composable
fun WinLineOverlay(winningLine: List<Int>, boardSize: Int = 3) {
    androidx.compose.foundation.Canvas(modifier = Modifier.fillMaxSize()) {
        if (winningLine.size < 2) return@Canvas
        val cellW = size.width / boardSize
        val cellH = size.height / boardSize
        fun center(index: Int): Offset {
            val r = index / boardSize
            val c = index % boardSize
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
            .graphicsLayer { scaleX = scale; scaleY = scale },
        enabled = enabled,
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(text, fontWeight = FontWeight.Bold)
    }
}

@Composable
fun WinDialog(
    onIntent: (UiIntent) -> Unit
) {
    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(24.dp)
            .testTag(UiTags.DIALOG_WIN),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC1E88E5)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(min = 280.dp, max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Победа! Уровень пройден! (+1 ❤️)",
                color = Color.White,
                fontSize = 22.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )

            PressableButton(
                text = "На карту",
                onClick = { onIntent(UiIntent.CampaignBackToMap) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.BTN_TO_MAP), // AC-B2: константа вместо литерала
                containerColor = Color(0xFF4CAF50),
                contentColor = Color.White
            )
        }
    }
}

@Composable
fun LossDialog(
    onIntent: (UiIntent) -> Unit,
    canRematch: Boolean,
    livesRemaining: Int = 0
) {
    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(24.dp)
            .testTag(UiTags.DIALOG_LOSS),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFEF5350)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(min = 280.dp, max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Поражение! Потеряна 1 жизнь (-1 ❤️)\nОсталось жизней: $livesRemaining",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                if (canRematch) {
                    PressableButton(
                        text = "Заново",
                        onClick = { onIntent(UiIntent.Rematch) },
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp),
                        containerColor = AccentYellow,
                        contentColor = BgDark
                    )
                } else {
                    // Placeholder for disabled button
                    Box(
                        modifier = Modifier
                            .weight(1f)
                            .heightIn(min = 48.dp)
                            .background(
                                color = Color.Gray.copy(alpha = 0.5f),
                                shape = RoundedCornerShape(14.dp)
                            )
                    )
                }
                
                PressableButton(
                    text = "На карту",
                    onClick = { onIntent(UiIntent.CampaignBackToMap) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_TO_MAP), // AC-B2
                    containerColor = Color(0xFF757575),
                    contentColor = Color.White
                )
            }
        }
    }
}

@Composable
fun DrawDialog(
    onIntent: (UiIntent) -> Unit
) {
    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(24.dp)
            .testTag(UiTags.DIALOG_DRAW),
        colors = CardDefaults.cardColors(containerColor = Color(0xFFFFA726)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                .padding(24.dp)
                .widthIn(min = 280.dp, max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            Text(
                text = "Ничья! Не получилось заработать жизнь (+0 ❤️)",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center,
                modifier = Modifier.padding(bottom = 24.dp)
            )
            
            Row(
                horizontalArrangement = Arrangement.spacedBy(12.dp),
                modifier = Modifier.fillMaxWidth()
            ) {
                PressableButton(
                    text = "Заново",
                    onClick = { onIntent(UiIntent.Rematch) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp),
                    containerColor = AccentYellow,
                    contentColor = BgDark
                )
                
                PressableButton(
                    text = "На карту",
                    onClick = { onIntent(UiIntent.CampaignBackToMap) },
                    modifier = Modifier
                        .weight(1f)
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_TO_MAP), // AC-B2
                    containerColor = Color(0xFF757575),
                    contentColor = Color.White
                )
            }
        }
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
            .testTag(UiTags.BTN_BACK), // AC-B2: константа из единого справочника тегов
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}