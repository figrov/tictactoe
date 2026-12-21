package com.example.game.ui

import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.RepeatMode
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.BorderStroke
import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.clickable
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.PathEffect
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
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
import kotlinx.coroutines.delay
import kotlin.math.roundToInt

private val BgDark = Color(0xFF101820)
private val CardDark = Color(0xFF1C2733)
private val CellDark = Color(0xFF243447)
private val AccentYellow = Color(0xFFFEE715)
private val AccentBlue = Color(0xFF4FC3F7)
private val WinRed = Color(0xFFFF5252)
private val SecondaryText = Color(0xFFCFD8DC)
private val BorderLight = Color(0xFF90A4AE)

// FEAT-06-FIX (AC-F5): внешние отступы 24.dp → 8.dp на больших полях (9×9 и больше)
private const val LARGE_BOARD_SIDE = 9

// FEAT-07 (AC-G3): панорамирование drag-жестом для полей 11×11 и больше
private const val PAN_MIN_SIDE = 11

// FEAT-07 (AC-G3): минимальный размер ячейки при панорамировании — палец не промахивается
private val PAN_CELL_SIZE = 44.dp

// FEAT-08 (SPEC §5.2): шаг зума Гомоку по кнопкам «+»/«−»
private const val ZOOM_STEP_PERCENT = 25

// FEAT-08 (SPEC §4.3): палитра кубков
private val TrophyGold = Color(0xFFFFD700)
private val TrophyGoldShadow = Color(0xFFFFC107)
private val StatusGreen = Color(0xFF4CAF50)
private val StatusAmber = Color(0xFFFFA726)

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
        Box(modifier = Modifier.fillMaxSize()) {
            when (state.currentScreen) {
                GameScreen.CampaignMap -> CampaignMapScreen(state, onIntent)
                GameScreen.ModeSelection -> ModeSelection(onIntent = onIntent)
                GameScreen.DifficultySelection -> DifficultySelection(onIntent = onIntent)
                GameScreen.SideSelection -> SideSelection(onIntent = onIntent)
                GameScreen.GameBoard -> GameBoardSection(state = state, onIntent = onIntent)
            }
            // FEAT-08 (SPEC §4.1): модалка рейтинга поверх любого экрана (карта / финал L7)
            if (state.showRatingScreen) {
                RatingModalOverlay(state = state, onIntent = onIntent)
            }
        }
    }
}

@Composable
fun CampaignMapScreen(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp

    Box(modifier = Modifier.fillMaxSize()) {
        // FEAT-09 (SPEC §3.1): bg_saga_map — ContentScale.Crop и ВЕСЬ экран.
        // Чёрных полос больше нет ни в Portrait, ни в Landscape.
        Image(
            painter = painterResource(id = com.example.game.R.drawable.bg_saga_map),
            contentDescription = null,
            contentScale = ContentScale.Crop,
            modifier = Modifier.fillMaxSize()
        )
        // Декоративный тонировочный оверлей для контраста узлов — НЕ перехватывает клики
        Box(
            modifier = Modifier
                .fillMaxSize()
                .background(Color(0x33101820))
        )

        if (isLandscape) {
            // AC-06 (FEAT-08, SPEC §5.3): Landscape — карта в левой зоне, «Играть» в ПРАВОЙ колонке.
            // FEAT-09 (SPEC §3.1): узлы опущены на 56.dp — верхний HUD не перекрывает домик и L7.
            Row(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                verticalAlignment = Alignment.CenterVertically
            ) {
                BoxWithConstraints(
                    modifier = Modifier
                        .weight(1f)
                        .fillMaxHeight()
                        .padding(top = 56.dp),
                    contentAlignment = Alignment.Center
                ) {
                    CampaignLevelNodes(state, onIntent)
                }
                Column(
                    modifier = Modifier
                        .width(176.dp)
                        .padding(horizontal = 12.dp),
                    horizontalAlignment = Alignment.CenterHorizontally,
                    verticalArrangement = Arrangement.Center
                ) {
                    MapPlayContent(state = state, onIntent = onIntent)
                }
            }
        } else {
            // FEAT-09 (SPEC §3.1): Portrait — узлы долями ЭКРАНА (crop-фон заполняет всё),
            // координаты пересчитаны в безопасную центральную полосу видимости.
            BoxWithConstraints(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                CampaignLevelNodes(state, onIntent)
            }

            // Play button layer (Portrait — низ по центру)
            Box(
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 24.dp, vertical = 16.dp)
                    .fillMaxWidth()
            ) {
                MapPlayContent(state = state, onIntent = onIntent)
            }
        }

        // HUD Layer — FEAT-09 (SPEC §3.1): полупрозрачный фон (0xCC), не перекрывает домик/верхние узлы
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
                        .padding(horizontal = 16.dp, vertical = 8.dp),
                    horizontalArrangement = Arrangement.spacedBy(12.dp),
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
                    // FEAT-09 (SPEC §7.3): тумблер звука — зона нажатия ≥ 48.dp
                    SoundToggleHudButton(
                        soundEnabled = state.soundEnabled,
                        onClick = { onIntent(UiIntent.ToggleSound) }
                    )
                    // FEAT-08 (SPEC §4.1): кнопка «Рейтинг» — кубок 32dp + текущий счёт, тап ≥ 48dp
                    RatingHudButton(
                        totalScore = state.rating.totalScore,
                        onClick = { onIntent(UiIntent.ShowRating) }
                    )
                }
            }
        }
    }
}

/**
 * FEAT-09 (SPEC §7.3): кнопка вкл/выкл звука в HUD — контрастная подложка, ≥ 48.dp,
 * иконка динамика со звуком / с чёртом. Декоративных оверлеев не имеет — клики не блокирует.
 */
@Composable
private fun SoundToggleHudButton(
    soundEnabled: Boolean,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "sound_btn_scale")
    Box(
        modifier = Modifier
            .size(48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(
                if (soundEnabled) AccentBlue.copy(alpha = 0.18f)
                else Color(0x33455A64)
            )
            .border(
                1.dp,
                if (soundEnabled) AccentBlue.copy(alpha = 0.6f) else BorderLight.copy(alpha = 0.4f),
                RoundedCornerShape(12.dp)
            )
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onClick()
                }
            )
            .semantics {
                contentDescription = if (soundEnabled) "Выключить звук" else "Включить звук"
            }
            .testTag(UiTags.BTN_SOUND_TOGGLE),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(
                id = if (soundEnabled) com.example.game.R.drawable.ic_sound_on
                else com.example.game.R.drawable.ic_sound_off
            ),
            contentDescription = null,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * FEAT-08: содержимое зоны «Играть» / «Жизни закончились» — в Portrait внизу по центру,
 * в Landscape (AC-06) в правой колонке карты.
 */
@Composable
private fun MapPlayContent(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    if (state.campaignState.lives <= 0) {
        // AC-06: экран «Жизни закончились!»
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
    } else {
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

/**
 * FEAT-08 (SPEC §4.1): кнопка «Рейтинг» в HUD карты-саги — золотой кубок 32dp + счёт.
 * Контрастная золотая подложка, зона нажатия ≥ 48.dp, scale-on-press 0.96.
 */
@Composable
private fun RatingHudButton(
    totalScore: Int,
    onClick: () -> Unit
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "rating_btn_scale")
    Row(
        modifier = Modifier
            .heightIn(min = 48.dp)
            .clip(RoundedCornerShape(12.dp))
            .background(TrophyGold.copy(alpha = 0.16f))
            .border(1.dp, TrophyGold.copy(alpha = 0.55f), RoundedCornerShape(12.dp))
            .graphicsLayer { scaleX = scale; scaleY = scale }
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onClick()
                }
            )
            .semantics { contentDescription = "Открыть рейтинг кампании" }
            .testTag(UiTags.BTN_RATING)
            .padding(horizontal = 10.dp, vertical = 6.dp),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(6.dp)
    ) {
        Image(
            painter = painterResource(id = com.example.game.R.drawable.ic_trophy_gold),
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
        Text(
            text = totalScore.toString(),
            color = TrophyGold,
            fontSize = 16.sp,
            fontWeight = FontWeight.Bold
        )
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
        // FEAT-09 (SPEC §3.1): координаты пересчитаны под ContentScale.Crop — все узлы в безопасной
        // центральной полосе видимости (x ∈ [0.27..0.73]), плавная S-тропа снизу вверх.
        // Узлы 6 (0.33, 0.28) и 7 (0.55, 0.19) разнесены — больше не слипаются.
        val positions = listOf(
            Triple(1, 0.50f, 0.78f),
            Triple(2, 0.36f, 0.66f),
            Triple(3, 0.52f, 0.55f),
            Triple(4, 0.63f, 0.45f),
            Triple(5, 0.47f, 0.37f),
            Triple(6, 0.33f, 0.28f),
            Triple(7, 0.55f, 0.19f)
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
        // SPEC FEAT-07: звезда на финальной площадке L7 (0.68, 0.25) — золотая подсветка активного уровня.
        // Декоративный бейдж внутри кликабельного узла — клики по узлу не блокирует
        if (levelNumber == 7 && isActive) {
            Box(
                modifier = Modifier
                    .align(Alignment.TopEnd)
                    .offset(x = 12.dp, y = (-8).dp)
                    .background(BgDark, CircleShape)
                    .border(1.5.dp, AccentYellow, CircleShape)
                    .padding(horizontal = 4.dp, vertical = 2.dp)
            ) {
                Text(
                    text = "★",
                    color = AccentYellow,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.Bold
                )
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
    // FEAT-08 (SPEC §2.1): тик секундомера раз в секунду, пока партия идёт.
    // При открытии модалки результата (status больше не Playing) и при уходе на карту
    // корутина отменяется — время не копится (пауза живёт в ViewModel).
    LaunchedEffect(state.isGameActive, state.isGameOver) {
        while (state.isGameActive && !state.isGameOver) {
            delay(1000)
            onIntent(UiIntent.TimerTick)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        // AC-04: Фон с картой-сагой + тёмный оверлей для контраста X/O и сетки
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

        val configuration = LocalConfiguration.current
        val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
        // AC-F5 (FEAT-06-FIX): внешние отступы 24.dp → 8.dp на больших полях (9×9+) —
        // максимальный физический размер ячеек под палец
        val outerPadding = if (state.boardSide >= LARGE_BOARD_SIDE) 8.dp else 24.dp
        val isLocked = state.isBoardLocked || !state.isGameActive || state.isGameOver
        val winningLine = (state.status as? GameStatus.Win)?.winningLine

        BoxWithConstraints(
            modifier = Modifier
                .fillMaxSize()
                .padding(outerPadding)
                .navigationBarsPadding(), // системная панель не перекрывает кнопку «К карте»
        ) {
            // AC-F1 (FEAT-06-FIX): размер квадратной доски = min(maxWidth, maxHeight − высота HUD/статуса/кнопок).
            // Высоты HUD и кнопок — фиксированные константы (карточка ~64dp, статус ~32dp, кнопка 48dp + отступы)
            val hudHeight = 76.dp
            val statusHeight = 44.dp
            val controlsHeight = 76.dp
            val reservedVertical = hudHeight + statusHeight + controlsHeight

            if (isLandscape) {
                // AC-F2 (FEAT-06-FIX): двухколоночный макет — слева квадратное поле на всю доступную
                // высоту, справа HUD, статус и кнопки управления. В Landscape всё помещается без обрезания
                val rightColumnMin = 168.dp
                // FEAT-08 (SPEC §5.3): резерв под строку состояния — левая колонка с доской
                // получает statusBarsPadding(), чтобы поле не налезало на системные элементы
                val boardSquare = (maxWidth - rightColumnMin)
                    .coerceAtMost(maxHeight - 48.dp)
                    .coerceAtLeast(120.dp)
                Row(
                    modifier = Modifier.fillMaxSize(),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(12.dp)
                ) {
                    Box(modifier = Modifier.statusBarsPadding()) {
                        GameBoardArea(
                            state = state,
                            boardSquare = boardSquare,
                            isLocked = isLocked,
                            winningLine = winningLine,
                            onIntent = onIntent
                        )
                    }
                    Column(
                        modifier = Modifier
                            .weight(1f)
                            .statusBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        GameHudCard(state, onIntent)
                        Spacer(modifier = Modifier.height(12.dp))
                        GameStatusBlock(state)
                        if (state.boardSide >= PAN_MIN_SIDE) {
                            Spacer(modifier = Modifier.height(8.dp))
                            GomokuZoomControls(state = state, boardSquare = boardSquare, onIntent = onIntent)
                        }
                        if (!state.isGameOver) {
                            Spacer(modifier = Modifier.height(16.dp))
                            ToMapButton(onIntent)
                        }
                    }
                }
            } else {
                // Portrait — вертикальный макет: HUD, статус, доска по центру остатка, кнопки
                val boardSquare = maxWidth.coerceAtMost(maxHeight - reservedVertical).coerceAtLeast(96.dp)
                Column(
                    modifier = Modifier.fillMaxSize(),
                    horizontalAlignment = Alignment.CenterHorizontally
                ) {
                    Column(
                        modifier = Modifier
                            .fillMaxWidth()
                            .statusBarsPadding()
                    ) {
                        GameHudCard(state, onIntent)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    GameStatusBlock(state)
                    Spacer(modifier = Modifier.height(12.dp))
                    Box(
                        modifier = Modifier.weight(1f),
                        contentAlignment = Alignment.Center
                    ) {
                        GameBoardArea(
                            state = state,
                            boardSquare = boardSquare,
                            isLocked = isLocked,
                            winningLine = winningLine,
                            onIntent = onIntent
                        )
                    }
                    if (state.boardSide >= PAN_MIN_SIDE) {
                        GomokuZoomControls(state = state, boardSquare = boardSquare, onIntent = onIntent)
                    }
                    Spacer(modifier = Modifier.height(8.dp))
                    if (!state.isGameOver) {
                        ToMapButton(onIntent)
                    }
                }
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
                            if (state.isFinalVictory) {
                                // FEAT-08 (SPEC §4.2): победа на L7 (7/7) — финальный экран с золотым кубком
                                FinalScreen(state = state, onIntent = onIntent)
                            } else {
                                WinDialog(onIntent = onIntent)
                            }
                        } else {
                            LossDialog(
                                onIntent = onIntent,
                                canRematch = state.campaignState.lives > 0,
                                livesRemaining = state.campaignState.lives,
                                // FEAT-08: сломанный деревянный кубок + текущий рейтинг + фраза Tier 1–2
                                totalScore = state.rating.totalScore,
                                quote = state.lossQuote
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
private fun GameHudCard(state: CampaignUiState, onIntent: (UiIntent) -> Unit) {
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
            // FEAT-09 (SPEC §7.3): тумблер звука в игровом HUD — ≥ 48.dp
            SoundToggleHudButton(
                soundEnabled = state.soundEnabled,
                onClick = { onIntent(UiIntent.ToggleSound) }
            )
        }
    }
}

@Composable
private fun GameStatusBlock(state: CampaignUiState) {
    Column(
        modifier = Modifier.fillMaxWidth(),
        horizontalAlignment = Alignment.CenterHorizontally
    ) {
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
            // anti-ui-slop: явный индикатор ожидания вместо молчаливой блокировки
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
        }
        // FEAT-08 (SPEC §2.1): секундомер чистого времени уровня + (§5.1) счётчик фигур
        Spacer(modifier = Modifier.height(6.dp))
        Row(
            horizontalArrangement = Arrangement.spacedBy(16.dp),
            verticalAlignment = Alignment.CenterVertically
        ) {
            Text(
                text = "Время: ${state.timerText}",
                color = SecondaryText,
                fontSize = 14.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (state.showFiguresCounter) {
                val limit = state.figuresLimit ?: 0
                Text(
                    text = "Фигур на поле: ${state.playerFiguresOnBoard} / $limit",
                    color = SecondaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(UiTags.FIGURES_COUNTER)
                )
            }
        }
        // FEAT-08 AC-04: предупреждение о скором исчезновении старейшей фигуры (лимит достигнут)
        if (state.showVanishingWarning) {
            Text(
                text = "Старейшая фигура исчезнет на следующем ходу",
                color = WinRed,
                fontSize = 13.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .padding(top = 4.dp)
                    .testTag(UiTags.VANISHING_INDICATOR)
            )
        }
    }
}

@Composable
private fun ToMapButton(onIntent: (UiIntent) -> Unit) {
    PressableOutlinedButton(
        text = "К карте",
        onClick = { onIntent(UiIntent.CampaignBackToMap) },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(UiTags.BTN_TO_MAP), // AC-G6 (FEAT-06-FIX): тег только через параметр, единая точка — UiTags.BTN_TO_MAP
        color = AccentYellow
    )
}

/**
 * FEAT-08 (SPEC §5.2, AC-05): управление панорамой/зумом Гомоку 11×11+.
 * Кнопки «−»/«+» (48dp) меняют масштаб в диапазоне 75..150% (кламп в ViewModel),
 * «Центр» наводит камеру на последний ход ([CampaignUiState.lastMoveIndex]).
 * Декоративный индикатор «Масштаб» — без перехвата кликов.
 */
@Composable
private fun GomokuZoomControls(
    state: CampaignUiState,
    boardSquare: Dp,
    onIntent: (UiIntent) -> Unit
) {
    val side = state.boardSide
    val contentSize = PAN_CELL_SIZE * side * (state.boardZoomPercent / 100f)
    val minPan = (boardSquare - contentSize).coerceAtMost(0.dp)

    Row(
        modifier = Modifier.testTag(UiTags.GOMOKU_ZOOM_CONTROLS),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // FEAT-09 (SPEC §5): «−»/«+» — крупные чёткие символы 24.sp Bold, contentPadding = 0
        // (текст не обрезается), зона нажатия 48.dp, тег BTN_ZOOM_OUT с докомфортным контрастом
        PressableButton(
            text = "−",
            onClick = { onIntent(UiIntent.BoardZoom(-ZOOM_STEP_PERCENT)) },
            modifier = Modifier
                .size(48.dp)
                .testTag(UiTags.BTN_ZOOM_OUT),
            containerColor = CardDark,
            contentColor = Color.White,
            contentPadding = PaddingValues(0.dp),
            fontSize = 24.sp
        )
        Text(
            text = "Масштаб: ${state.boardZoomPercent}%",
            modifier = Modifier.testTag(UiTags.BOARD_ZOOM_LEVEL),
            color = SecondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        PressableButton(
            text = "+",
            onClick = { onIntent(UiIntent.BoardZoom(ZOOM_STEP_PERCENT)) },
            modifier = Modifier
                .size(48.dp)
                .testTag(UiTags.BTN_ZOOM_IN),
            containerColor = CardDark,
            contentColor = Color.White,
            contentPadding = PaddingValues(0.dp),
            fontSize = 24.sp
        )
        Spacer(modifier = Modifier.width(4.dp))
        PressableOutlinedButton(
            text = "Центр",
            onClick = {
                val lastMove = state.lastMoveIndex
                if (lastMove != null && lastMove in state.board.indices) {
                    // Камера к последнему ходу: центр клетки в viewport
                    val cell = contentSize / side
                    val cellCenterX = cell * ((lastMove % side) + 0.5f)
                    val cellCenterY = cell * ((lastMove / side) + 0.5f)
                    val targetX = (boardSquare / 2 - cellCenterX).coerceIn(minPan, 0.dp)
                    val targetY = (boardSquare / 2 - cellCenterY).coerceIn(minPan, 0.dp)
                    onIntent(UiIntent.BoardPan(targetX.value.roundToInt(), targetY.value.roundToInt()))
                } else {
                    // Ходов ещё не было — центрируем всё поле
                    val targetX = ((boardSquare - contentSize) / 2).coerceIn(minPan, 0.dp)
                    val targetY = ((boardSquare - contentSize) / 2).coerceIn(minPan, 0.dp)
                    onIntent(UiIntent.BoardPan(targetX.value.roundToInt(), targetY.value.roundToInt()))
                }
            },
            modifier = Modifier
                .heightIn(min = 48.dp)
                .testTag(UiTags.GOMOKU_CENTER_BTN),
            color = AccentBlue
        )
    }
}

@Composable
private fun GameBoardArea(
    state: CampaignUiState,
    boardSquare: Dp,
    isLocked: Boolean,
    winningLine: List<Int>?,
    onIntent: (UiIntent) -> Unit
) {
    val side = state.boardSide
    if (side < PAN_MIN_SIDE) {
        BoardGrid(
            board = state.board,
            boardSize = side,
            winningLine = winningLine,
            isLocked = isLocked,
            onCellClick = { onIntent(UiIntent.CellClicked(it)) },
            vanishingOldestFigureIndex = state.vanishingOldestFigureIndex,
            vanishFlashCellIndex = state.vanishFlashCellIndex,
            modifier = Modifier.size(boardSquare)
        )
        return
    }

    // AC-G3 (FEAT-07) + FEAT-08 (AC-05): панорамирование и зум для 11×11/15×15 —
    // фиксированные ячейки ≥44.dp при 100%, масштаб 75..150%, вид сдвигается 2D-drag-жестом.
    // Тап и drag не конфликтуют: detectDragGestures стартует только после touch-slop (~8dp),
    // а clickable ячеек отменяется, когда жест стал перетаскиванием
    val zoomFactor = state.boardZoomPercent / 100f
    val contentSize = PAN_CELL_SIZE * side * zoomFactor
    val latestState = rememberUpdatedState(state)
    val density = LocalDensity.current
    Box(
        modifier = Modifier
            .size(boardSquare)
            .clip(RoundedCornerShape(8.dp))
            .testTag(UiTags.GOMOKU_PAN_CONTAINER)
            .pointerInput(side, state.boardZoomPercent) {
                detectDragGestures { change, dragAmount ->
                    change.consume()
                    val current = latestState.value
                    val minPan = (boardSquare - contentSize).coerceAtMost(0.dp)
                    val dx = with(density) { dragAmount.x.toDp() }
                    val dy = with(density) { dragAmount.y.toDp() }
                    val newX = (current.boardPanX.dp + dx).coerceIn(minPan, 0.dp)
                    val newY = (current.boardPanY.dp + dy).coerceIn(minPan, 0.dp)
                    onIntent(UiIntent.BoardPan(newX.value.roundToInt(), newY.value.roundToInt()))
                }
            }
    ) {
        // При зуме < 100% контент меньше вьюпорта — центрируем, иначе якорим в левый верхний угол
        val contentFitsViewport = contentSize <= boardSquare
        val offsetX = if (contentFitsViewport) (boardSquare - contentSize) / 2 else state.boardPanX.dp
        val offsetY = if (contentFitsViewport) (boardSquare - contentSize) / 2 else state.boardPanY.dp
        Box(
            modifier = Modifier.offset(
                x = offsetX,
                y = offsetY
            )
        ) {
            BoardGrid(
                board = state.board,
                boardSize = side,
                winningLine = winningLine,
                isLocked = isLocked,
                onCellClick = { onIntent(UiIntent.CellClicked(it)) },
                vanishingOldestFigureIndex = state.vanishingOldestFigureIndex,
                vanishFlashCellIndex = state.vanishFlashCellIndex,
                modifier = Modifier.size(contentSize)
            )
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
    vanishingOldestFigureIndex: Int? = null,
    // AC-F5 (FEAT-06-FIX): клетка-вспышка, с которой только что исчезла фигура
    vanishFlashCellIndex: Int? = null,
    // AC-F1 (FEAT-06-FIX): явный размер от вызывающей стороны (BoxWithConstraints),
    // вместо привязки доски только к fillMaxWidth()
    modifier: Modifier = Modifier
) {
    Box(
        modifier = modifier.testTag(UiTags.BOARD)
    ) {
        Column(modifier = Modifier.fillMaxSize()) {
            repeat(boardSize) { row ->
                Row(modifier = Modifier.weight(1f).fillMaxWidth()) {
                    repeat(boardSize) { col ->
                        val index = row * boardSize + col
                        val cellPadding = when (boardSize) {
                            5 -> 6.dp
                            9 -> 2.dp
                            11 -> 2.dp
                            15 -> 1.dp
                            else -> 4.dp // 3x3
                        }
                        val cellRadius = when (boardSize) {
                            5 -> 8.dp
                            9 -> 4.dp
                            11 -> 4.dp
                            15 -> 3.dp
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
                            isVanishingCandidate = (index == vanishingOldestFigureIndex),
                            isVanishFlash = (index == vanishFlashCellIndex)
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
    isVanishingCandidate: Boolean = false,
    // AC-F5 (FEAT-06-FIX): клетка, с которой только что исчезла фигура (fade-out 300 мс)
    isVanishFlash: Boolean = false
) {
    val view = LocalView.current
    val density = LocalDensity.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed && enabled) 0.96f else 1f, label = "cell_scale")

    val hasFigure = cellState != CellState.EMPTY
    val isPulsing = isVanishingCandidate && hasFigure

    // AC-F4 (FEAT-06-FIX): rememberInfiniteTransition вместо animateFloatAsState —
    // пульсация alpha 0.35f→1.0f гарантированно работает при старте партии и после поворота
    // (infinite transition пересоздаётся при recompose). Транзишен создаётся ТОЛЬКО у пульсирующей
    // клетки — на доске 15×15 не плодим зомби-анимации в 225 ячейках
    val alpha = if (isPulsing) {
        val infiniteTransition = rememberInfiniteTransition(label = "vanish_pulse")
        val animated by infiniteTransition.animateFloat(
            initialValue = 0.35f,
            targetValue = 1.0f,
            animationSpec = infiniteRepeatable(tween(700), RepeatMode.Reverse),
            label = "vanish_pulse_alpha"
        )
        animated
    } else {
        1f
    }

    // AC-F5: fade-out вспышка — первый кадр 1.0 (Paparazzi-friendly), затухание к 0 за 300 мс
    val flashAnim = remember(isVanishFlash) { Animatable(if (isVanishFlash) 1f else 0f) }
    LaunchedEffect(isVanishFlash) {
        if (isVanishFlash) {
            flashAnim.snapTo(1f)
            flashAnim.animateTo(0f, animationSpec = tween(300))
        }
    }

    val symbolColor = when (cellState) {
        CellState.X -> AccentYellow
        CellState.O -> AccentBlue
        CellState.EMPTY -> Color.Transparent
    }
    // AC-07/FEAT-07: адаптивный шрифт для размеров поля 3×3…15×15
    val fontSize = when (boardSize) {
        5 -> 28.sp
        9 -> 16.sp
        11 -> 14.sp
        15 -> 12.sp
        else -> 48.sp // 3x3
    }
    val stateLabel = when (cellState) {
        CellState.EMPTY -> "пусто"
        CellState.X -> "X"
        CellState.O -> "O"
    }
    val radiusPx = with(density) { radius.toPx() }
    val strokePx = with(density) { 3.dp.toPx() }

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
            .background(CellDark)
            .border(
                2.dp,
                if (isPulsing) Color.Transparent else BorderLight,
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
        // AC-F4: красная ПУНКТИРНАЯ обводка #FF5252 — декоративный Canvas внутри кликабельного
        // Box, перехват кликов НЕ блокирует (anti-ui-slop)
        if (isPulsing) {
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRoundRect(
                    color = WinRed,
                    topLeft = Offset(strokePx / 2f, strokePx / 2f),
                    size = Size(size.width - strokePx, size.height - strokePx),
                    cornerRadius = CornerRadius(radiusPx),
                    style = Stroke(
                        width = strokePx,
                        pathEffect = PathEffect.dashPathEffect(floatArrayOf(12f, 8f), 0f)
                    )
                )
            }
        }
        // AC-F5: подсветка fade-out клетки исчезнувшей фигуры
        if (isVanishFlash && flashAnim.value > 0.01f) {
            Box(
                modifier = Modifier
                    .matchParentSize()
                    .background(
                        color = WinRed.copy(alpha = 0.45f * flashAnim.value),
                        shape = RoundedCornerShape(radius)
                    )
            )
        }
    }
}

@Composable
fun WinLineOverlay(winningLine: List<Int>, boardSize: Int = 3) {
    Canvas(modifier = Modifier.fillMaxSize()) {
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
    contentColor: Color,
    // FEAT-09 (SPEC §5): нулевой внутренний паддинг и крупный шрифт — символы «−»/«+»
    // зума Гомоку не обрезаются. Дефолт Unspecified сохраняет прежнее поведение всех кнопок.
    contentPadding: PaddingValues = ButtonDefaults.ContentPadding,
    fontSize: TextUnit = TextUnit.Unspecified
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
        contentPadding = contentPadding,
        colors = ButtonDefaults.buttonColors(containerColor = containerColor, contentColor = contentColor)
    ) {
        Text(text, fontWeight = FontWeight.Bold, fontSize = fontSize)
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
            // FEAT-09 (SPEC §4.1): чистый крупный заголовок — без скобок и технического мусора
            Text(
                text = "Победа!",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Уровень пройден",
                color = Color(0xFFE3F2FD),
                fontSize = 18.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            // FEAT-09 (SPEC §4.1): аккуратная плашка бонуса — сердце #FF5252 + «+1»
            Surface(
                modifier = Modifier
                    .testTag(UiTags.WIN_BONUS_PLATE),
                color = Color(0x33FFFFFF),
                shape = RoundedCornerShape(14.dp),
                border = BorderStroke(1.dp, Color(0x59FFFFFF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 18.dp, vertical = 10.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = com.example.game.R.drawable.heart),
                        contentDescription = "Бонусная жизнь",
                        colorFilter = ColorFilter.tint(WinRed),
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "+1",
                        color = WinRed,
                        fontSize = 22.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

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
    livesRemaining: Int = 0,
    // FEAT-08 (SPEC §4.2): текущий рейтинг + едкая фраза Tier 1–2 под иконкой поражения
    totalScore: Int = 0,
    quote: String? = null
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    // FEAT-09 (SPEC §4.2): Landscape — иконка 72.dp, компактные отступы,
    // кнопки «Заново»/«На карту» полностью в зоне видимости без скролла.
    val iconSize = if (isLandscape) 72.dp else 120.dp
    val contentPadding = if (isLandscape) 16.dp else 24.dp
    val spacerBase = if (isLandscape) 4.dp else 8.dp
    val campaignOver = livesRemaining <= 0

    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(24.dp)
            .testTag(UiTags.DIALOG_LOSS),
        // Тёмно-красный фон — контраст для иконки поражения и белого текста (ui-ux-pro-max)
        colors = CardDefaults.cardColors(containerColor = Color(0xFFB71C1C)),
        shape = RoundedCornerShape(20.dp)
    ) {
        Column(
            modifier = Modifier
                // Скролл только в Portrait: в Landscape контент компактен и помещается целиком
                .let { if (isLandscape) it else it.verticalScroll(rememberScrollState()) }
                .padding(contentPadding)
                .widthIn(min = 280.dp, max = 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
            if (campaignOver) {
                // FEAT-09 (SPEC §4.2): жизней нет — сломанный деревянный кубок + «Кампания провалена»
                Image(
                    painter = painterResource(id = com.example.game.R.drawable.ic_trophy_broken_wood),
                    contentDescription = "Сломанный деревянный кубок — кампания провалена",
                    modifier = Modifier
                        .size(iconSize)
                        .testTag(UiTags.TROPHY_BROKEN_WOOD)
                )
            } else {
                // FEAT-09 (SPEC §4.2): жизни остались — разбитое сердце
                Image(
                    painter = painterResource(id = com.example.game.R.drawable.ic_broken_heart),
                    contentDescription = "Разбитое сердце — потеряна жизнь",
                    modifier = Modifier
                        .size(iconSize)
                        .testTag(UiTags.IC_BROKEN_HEART)
                )
            }
            Spacer(modifier = Modifier.height(spacerBase))
            Text(
                text = if (campaignOver) {
                    "Кампания провалена"
                } else {
                    "Поражение! Потеряна 1 жизнь (-1 ❤️)\nОсталось жизней: $livesRemaining"
                },
                color = Color.White,
                fontSize = if (isLandscape) 18.sp else 20.sp,
                fontWeight = FontWeight.Bold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(spacerBase))
            Text(
                text = "Рейтинг: $totalScore",
                color = Color.White,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            if (quote != null) {
                Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 6.dp))
                Text(
                    text = quote,
                    color = Color(0xFFFFE0E0),
                    fontSize = 14.sp,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(if (isLandscape) 10.dp else 16.dp))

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

/**
 * FEAT-08 (SPEC §4.2): финальный торжественный экран при победе на L7 (7/7).
 * Золотой кубок 120dp с сиянием, итоговый рейтинг, процентиль, цитата Tier 6,
 * кнопки «Рейтинг» и «Начать новую кампанию». Сияние — декоративный Canvas,
 * клики по кнопкам не блокирует (anti-ui-slop).
 */
@Composable
fun FinalScreen(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(16.dp)
            .testTag(UiTags.FINAL_SCREEN),
        colors = CardDefaults.cardColors(containerColor = Color(0xF0101820)),
        shape = RoundedCornerShape(24.dp),
        border = BorderStroke(2.dp, TrophyGold.copy(alpha = 0.7f))
    ) {
        Column(
            modifier = Modifier
                .verticalScroll(rememberScrollState())
                .padding(28.dp)
                .widthIn(min = 300.dp, max = 380.dp),
            horizontalAlignment = Alignment.CenterHorizontally
        ) {
            // Сияние-ореол за кубком (статичный радиальный градиент — Paparazzi-friendly)
            Box(
                modifier = Modifier.size(160.dp),
                contentAlignment = Alignment.Center
            ) {
                Canvas(modifier = Modifier.matchParentSize()) {
                    drawCircle(
                        brush = Brush.radialGradient(
                            colors = listOf(
                                TrophyGold.copy(alpha = 0.45f),
                                TrophyGoldShadow.copy(alpha = 0.12f),
                                Color.Transparent
                            ),
                            center = Offset(size.width / 2f, size.height / 2f),
                            radius = size.minDimension / 2f
                        )
                    )
                }
                Image(
                    painter = painterResource(id = com.example.game.R.drawable.ic_trophy_gold),
                    contentDescription = "Золотой кубок — кампания пройдена",
                    modifier = Modifier
                        .size(120.dp)
                        .testTag(UiTags.TROPHY_GOLD)
                )
            }
            Spacer(modifier = Modifier.height(8.dp))
            Text(
                text = "Кампания пройдена!",
                color = TrophyGold,
                fontSize = 26.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center
            )
            Text(
                text = "Все 7 уровней покорены",
                color = SecondaryText,
                fontSize = 14.sp
            )
            Spacer(modifier = Modifier.height(12.dp))
            Text(
                text = "Итоговый рейтинг",
                color = SecondaryText,
                fontSize = 14.sp
            )
            Text(
                text = state.ratingScoreText,
                color = TrophyGold,
                fontSize = 40.sp,
                fontWeight = FontWeight.ExtraBold
            )
            Text(
                text = state.ratingPercentileText,
                color = AccentBlue,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold
            )
            val quote = state.finalQuote
            if (quote != null) {
                Spacer(modifier = Modifier.height(10.dp))
                Text(
                    text = quote,
                    color = Color.White,
                    fontSize = 14.sp,
                    fontStyle = FontStyle.Italic,
                    textAlign = TextAlign.Center
                )
            }
            Spacer(modifier = Modifier.height(16.dp))
            PressableButton(
                text = "Рейтинг",
                onClick = { onIntent(UiIntent.ShowRating) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.BTN_RATING),
                containerColor = TrophyGold,
                contentColor = BgDark
            )
            Spacer(modifier = Modifier.height(8.dp))
            PressableOutlinedButton(
                text = "Начать новую кампанию",
                onClick = { onIntent(UiIntent.NewCampaign) },
                modifier = Modifier
                    .fillMaxWidth()
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.BTN_NEW_CAMPAIGN),
                color = AccentBlue
            )
        }
    }
}

/**
 * FEAT-08 (SPEC §4.1): модалка «Рейтинг кампании» — общий рейтинг крупно, процентиль,
 * список уровней 1–7 (время + статус), счётчик побед/поражений/ничьих и саркастичная цитата.
 * Scrim реально блокирует клики (как у игровых диалогов), контент скроллится на маленьких экранах.
 */
@Composable
fun RatingModalOverlay(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    val scrimInteraction = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .fillMaxSize()
            .background(Color(0xB8000000))
            .clickable(
                interactionSource = scrimInteraction,
                indication = null,
                enabled = true
            ) {},
        contentAlignment = Alignment.Center
    ) {
        Card(
            modifier = Modifier
                .wrapContentSize()
                .padding(16.dp)
                .testTag(UiTags.RATING_SCREEN),
            colors = CardDefaults.cardColors(containerColor = Color(0xF21C2733)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, TrophyGold.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(24.dp)
                    .widthIn(min = 300.dp, max = 400.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Рейтинг кампании",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = state.ratingScoreText,
                    color = TrophyGold,
                    fontSize = 40.sp,
                    fontWeight = FontWeight.ExtraBold,
                    modifier = Modifier.testTag(UiTags.RATING_SCORE)
                )
                Text(
                    text = state.ratingPercentileText,
                    color = AccentBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(UiTags.RATING_PERCENTILE)
                )
                Spacer(modifier = Modifier.height(16.dp))

                // Список уровней 1–7: время прохождения + статус
                Column(modifier = Modifier.fillMaxWidth()) {
                    for (levelNumber in 1..7) {
                        RatingLevelRow(levelNumber = levelNumber, state = state)
                    }
                }

                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Побед: ${state.rating.xWins} · Поражений: ${state.rating.oWins} · Ничьих: ${state.rating.draws}",
                    color = SecondaryText,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(12.dp))
                val quote = state.ratingQuote
                if (quote != null) {
                    Text(
                        text = quote,
                        color = Color.White,
                        fontSize = 14.sp,
                        fontStyle = FontStyle.Italic,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.testTag(UiTags.RATING_QUOTE)
                    )
                    Spacer(modifier = Modifier.height(16.dp))
                }

                PressableButton(
                    text = "Закрыть",
                    onClick = { onIntent(UiIntent.HideRating) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_CLOSE_RATING),
                    containerColor = AccentYellow,
                    contentColor = BgDark
                )
            }
        }
    }
}

@Composable
private fun RatingLevelRow(
    levelNumber: Int,
    state: CampaignUiState
) {
    val levelInfo = remember(levelNumber) { com.example.game.domain.engine.CampaignEngine.getLevelInfo(levelNumber) }
    val timeSec = state.rating.levelTimesSec[levelNumber]
    val result = state.campaignState.levelScores[levelNumber]
    val timeText = if (timeSec != null) CampaignUiState.formatStopwatch(timeSec) else "—"
    val (resultText, resultColor) = when (result) {
        com.example.game.domain.model.LevelResult.WIN -> "Победа" to StatusGreen
        com.example.game.domain.model.LevelResult.LOSS -> "Поражение" to WinRed
        com.example.game.domain.model.LevelResult.DRAW -> "Ничья" to StatusAmber
        null -> "—" to SecondaryText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Text(
            text = "Ур. $levelNumber • ${levelInfo.name}",
            color = Color.White,
            fontSize = 14.sp,
            maxLines = 1,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = timeText,
            color = SecondaryText,
            fontSize = 14.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = resultText,
            color = resultColor,
            fontSize = 14.sp,
            fontWeight = FontWeight.Bold
        )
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
            .graphicsLayer { scaleX = scale; scaleY = scale },
        // AC-G6 (FEAT-06-FIX): внутри компонента testTag БОЛЬШЕ НЕ захардкожен —
        // кнопка получает тег только через modifier от вызывающей стороны (единая точка — UiTags),
        // раньше здесь был дубль UiTags.BTN_BACK, перекрывавший тег «К карте»
        interactionSource = interactionSource,
        shape = RoundedCornerShape(14.dp),
        colors = ButtonDefaults.outlinedButtonColors(contentColor = color)
    ) {
        Text(text, fontWeight = FontWeight.SemiBold)
    }
}