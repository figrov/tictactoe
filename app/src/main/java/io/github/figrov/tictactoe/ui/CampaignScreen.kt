package io.github.figrov.tictactoe.ui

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
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.wrapContentSize
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.Card
import androidx.compose.material3.CardDefaults
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.material3.LinearProgressIndicator
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.OutlinedButton
import androidx.compose.material3.OutlinedTextField
import androidx.compose.material3.OutlinedTextFieldDefaults
import androidx.compose.material3.Surface
import androidx.compose.material3.Text
import androidx.compose.ui.draw.blur
import androidx.compose.ui.draw.shadow
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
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
import androidx.compose.ui.hapticfeedback.HapticFeedbackType
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalHapticFeedback
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.semantics.LiveRegionMode
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.liveRegion
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.font.FontStyle
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.TextUnit
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import io.github.figrov.tictactoe.BuildConfig
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.Difficulty
import io.github.figrov.tictactoe.domain.model.GameMode
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.LevelInfo
import io.github.figrov.tictactoe.domain.model.LevelType
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.CampaignViewModel
import io.github.figrov.tictactoe.presentation.GiftAdUiState
import io.github.figrov.tictactoe.presentation.UiIntent
import io.github.figrov.tictactoe.presentation.GameScreen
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
            // FEAT-10 (SPEC §3.1): диалог «Как тебя зовут?» — при первом входе в рейтинг
            if (state.showNameDialog) {
                PlayerNameDialog(onIntent = onIntent)
            }
            // FEAT-14 (SPEC §9): диалог предложения подарка — поверх ЛЮБОГО экрана
            // (кнопка живёт на карте; диалог переживает поворот/restart, приз зафиксирован).
            // Скрим 0xB8000000 реально блокирует клики (паттерн FEAT-06 AC-B1)
            if (state.giftDialogOpen) {
                GiftOfferDialog(state = state, onIntent = onIntent)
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

    // FEAT-14 (SPEC §4.3): тик цикла подарков раз в секунду, пока карта в композиции
    // (паттерн TimerTick FEAT-08). Не персистится; при уходе с карты корутина отменяется.
    // Переходы фаз (IDLE→ACTIVE→IDLE) обрабатывает GiftEngine.tick в ViewModel.
    LaunchedEffect(Unit) {
        while (true) {
            delay(1000L)
            onIntent(UiIntent.GiftTimerTick)
        }
    }

    Box(modifier = Modifier.fillMaxSize()) {
        if (isLandscape) {
            // FEAT-10-FIX (SPEC §2.2): квадратная сцена карты = fillMaxHeight × aspectRatio(1) с
            // ContentScale.Fit — bg_saga_map виден ЦЕЛИКОМ, узлы (40.dp) строго внутри квадрата.
            // Вокруг квадрата — та же карта, размытая и затемнённая (анти-«чёрные полосы»).
            // Декоративные слои клики не перехватывают.
            val sagaPainter = painterResource(id = io.github.figrov.tictactoe.R.drawable.bg_saga_map)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = sagaPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Crop,
                    modifier = Modifier
                        .fillMaxSize()
                        .graphicsLayer { alpha = 0.45f }
                        .blur(20.dp)
                )
                Box(
                    modifier = Modifier
                        .fillMaxSize()
                        .background(Color(0x66000000))
                )
                Image(
                    painter = sagaPainter,
                    contentDescription = null,
                    contentScale = ContentScale.Fit,
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f)
                )
            }

            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.Center
            ) {
                // FEAT-10-FIX: контейнер = тот же квадрат, что и фон карты, поэтому доли координат
                // узлов L1–L7 ложатся на пиксели квадрата 1:1 — «куча» в колонку невозможна.
                // FEAT-13 (SPEC §T3.1): домик резиденции УДАЛЁН с карты — тропица L1–L7 чистая.
                BoxWithConstraints(
                    modifier = Modifier
                        .fillMaxHeight()
                        .aspectRatio(1f)
                ) {
                    // FEAT-10-FIX (SPEC §2.2): узлы 40.dp в Landscape — не перекрывают друг друга
                    CampaignLevelNodes(state, onIntent, nodeSize = 40.dp)
                }
            }
            // AC-06 (FEAT-08, SPEC §5.3): «Играть» — оверлей в ПРАВОЙ колонке (176.dp).
            // Максимальная x-координата узла L4 = 0.63 квадрата — под колонку не налезает.
            Box(
                modifier = Modifier
                    .fillMaxSize()
                    .statusBarsPadding()
                    .navigationBarsPadding(),
                contentAlignment = Alignment.CenterEnd
            ) {
Column(
            modifier = Modifier
                .padding(if (isLandscape) 16.dp else 24.dp)
                .widthIn(min = if (isLandscape) 240.dp else 280.dp, max = if (isLandscape) 320.dp else 360.dp),
            horizontalAlignment = Alignment.CenterHorizontally,
            verticalArrangement = Arrangement.Center
        ) {
                    MapPlayContent(state = state, onIntent = onIntent)
                }
            }
        } else {
            // FEAT-10-FIX (SPEC §2.1): Portrait — ContentScale.Crop на весь экран.
            val sagaPainter = painterResource(id = io.github.figrov.tictactoe.R.drawable.bg_saga_map)
            Box(
                modifier = Modifier.fillMaxSize(),
                contentAlignment = Alignment.Center
            ) {
                Image(
                    painter = sagaPainter,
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
            }

            // FEAT-10-FIX: контейнер узлов = весь экран (Crop-фон заполняет его полностью),
            // screenX/Y считаются через Crop-арифметику (scale = max(W,H)/1024, центрированный
            // offset) — узлы стоят ровно на тропинке картинки.
            // FEAT-13 (SPEC §T3.1): домик резиденции УДАЛЁН с карты — тропица L1–L7 чистая;
            // путь открытия рейтинга сохранён: кнопка btn_rating в HUD карты.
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
                        SecretHeartHudIcon(
                            onKnock = { onIntent(UiIntent.UnlockAllLevelsEasterEgg) }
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

        // FEAT-14 (SPEC §8.1/§8.2): кнопка-подарок в безопасной боковой зоне.
        // Portrait — правый край (CenterEnd, end = 12.dp): узлы тропицы S-образной цепочки
        // занимают x ≈ [0.17..0.68]·W, кнопка x ∈ [0.835·W, W−12dp] — зазор ≥ 40.dp;
        // верхний HUD (< 0.10·H) и зона «Играть»+бейдж версии (> 0.85·H) не перекрываются.
        // Landscape — левый край (CenterStart, start = 12.dp): узлы x ≥ 0.35·W,
        // правая колонка 176.dp («Играть»/game-over) НЕ тронута.
        // ОТРИСОВЫВАЕТСЯ только при giftOfferActive (в IDLE карта чистая — без серых
        // заглушек и «молчаливых» таймеров, anti-ui-slop). Декоративных оверлеев поверх
        // кнопки нет — клики не блокируются.
        if (state.giftOfferActive) {
            GiftBoxButton(
                onClick = { onIntent(UiIntent.ShowGiftOffer) },
                modifier = Modifier
                    .align(if (isLandscape) Alignment.CenterStart else Alignment.CenterEnd)
                    .padding(
                        if (isLandscape) PaddingValues(start = 12.dp)
                        else PaddingValues(end = 12.dp)
                    )
            )
        }
    }
}

/**
 * FEAT-14 (SPEC §8.2): кнопка-подарок 56×56.dp — радиус 16.dp, подложка 0xCC101820
 * (тон HUD-карты), рамка #FFD700 2.dp, иконка [ic_gift_box] 32.dp по центру.
 * Лёгкая пульсация: alpha 0.65..1.0 + scale 1.00..1.06 (tween 900, Reverse, InfiniteRepeatable).
 * Paparazzi-friendly: initialValue = ЦЕЛЕВАЯ видимость (alpha 1.0, scale 1.0) — первый кадр
 * уже полностью видим, анимация НЕ стартует с 0 (compose-game-feel §3 / SPEC §15.2).
 * Scale-on-press 0.96 + VIRTUAL_KEY-хаптик (паттерн проекта). Хит-зона 56.dp ≥ 48.dp.
 */
@Composable
private fun GiftBoxButton(
    onClick: () -> Unit,
    modifier: Modifier = Modifier
) {
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val pressScale by animateFloatAsState(
        targetValue = if (pressed) 0.96f else 1f,
        label = "gift_btn_press_scale"
    )
    val infiniteTransition = rememberInfiniteTransition(label = "gift_btn_pulse")
    val pulseAlpha by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 0.65f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "gift_btn_pulse_alpha"
    )
    val pulseScale by infiniteTransition.animateFloat(
        initialValue = 1.0f,
        targetValue = 1.06f,
        animationSpec = infiniteRepeatable(tween(900), RepeatMode.Reverse),
        label = "gift_btn_pulse_scale"
    )
    Box(
        modifier = modifier
            .size(56.dp)
            .graphicsLayer {
                scaleX = pressScale * pulseScale
                scaleY = pressScale * pulseScale
                alpha = pulseAlpha
            }
            .clip(RoundedCornerShape(16.dp))
            .background(Color(0xCC101820))
            .border(2.dp, TrophyGold, RoundedCornerShape(16.dp))
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onClick()
                }
            )
            .semantics { contentDescription = "Подарок за рекламу — доступен" }
            .testTag(UiTags.BTN_GIFT_BOX),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_gift_box),
            contentDescription = null,
            modifier = Modifier.size(32.dp)
        )
    }
}

/**
 * FEAT-14 (SPEC §9): диалог предложения подарка — три состояния (OFFER/LOADING/SUCCESS),
 * без «молчаливых» (anti-ui-slop). Оверлей по паттерну FEAT-06 (AC-B1): скрим 0xB8000000
 * с clickable(indication = null) РЕАЛЬНО блокирует клики под модалкой; карточка строго
 * по центру (contentAlignment = Center, Portrait и Landscape). Карточка: widthIn(max = 360.dp),
 * fillMaxWidth(0.88f), радиус 20.dp, фон 0xF2101820, рамка #FFD700 (alpha 0.8) 1.5.dp,
 * padding 20.dp + системные отступы в расчёте доступной высоты.
 * «✕» 48×48 БЕЗ testTag (урок FEAT-12: два узла с одним тегом = AmbiguousModifierException).
 */
@Composable
fun GiftOfferDialog(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    val view = LocalView.current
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
                .fillMaxWidth(0.88f)
                .widthIn(max = 360.dp)
                .statusBarsPadding()
                .navigationBarsPadding()
                .testTag(UiTags.DIALOG_GIFT_OFFER),
            colors = CardDefaults.cardColors(containerColor = Color(0xF2101820)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(1.5.dp, TrophyGold.copy(alpha = 0.8f))
        ) {
            Column(
                modifier = Modifier
                    .verticalScroll(rememberScrollState())
                    .padding(20.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                when (state.giftAdState) {
                    GiftAdUiState.OFFER -> GiftOfferDialogContent(state, onIntent, view)
                    GiftAdUiState.LOADING -> {
                        // SPEC §9.2.2: явное состояние загрузки — кнопки скрыты,
                        // повторный тап игнорируется на стороне ViewModel (adState guard)
                        Spacer(modifier = Modifier.height(8.dp))
                        CircularProgressIndicator(
                            modifier = Modifier.size(40.dp),
                            color = AccentYellow,
                            trackColor = Color(0xFF2C3E50),
                            strokeWidth = 4.dp
                        )
                        Spacer(modifier = Modifier.height(16.dp))
                        Text(
                            text = "Загрузка рекламы…",
                            color = SecondaryText,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    GiftAdUiState.SUCCESS -> {
                        Spacer(modifier = Modifier.height(8.dp))
                        Image(
                            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_gift_box),
                            contentDescription = "Подарок получен",
                            modifier = Modifier.size(72.dp)
                        )
                        Spacer(modifier = Modifier.height(12.dp))
                        Text(
                            text = "Подарок получен!",
                            color = Color.White,
                            fontSize = 24.sp,
                            fontWeight = FontWeight.ExtraBold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(6.dp))
                        Text(
                            text = state.giftSuccessTitle.orEmpty(),
                            color = TrophyGold,
                            fontSize = 16.sp,
                            fontWeight = FontWeight.Bold,
                            textAlign = TextAlign.Center
                        )
                        Spacer(modifier = Modifier.height(20.dp))
                        // SPEC §9.2.3 / anti-ui-slop: единственный ЯВНЫЙ способ закрытия
                        // плашки успеха — «Отлично!» (BTN_GIFT_OK), без скрытых жестов
                        PressableButton(
                            text = "Отлично!",
                            onClick = { onIntent(UiIntent.CloseGiftSuccess) },
                            modifier = Modifier
                                .fillMaxWidth()
                                .heightIn(min = 48.dp)
                                .testTag(UiTags.BTN_GIFT_OK),
                            containerColor = AccentYellow,
                            contentColor = BgDark
                        )
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                }
            }
        }
    }
}

/**
 * FEAT-14 (SPEC §9.2.1): содержимое диалога в состоянии OFFER — иконка 72.dp на тёмной
 * подложке, заголовок, название приза (#FFD700) и описание (#CFD8DC) ЗАФИКСИРОВАНного
 * приза (русский текст из SPEC §3.1), Primary CTA «Смотреть рекламу» (#FEE715/#101820,
 * ≥ 56.dp, иконка видео ic_ad_play 24.dp слева от текста) и Secondary «Позже»
 * (outlined, рамка #CFD8DC, ≥ 48.dp) + «✕» 48×48 без тега.
 */
@Composable
private fun GiftOfferDialogContent(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit,
    view: android.view.View
) {
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.End
    ) {
        Box(
            modifier = Modifier
                .size(48.dp)
                .clip(RoundedCornerShape(12.dp))
                .background(Color(0x33FFFFFF))
                .clickable(
                    indication = null,
                    interactionSource = remember { MutableInteractionSource() }
                ) {
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    onIntent(UiIntent.DeclineGiftOffer)
                }
                .semantics { contentDescription = "Закрыть" },
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "✕",
                color = Color.White,
                fontSize = 20.sp,
                fontWeight = FontWeight.Bold
            )
        }
    }
    Spacer(modifier = Modifier.height(4.dp))
    // Иконка приза на тёмной подложке (контраст к фону карточки 0xF2101820)
    Box(
        modifier = Modifier
            .size(96.dp)
            .clip(RoundedCornerShape(20.dp))
            .background(Color(0xCC101820))
            .border(1.dp, TrophyGold.copy(alpha = 0.4f), RoundedCornerShape(20.dp)),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_gift_box),
            contentDescription = null,
            modifier = Modifier.size(72.dp)
        )
    }
    Spacer(modifier = Modifier.height(12.dp))
    Text(
        text = "Подарок от Института",
        color = Color.White,
        fontSize = 20.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(6.dp))
    Text(
        text = state.giftOfferTitle.orEmpty(),
        color = TrophyGold,
        fontSize = 18.sp,
        fontWeight = FontWeight.ExtraBold,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(4.dp))
    Text(
        text = state.giftOfferDescription.orEmpty(),
        color = SecondaryText,
        fontSize = 14.sp,
        textAlign = TextAlign.Center
    )
    Spacer(modifier = Modifier.height(16.dp))
    // Primary CTA — «Смотреть рекламу»: fillMaxWidth, ≥ 56.dp, #FEE715/#101820,
    // иконка видео ic_ad_play 24.dp слева от текста, радиус 14.dp, scale-on-press 0.96
    PressableButton(
        text = "Смотреть рекламу",
        onClick = { onIntent(UiIntent.WatchGiftAd) },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 56.dp)
            .testTag(UiTags.BTN_WATCH_AD),
        containerColor = AccentYellow,
        contentColor = BgDark,
        fontSize = 16.sp,
        leadingIconRes = io.github.figrov.tictactoe.R.drawable.ic_ad_play
    )
    Spacer(modifier = Modifier.height(8.dp))
    PressableOutlinedButton(
        text = "Позже",
        onClick = { onIntent(UiIntent.DeclineGiftOffer) },
        modifier = Modifier
            .fillMaxWidth()
            .heightIn(min = 48.dp)
            .testTag(UiTags.BTN_DECLINE_GIFT),
        color = SecondaryText
    )
}

/**
 * FEAT-09 (SPEC §7.3): кнопка вкл/выкл звука в HUD — контрастная подложка, ≥ 48.dp,
 * иконка динамика со звуком / с чёртом. Декоративных оверлеев не имеет — клики не блокирует.
 * FEAT-10 (SPEC §5.1): [requiredSize] вместо size — родительский Row не сжимает кнопку
 * в узкую полоску при нехватке места: зона нажатия всегда 48×48.dp.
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
            .requiredSize(48.dp)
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
                id = if (soundEnabled) io.github.figrov.tictactoe.R.drawable.ic_sound_on
                else io.github.figrov.tictactoe.R.drawable.ic_sound_off
            ),
            contentDescription = null,
            modifier = Modifier.size(26.dp)
        )
    }
}

/**
 * FEAT-11 S5 (SPEC §3.1/§5.3): сердечко в HUD карты — скрытая кликабельная зона пасхалки
 * «1 — пауза — 5 — пауза — 7». БЕЗ ripple (indication = null) — не выдаёт себя кнопкой;
 * hit-area ≥ 48×48.dp; при срабатывании [SecretKnockDetector] — хаптик LONG_PRESS
 * и интент [UiIntent.UnlockAllLevelsEasterEgg] (в ViewModel — фанфары L7_FINALE).
 * Состояние детектора живёт в remember и при повороте сбрасывается (by design, SPEC §5.1).
 *
 * FEAT-12 (AC-POLISH-01): `.requiredSize(48.dp)` → `.size(48.dp)` — строгая фиксация
 * хит-зоны (requiredSize в Row/HUD мог вытесняться ограничениями родителя);
 * VIRTUAL_KEY-хаптик на КАЖДОЕ нажатие сердца (LONG_PRESS — только на успехе).
 */
@Composable
private fun SecretHeartHudIcon(
    onKnock: () -> Unit
) {
    val knockDetector = remember { io.github.figrov.tictactoe.domain.engine.SecretKnockDetector() }
    val haptic = LocalHapticFeedback.current
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    Box(
        modifier = Modifier
            .size(48.dp)
            .clickable(
                interactionSource = interactionSource,
                indication = null,
                onClick = {
                    // FEAT-12 (AC-POLISH-01): тактильный отклик на каждое нажатие
                    view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                    // Таймстемпы инжектируются из UI — сам детектор детерминирован (SPEC §3.1)
                    if (knockDetector.onTap(System.currentTimeMillis())) {
                        // SPEC говорит HapticFeedbackConstants.LONG_PRESS, но Compose-хаптик
                        // принимает только HapticFeedbackType — канонический эквивалент LongPress
                        haptic.performHapticFeedback(HapticFeedbackType.LongPress)
                        onKnock()
                    }
                }
            ),
        contentAlignment = Alignment.Center
    ) {
        Image(
            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.heart),
            contentDescription = "Жизни",
            modifier = Modifier.size(24.dp)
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
    Column(horizontalAlignment = Alignment.CenterHorizontally) {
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
        // FEAT-11 S2 (AC-REL-02): бейдж версии под «Играть» — 11.sp White@65%, подложка 0x66101820.
        // Внутри слоя navigationBarsPadding() вызывающей стороны: системная панель бейдж не накрывает,
        // «Играть» (≥48.dp) и узлы L1–L7 не перекрываются ни в Portrait, ни в Landscape.
        Spacer(modifier = Modifier.height(6.dp))
        Box(
            modifier = Modifier
                .clip(RoundedCornerShape(8.dp))
                .background(Color(0x66101820))
                .padding(horizontal = 8.dp, vertical = 3.dp)
                .testTag(UiTags.APP_VERSION),
            contentAlignment = Alignment.Center
        ) {
            Text(
                text = "v${BuildConfig.VERSION_NAME}",
                color = Color.White.copy(alpha = 0.65f),
                fontSize = 11.sp
            )
        }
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
            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_trophy_gold),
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

// FEAT-10-FIX (SPEC §2.1): исходный размер bg_saga_map (квадрат 1024×1024)
internal const val SAGA_MAP_IMAGE_SIZE = 1024

// FEAT-13 (SPEC §T3.1): SAGA_HOUSE_X/SAGA_HOUSE_Y, houseIconResFor и SagaHouseNode УДАЛЕНЫ —
// домик резиденции больше не рисуется на карте-саге (иконки ic_house_1..6 остаются в
// res/drawable/ — анти-слом resource-ссылок, SPEC §9 «Ассеты»).

/**
 * FEAT-10-FIX: чистая арифметика ContentScale.Crop без Android-зависимостей.
 *
 * Crop масштабирует картинку (SAGA_MAP_IMAGE_SIZE×SAGA_MAP_IMAGE_SIZE) по
 * scale = max(W, H) / 1024 и центрирует её: смещение scaled-изображения
 * относительно контейнера = (W − scaledW)/2 по X и (H − scaledH)/2 по Y.
 * Хелпер экспонируется для юнит-тестов (детерминизм без Compose).
 */
internal fun sagaCropOffset(containerWidthPx: Int, containerHeightPx: Int): Pair<Float, Float> {
    val scale = maxOf(containerWidthPx, containerHeightPx).toFloat() / SAGA_MAP_IMAGE_SIZE
    val scaledSize = SAGA_MAP_IMAGE_SIZE * scale
    return ((containerWidthPx - scaledSize) / 2f) to ((containerHeightPx - scaledSize) / 2f)
}

/**
 * FEAT-10-FIX: доля координаты изображения (0..1) → пиксели контейнера при ContentScale.Crop.
 *
 * screen = imageFraction × 1024 × scale + offset оси, где offset = (размер оси − scaledSize)/2.
 * Бывшая версия угадывала ось сравнением imageAxisPx == containerWidthPx — для неквадратных
 * контейнеров (1080×2400 и т.п.) это всегда давало неверную ось и съезд узлов с тропинки.
 * Ось теперь передаётся явно флагом [horizontal].
 */
internal fun sagaCropImageToScreen(
    imageFraction: Float,
    containerWidthPx: Int,
    containerHeightPx: Int,
    horizontal: Boolean
): Float {
    val scale = maxOf(containerWidthPx, containerHeightPx).toFloat() / SAGA_MAP_IMAGE_SIZE
    val scaledSize = SAGA_MAP_IMAGE_SIZE * scale
    val axisSize = if (horizontal) containerWidthPx else containerHeightPx
    val axisOffset = (axisSize - scaledSize) / 2f
    return imageFraction * SAGA_MAP_IMAGE_SIZE * scale + axisOffset
}

@Composable
fun CampaignLevelNodes(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit,
    // FEAT-10-FIX (SPEC §2.2): в Landscape узлы 40.dp — 7 узлов строго внутри
    // квадратного контейнера 1:1 без наложений; Portrait — 56.dp
    nodeSize: Dp = 56.dp
) {
    val campaign = state.campaignState
    fun isCurrent(level: Int): Boolean =
        !campaign.completedLevels.contains(level) &&
            level == campaign.currentLevel &&
            campaign.lives > 0

    // FEAT-11 S5 (SPEC §3.2): пасхалка — при allLevelsUnlocked и живых запасах
    // все непройденные узлы 1..7 активны (жёлтый круг без замка). Тап открывает уровень;
    // рейтинг НЕ трогаем — totalScore растёт только от реальных результатов.
    fun isUnlockedByEasterEgg(level: Int): Boolean =
        state.allLevelsUnlocked &&
            campaign.lives > 0 &&
            !campaign.completedLevels.contains(level)

    fun isNodeActive(level: Int): Boolean = isCurrent(level) || isUnlockedByEasterEgg(level)

    BoxWithConstraints(
        modifier = Modifier.fillMaxSize()
    ) {
        // FEAT-10-FIX (SPEC §2.1): координаты L1–L7 — доли ORIGINAL-изображения
        // bg_saga_map (1024×1024). Portrait-контейнер = весь экран, на котором
        // картинка отрисована ContentScale.Crop: screenX/Y пересчитываются через
        // Crop-арифметику (scale = max(W,H)/1024 + центрированный offset) —
        // узлы стоят ровно на тропинке картинки.
        val containerW = maxWidth
        val containerH = maxHeight
        // FEAT-12 (AC-POLISH-03): координаты уточнены пиксельным анализом bg_saga_map.png
        // (flood-fill тропы + покрытие окна узла): L1/L2/L5 — по таблице SPEC (77%/100%/58%
        // покрытия тропой); L3/L4/L6/L7 — отступление от таблицы SPEC в пользу видимой
        // тропинки (SPEC §A, право Петровича при расхождении > 3%): SPEC-точки L3 (0.50,0.63)
        // = 30%, L4 (0.65,0.53) = 19%, L6 (0.33,0.34) = 37%, L7 (0.50,0.24) = 7% покрытия —
        // правки зафиксированы в docs/reports/petrovich.md. y монотонно убывает 0.82→0.24,
        // шаг ≥ 0.08, x ∈ [0.28..0.72], S-дуга сохранена.
        val positions = listOf(
            Triple(1, 0.50f, 0.82f),
            Triple(2, 0.35f, 0.72f),
            Triple(3, 0.39f, 0.60f),
            Triple(4, 0.49f, 0.53f),
            Triple(5, 0.40f, 0.45f),
            Triple(6, 0.52f, 0.33f),
            Triple(7, 0.64f, 0.26f)
        )
        val tags = listOf(
            UiTags.LEVEL_NODE_1, UiTags.LEVEL_NODE_2, UiTags.LEVEL_NODE_3,
            UiTags.LEVEL_NODE_4, UiTags.LEVEL_NODE_5, UiTags.LEVEL_NODE_6,
            UiTags.LEVEL_NODE_7
        )
        val density = LocalDensity.current
        val halfNode = nodeSize / 2
        positions.forEachIndexed { idx, (number, px, py) ->
            val screenX = with(density) {
                sagaCropImageToScreen(px, containerW.roundToPx(), containerH.roundToPx(), horizontal = true).toDp()
            }
            val screenY = with(density) {
                sagaCropImageToScreen(py, containerW.roundToPx(), containerH.roundToPx(), horizontal = false).toDp()
            }
            CampaignLevelNode(
                levelNumber = number,
                isActive = isNodeActive(number),
                isCompleted = campaign.completedLevels.contains(number),
                position = Pair(px, py),
                onClick = { if (isNodeActive(number)) onIntent(UiIntent.CampaignLevelSelect(number)) },
                nodeSize = nodeSize,
                modifier = Modifier
                    .offset(x = screenX - halfNode, y = screenY - halfNode)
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
    // FEAT-10 (SPEC §2.2): 56.dp в Portrait, 44.dp в Landscape — иконки/шрифт масштабируются
    nodeSize: Dp = 56.dp,
    modifier: Modifier = Modifier
) {
    BoxWithConstraints(
        modifier = modifier
            .size(nodeSize)
            .clickable(
                enabled = isActive,
                onClick = onClick
            ),
        contentAlignment = Alignment.Center
    ) {
        // Background circle with border
        Box(
            modifier = Modifier
                .size(nodeSize)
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
                        painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_saga_check),
                        contentDescription = "Уровень пройден",
                        modifier = Modifier.size(nodeSize * 0.57f)
                    )
                }
                !isActive -> {
                    // Lock for locked levels
                    Image(
                        painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_saga_lock),
                        contentDescription = "Уровень заблокирован",
                        modifier = Modifier.size(nodeSize * 0.43f)
                    )
                }
                else -> {
                    // Level number for available levels
                    Text(
                        text = levelNumber.toString(),
                        color = Color.Black,
                        fontSize = (nodeSize.value * 0.4f).sp,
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
            painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.bg_saga_map),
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
            // FEAT-14 (SPEC §10.2): резерв под кнопку тактического инструмента,
            // когда она применима (иначе доска не «съезжает» при появлении кнопки)
            val giftToolReserved = if (state.giftActionLabel != null) 56.dp else 0.dp
            val reservedVertical = hudHeight + statusHeight + controlsHeight + giftToolReserved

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
                    Box(modifier = Modifier.weight(1f).statusBarsPadding()) {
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
                            .widthIn(max = 520.dp)
                            .statusBarsPadding(),
                        horizontalAlignment = Alignment.CenterHorizontally,
                        verticalArrangement = Arrangement.Center
                    ) {
                        // FEAT-10 (SPEC §5.1): в Landscape правая колонка узкая — краткий формат HUD
                        GameHudCard(state, onIntent, compact = true)
                        Spacer(modifier = Modifier.height(12.dp))
                        GameStatusBlock(state)
                        // FEAT-14 (SPEC §10.2): тактический инструмент — в правой колонке,
                        // рисуется только когда применим (giftActionLabel != null)
                        if (state.giftActionLabel != null) {
                            Spacer(modifier = Modifier.height(8.dp))
                            GiftToolActionButton(state = state, onIntent = onIntent)
                        }
                        if (state.boardSide >= PAN_MIN_SIDE) {
                            Spacer(modifier = Modifier.height(8.dp))
                            GomokuZoomControls(state = state, boardSquare = boardSquare, onIntent = onIntent)
                        }
                        if (!state.isGameOver) {
                            Spacer(modifier = Modifier.height(16.dp))
                            ToMapButton(onIntent)
                        } else if (state.isLossDialogDismissed) {
                            // FEAT-12 (AC-POLISH-02): после закрытия диалога поражения —
                            // «Заново» (lives > 0) и «На карту» в правой колонке, обе ≥ 48.dp
                            Spacer(modifier = Modifier.height(16.dp))
                            Column(
                                modifier = Modifier.fillMaxWidth(),
                                horizontalAlignment = Alignment.CenterHorizontally,
                                verticalArrangement = Arrangement.spacedBy(12.dp)
                            ) {
                                if (state.campaignState.lives > 0) {
                                    PressableButton(
                                        text = "Заново",
                                        onClick = { onIntent(UiIntent.Rematch) },
                                        modifier = Modifier
                                            .fillMaxWidth()
                                            .heightIn(min = 48.dp)
                                            .testTag(UiTags.BTN_REMATCH),
                                        containerColor = AccentYellow,
                                        contentColor = BgDark
                                    )
                                }
                                PressableButton(
                                    text = "На карту",
                                    onClick = { onIntent(UiIntent.CampaignBackToMap) },
                                    modifier = Modifier
                                        .fillMaxWidth()
                                        .heightIn(min = 48.dp)
                                        .testTag(UiTags.BTN_TO_MAP),
                                    containerColor = Color(0xFF757575),
                                    contentColor = Color.White
                                )
                            }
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
                    // FEAT-14 (SPEC §10.2): тактический инструмент — под доской рядом
                    // с «К карте»; рисуется только когда применим (anti-ui-slop)
                    if (state.giftActionLabel != null) {
                        GiftToolActionButton(state = state, onIntent = onIntent)
                        Spacer(modifier = Modifier.height(8.dp))
                    }
                    if (!state.isGameOver) {
                        ToMapButton(onIntent)
                    } else if (state.isLossDialogDismissed) {
                        // FEAT-12 (AC-POLISH-02): после закрытия диалога поражения — ряд кнопок
                        // под доской: «Заново» (только при lives > 0, анти-мёртвая-кнопка) и «На карту»
                        Row(
                            modifier = Modifier.fillMaxWidth(),
                            horizontalArrangement = Arrangement.spacedBy(12.dp)
                        ) {
                            if (state.campaignState.lives > 0) {
                                PressableButton(
                                    text = "Заново",
                                    onClick = { onIntent(UiIntent.Rematch) },
                                    modifier = Modifier
                                        .weight(1f)
                                        .heightIn(min = 48.dp)
                                        .testTag(UiTags.BTN_REMATCH),
                                    containerColor = AccentYellow,
                                    contentColor = BgDark
                                )
                            }
                            PressableButton(
                                text = "На карту",
                                onClick = { onIntent(UiIntent.CampaignBackToMap) },
                                modifier = Modifier
                                    .weight(1f)
                                    .heightIn(min = 48.dp)
                                    .testTag(UiTags.BTN_TO_MAP),
                                containerColor = Color(0xFF757575),
                                contentColor = Color.White
                            )
                        }
                    }
                }
            }
        }

        // Modal dialog overlay (AC-05 / AC-B1 FEAT-06: строгое центрирование диалогов)
        // FEAT-12 (AC-POLISH-02): при закрытом диалоге поражения модалка не рисуется —
        // остаётся чистая доска с линией бота (WinLineOverlay уже внутри BoardGrid)
        // и кнопками под полем; флаг живёт в SavedStateHandle (поворот не возвращает диалог).
        if (state.isGameOver && !state.isLossDialogDismissed) {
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
                                quote = state.lossQuote,
                                // FEAT-14 (SPEC §7.3): щит сберёг жизнь — нейтральная плашка
                                shieldSavedLife = state.shieldSavedLife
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
private fun GameHudCard(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit,
    // FEAT-10 (SPEC §5.1): compact = сокращённый формат «Ур. N • Краткое название»
    // (Landscape и тесные строки) — текст не выталкивает жизни/звук
    compact: Boolean = false
) {
    Card(
        modifier = Modifier
            .fillMaxWidth()
            .testTag(UiTags.HUD_LIVES_CONTAINER),
        colors = CardDefaults.cardColors(containerColor = Color(0xCC101820)),
        shape = RoundedCornerShape(16.dp)
    ) {
        Column(modifier = Modifier.fillMaxWidth()) {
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
                        painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.heart),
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
                // FEAT-10 (SPEC §5.1): levelInfoText — weight(1f): забирает остаток ширины,
                // maxLines=1 + Ellipsis; правые элементы (звук) никогда не выталкиваются
                Text(
                    text = if (compact) state.levelInfoShortText else state.levelInfoText,
                    color = SecondaryText,
                    fontSize = 18.sp,
                    fontWeight = FontWeight.SemiBold,
                    maxLines = 1,
                    overflow = TextOverflow.Ellipsis,
                    modifier = Modifier
                        .weight(1f)
                        .testTag(UiTags.HUD_LEVEL_INFO)
                )
                // FEAT-09 (SPEC §7.3) + FEAT-10 (SPEC §5.1): тумблер звука в игровом HUD — requiredSize 48.dp
                SoundToggleHudButton(
                    soundEnabled = state.soundEnabled,
                    onClick = { onIntent(UiIntent.ToggleSound) }
                )
            }
            // FEAT-14 (SPEC §10.1): чипы активных баффов под информацией об уровне.
            // Пустой список → контейнер НЕ рисуется вовсе (анти-«молчаливых» заглушек).
            // Тег ACTIVE_BUFF_BADGE — на контейнере Row (ЕДИНСТВЕННЫЙ узел; чипы без тегов —
            // урок FEAT-12 про AmbiguousModifierException). contentDescription перечисляет
            // баффы для TalkBack (ui-ux-pro-max §3).
            val buffChips = state.activeBuffChips
            if (buffChips.isNotEmpty()) {
                Row(
                    modifier = Modifier
                        .fillMaxWidth()
                        .padding(start = 16.dp, end = 16.dp, bottom = 12.dp)
                        .semantics {
                            contentDescription = "Активные баффы: " + buffChips.joinToString(", ")
                        }
                        .testTag(UiTags.ACTIVE_BUFF_BADGE),
                    horizontalArrangement = Arrangement.spacedBy(6.dp),
                    verticalAlignment = Alignment.CenterVertically
                ) {
                    buffChips.forEach { chip ->
                        Box(
                            modifier = Modifier
                                .clip(RoundedCornerShape(8.dp))
                                .background(Color(0xCC101820))
                                .border(
                                    1.dp,
                                    TrophyGold.copy(alpha = 0.6f),
                                    RoundedCornerShape(8.dp)
                                )
                                .padding(horizontal = 6.dp, vertical = 3.dp)
                        ) {
                            Text(
                                text = chip,
                                color = Color.White,
                                fontSize = 11.sp,
                                fontWeight = FontWeight.SemiBold
                            )
                        }
                    }
                }
            }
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
 * FEAT-14 (SPEC §10.2): ЕДИНСТВЕННАЯ кнопка тактического инструмента (BTN_USE_GIFT_ACTION) —
 * приоритет «Отмена хода» → «Подсказка». Рисуется ТОЛЬКО когда кнопка применима
 * ([CampaignUiState.giftActionLabel] != null): никаких серых «молчаливых» блокировок
 * (anti-ui-slop); заряд виден в счётчике «×N». Стиль: высота ≥ 48.dp, фон 0xCC101820,
 * рамка 1.5.dp #4FC3F7, текст белый 13.sp Bold + счётчик 11.sp #CFD8DC. При обоих зарядах
 * рядом — инфор-чип «Подсказка ×N» (БЕЗ тега, только информация).
 */
@Composable
private fun GiftToolActionButton(
    state: CampaignUiState,
    onIntent: (UiIntent) -> Unit
) {
    val label = state.giftActionLabel ?: return
    val view = LocalView.current
    val interactionSource = remember { MutableInteractionSource() }
    val pressed by interactionSource.collectIsPressedAsState()
    val scale by animateFloatAsState(targetValue = if (pressed) 0.96f else 1f, label = "gift_tool_scale")
    // Счётчик зарядов ПРИОРИТЕТНОГО действия: «Отмена» → undoCharges, «Подсказка» → hintCharges
    val charges = if (state.canUseUndo) state.undoCharges else state.hintCharges
    Row(
        modifier = Modifier.fillMaxWidth(),
        horizontalArrangement = Arrangement.spacedBy(8.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        Box(
            modifier = Modifier
                .weight(1f)
                .heightIn(min = 48.dp)
                .graphicsLayer { scaleX = scale; scaleY = scale }
                .clip(RoundedCornerShape(14.dp))
                .background(Color(0xCC101820))
                .border(1.5.dp, AccentBlue, RoundedCornerShape(14.dp))
                .clickable(
                    interactionSource = interactionSource,
                    indication = null,
                    onClick = {
                        view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                        if (state.canUseUndo) {
                            onIntent(UiIntent.UseGiftUndo)
                        } else {
                            onIntent(UiIntent.UseGiftHint)
                        }
                    }
                )
                .semantics {
                    contentDescription = "$label — зарядов: $charges"
                }
                .testTag(UiTags.BTN_USE_GIFT_ACTION),
            contentAlignment = Alignment.Center
        ) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(6.dp)
            ) {
                Text(
                    text = label,
                    color = Color.White,
                    fontSize = 13.sp,
                    fontWeight = FontWeight.Bold
                )
                Text(
                    text = "×$charges",
                    color = SecondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
        // Инфор-чип при ОБОИХ зарядах — «Подсказка ×N», БЕЗ testTag (только информация)
        if (state.canUseUndo && state.hintCharges > 0) {
            Box(
                modifier = Modifier
                    .clip(RoundedCornerShape(8.dp))
                    .background(Color(0xCC101820))
                    .border(1.dp, AccentBlue.copy(alpha = 0.6f), RoundedCornerShape(8.dp))
                    .padding(horizontal = 8.dp, vertical = 6.dp)
            ) {
                Text(
                    text = "Подсказка ×${state.hintCharges}",
                    color = SecondaryText,
                    fontSize = 11.sp,
                    fontWeight = FontWeight.SemiBold
                )
            }
        }
    }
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
        PressableButton(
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
            containerColor = CardDark,
            contentColor = Color.White
        )
    }
}

/**
 * FEAT-13 (SPEC §T5.1, AC-ZOOM1): чистая арифметика клампа панорамы под ТЕКУЩИЙ contentSize.
 * При уменьшении зума старые boardPanX/Y, ставшие невалидными для нового contentSize,
 * принудительно клампятся в [minPan, 0] — поле не «уезжает» за вьюпорт и не блокируется.
 * Экспонируется internal для юнит-тестов (детерминизм без Compose, как sagaCropOffset).
 */
internal fun clampBoardPanDp(panDp: Int, contentSizeDp: Float, boardSquareDp: Float): Int {
    val minPan = (boardSquareDp - contentSizeDp).coerceAtMost(0f)
    return panDp.toFloat().coerceIn(minPan, 0f).toInt()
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
            // FEAT-14 (SPEC §10.3): подсветка клетки-подсказки гроссмейстера
            hintCellIndex = state.hintCellIndex,
            modifier = Modifier.size(boardSquare)
        )
        return
    }

    // AC-G3 (FEAT-07) + FEAT-08 (AC-05): панорамирование и зум для 11×11/15×15 —
    // фиксированные ячейки ≥44.dp при 100%, масштаб 75..150%, вид сдвигается 2D-drag-жестом.
    // Тап и drag не конфликтуют: detectDragGestures стартует только после touch-slop (~8dp),
    // а clickable ячеек отменяется, когда жест стал перетаскиванием.
    // FEAT-13 (SPEC §T5.1/§T5.2): при 75% ячейки 11×11/15×15 (33.dp) остаются кликабельными —
    // тап < touch-slop ставит фигуру; панорама активна только при contentSize > boardSquare.
    val zoomFactor = state.boardZoomPercent / 100f
    val contentSize = PAN_CELL_SIZE * side * zoomFactor
    // FEAT-13: кламп панорамы считаем В DP (BoardPan хранит dp) — без density-конверсий
    val contentSizeDp = contentSize.value
    val boardSquareDp = boardSquare.value
    val latestState = rememberUpdatedState(state)
    val density = LocalDensity.current

    // FEAT-13 (SPEC §T5.1): принудительный РЕ-КЛАМП панорамы при смене зума — старые pan-значения,
    // ставшие невалидными под новый contentSize, синхронизируются в состояние (иначе после
    // «−» контент рисовался бы за границами вьюпорта до первого drag-жеста)
    LaunchedEffect(contentSizeDp, boardSquareDp) {
        val clampedX = clampBoardPanDp(state.boardPanX, contentSizeDp, boardSquareDp)
        val clampedY = clampBoardPanDp(state.boardPanY, contentSizeDp, boardSquareDp)
        if (clampedX != state.boardPanX || clampedY != state.boardPanY) {
            onIntent(UiIntent.BoardPan(clampedX, clampedY))
        }
    }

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
        // При зуме < 100% контент меньше вьюпорта — центрируем; иначе якорим в левый верхний угол
        // с принудительным клампом под текущий contentSize (FEAT-13 T5.1 — рендер-страховка,
        // дублирующая LaunchedEffect-синхронизацию, если recomposition опередил интент)
        val contentFitsViewport = contentSize <= boardSquare
        val panX = state.boardPanX.dp.coerceIn((boardSquare - contentSize).coerceAtMost(0.dp), 0.dp)
        val panY = state.boardPanY.dp.coerceIn((boardSquare - contentSize).coerceAtMost(0.dp), 0.dp)
        val offsetX = if (contentFitsViewport) (boardSquare - contentSize) / 2 else panX
        val offsetY = if (contentFitsViewport) (boardSquare - contentSize) / 2 else panY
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
                // FEAT-14 (SPEC §10.3): подсветка клетки-подсказки гроссмейстера
                hintCellIndex = state.hintCellIndex,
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
    // FEAT-14 (SPEC §10.3): клетка-подсказка гроссмейстера (золотое кольцо поверх ПУСТОЙ клетки)
    hintCellIndex: Int? = null,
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
                            isVanishFlash = (index == vanishFlashCellIndex),
                            // FEAT-14 (SPEC §10.3): подсказка рисуется ТОЛЬКО на пустой клетке —
                            // золотое кольцо не спорит с фигурами X/O
                            isHintCell = (index == hintCellIndex &&
                                board.getOrElse(index) { CellState.EMPTY } == CellState.EMPTY)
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
    isVanishFlash: Boolean = false,
    // FEAT-14 (SPEC §10.3): клетка-подсказка гроссмейстера (пустая клетка с золотым кольцом)
    isHintCell: Boolean = false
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
        // FEAT-14 (SPEC §10.3): подсказка гроссмейстера — декоративное пульсирующее
        // золотое кольцо #FEE715 3.dp (alpha 1.0..0.5, tween 500, Reverse). Первый кадр —
        // полная видимость (Paparazzi-friendly, анимация НЕ стартует с 0). Canvas БЕЗ
        // pointerInput — клики по клетке НЕ блокируются (паттерн vanishingOldestFigureIndex)
        if (isHintCell && cellState == CellState.EMPTY) {
            val hintPulse = rememberInfiniteTransition(label = "hint_pulse")
            val hintAlpha by hintPulse.animateFloat(
                initialValue = 1.0f,
                targetValue = 0.5f,
                animationSpec = infiniteRepeatable(tween(500), RepeatMode.Reverse),
                label = "hint_pulse_alpha"
            )
            val hintStrokePx = with(density) { 3.dp.toPx() }
            Canvas(modifier = Modifier.matchParentSize()) {
                drawRoundRect(
                    color = AccentYellow.copy(alpha = hintAlpha),
                    topLeft = Offset(hintStrokePx / 2f, hintStrokePx / 2f),
                    size = Size(size.width - hintStrokePx, size.height - hintStrokePx),
                    cornerRadius = CornerRadius(radiusPx),
                    style = Stroke(width = hintStrokePx)
                )
            }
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
    fontSize: TextUnit = TextUnit.Unspecified,
    // FEAT-14 (SPEC §9.2.1): опциональная иконка слева от текста (Primary CTA «Смотреть
    // рекламу» + ic_ad_play 24.dp). Дефолт null — поведение всех существующих кнопок НЕ меняется.
    leadingIconRes: Int? = null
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
        if (leadingIconRes != null) {
            Row(
                verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(8.dp)
            ) {
                Image(
                    painter = painterResource(id = leadingIconRes),
                    contentDescription = null,
                    modifier = Modifier.size(24.dp)
                )
                Text(text, fontWeight = FontWeight.Bold, fontSize = fontSize)
            }
        } else {
            Text(text, fontWeight = FontWeight.Bold, fontSize = fontSize)
        }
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
                        painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.heart),
                        contentDescription = "Бонусная жизнь",
                        colorFilter = ColorFilter.tint(WinRed),
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        // FEAT-10 (SPEC §5.2): «+1» — белый (контраст на полупрозрачной плашке);
                        // красным остаётся ТОЛЬКО сердце
                        text = "+1",
                        color = Color.White,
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
    quote: String? = null,
    // FEAT-14 (SPEC §7.3/AC-GIFT-07): щит сберёг жизнь в этой партии —
    // нейтральная плашка «Щит сберёг жизнь — жизнь не снята!» (БЕЗ testTag,
    // по образцу draw_neutral_plate); текст поражения не обещает «−1 жизнь»
    shieldSavedLife: Boolean = false
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    // FEAT-09 (SPEC §4.2): Landscape — иконка 72.dp, компактные отступы,
    // кнопки «Заново»/«На карту» полностью в зоне видимости без скролла.
    val iconSize = if (isLandscape) 72.dp else 120.dp
    val contentPadding = if (isLandscape) 16.dp else 24.dp
    val spacerBase = if (isLandscape) 4.dp else 8.dp
    val campaignOver = livesRemaining <= 0
    val view = LocalView.current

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
            // FEAT-12 (AC-POLISH-02): «✕» 48×48 в правом верхнем углу карточки —
            // закрыть диалог и остаться на доске с линией бота (без рестарта).
            // Тег BTN_INSPECT_BOARD — ТОЛЬКО на кнопке «Посмотреть поле» ниже:
            // два узла с одним тегом дали бы AmbiguousModifierException в UI-тестах
            // Кузьмича (правкаSPEC §D зафиксирована в отчёте).
            Row(
                modifier = Modifier.fillMaxWidth(),
                horizontalArrangement = Arrangement.End
            ) {
                Box(
                    modifier = Modifier
                        .size(48.dp)
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x33FFFFFF))
                        .clickable(
                            indication = null,
                            interactionSource = remember { MutableInteractionSource() }
                        ) {
                            view.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY)
                            onIntent(UiIntent.DismissLossDialog)
                        }
                        .semantics { contentDescription = "Закрыть и посмотреть поле" },
                    contentAlignment = Alignment.Center
                ) {
                    Text(
                        text = "✕",
                        color = Color.White,
                        fontSize = 20.sp,
                        fontWeight = FontWeight.Bold
                    )
                }
            }
            if (campaignOver) {
                // FEAT-09 (SPEC §4.2): жизней нет — сломанный деревянный кубок.
                // FEAT-13 (SPEC §T6.1): заголовок «Кампания провалена» → «Игра провалена»
                Image(
                    painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_trophy_broken_wood),
                    contentDescription = "Сломанный деревянный кубок — игра провалена",
                    modifier = Modifier
                        .size(iconSize)
                        .testTag(UiTags.TROPHY_BROKEN_WOOD)
                )
            } else {
                // FEAT-09 (SPEC §4.2): жизни остались — разбитое сердце
                Image(
                    painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_broken_heart),
                    contentDescription = "Разбитое сердце — потеряна жизнь",
                    modifier = Modifier
                        .size(iconSize)
                        .testTag(UiTags.IC_BROKEN_HEART)
                )
            }
            Spacer(modifier = Modifier.height(if (campaignOver) spacerBase * 2 else spacerBase))
            Text(
                // FEAT-13 (SPEC §T6.1): при lives == 0 — «Игра провалена» (было «Кампания провалена»)
                // FEAT-14 (SPEC §7.3): при сгоревшем щите жизнь НЕ снята — текст не обещает «−1 жизнь»
                text = if (campaignOver) {
                    "Игра провалена"
                } else if (shieldSavedLife) {
                    "Поражение!\nОсталось жизней: $livesRemaining"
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
            // FEAT-14 (SPEC §7.3/AC-GIFT-07): нейтральная плашка «щит сберёг жизнь» —
            // по образцу draw_neutral_plate (Surface + CardDark + радиус 12.dp, БЕЗ testTag).
            // Золотая рамка #FFD700 alpha 0.6 — визуальная связь с палитрой FEAT-14
            if (shieldSavedLife && !campaignOver) {
                Spacer(modifier = Modifier.height(if (isLandscape) 4.dp else 8.dp))
                Surface(
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp),
                    color = CardDark,
                    shape = RoundedCornerShape(12.dp),
                    border = BorderStroke(1.dp, TrophyGold.copy(alpha = 0.6f))
                ) {
                    Box(
                        modifier = Modifier.padding(horizontal = 12.dp, vertical = 8.dp),
                        contentAlignment = Alignment.Center
                    ) {
                        Text(
                            text = "Щит сберёг жизнь — жизнь не снята!",
                            color = Color.White,
                            fontSize = 13.sp,
                            fontWeight = FontWeight.SemiBold,
                            textAlign = TextAlign.Center
                        )
                    }
                }
            }
            // FEAT-12 (AC-POLISH-02): «Посмотреть поле» под цитатой — при lives > 0;
            // при lives == 0 не показывается (AC-POLISH-02c: только «На карту» и «✕»)
            if (canRematch) {
                Spacer(modifier = Modifier.height(if (isLandscape) 6.dp else 10.dp))
                PressableButton(
                    text = "Посмотреть поле",
                    onClick = { onIntent(UiIntent.DismissLossDialog) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_INSPECT_BOARD),
                    containerColor = AccentYellow,
                    contentColor = BgDark
                )
            }
            Spacer(modifier = Modifier.height(if (isLandscape) 10.dp else 16.dp))

            // FEAT-10 (SPEC §5.2): при canRematch == false (lives == 0) — ОДНА широкая кнопка
            // «На карту». Серый пустой Box-заглушка на месте «Заново» УДАЛЁН (anti-ui-slop).
            if (canRematch) {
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
            } else {
                PressableButton(
                    text = "На карту",
                    onClick = { onIntent(UiIntent.CampaignBackToMap) },
                    modifier = Modifier
                        .fillMaxWidth()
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
                    painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.ic_trophy_gold),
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
 * FEAT-10 (SPEC §3.1): диалог «Как тебя зовут?» — показывается при ПЕРВОМ входе в рейтинг,
 * если имя ещё не задано в RatingStorage. TextField + «Сохранить» / «Пропустить»
 * (дефолт «Игрок»). Scrim блокирует клики как у других модалок; имя переживает
 * перезапуск (SharedPreferences) и поворот (SavedStateHandle).
 */
@Composable
fun PlayerNameDialog(
    onIntent: (UiIntent) -> Unit
) {
    var name by remember { mutableStateOf("") }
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
                .padding(24.dp)
                .testTag(UiTags.DIALOG_PLAYER_NAME),
            colors = CardDefaults.cardColors(containerColor = Color(0xF21C2733)),
            shape = RoundedCornerShape(20.dp),
            border = BorderStroke(2.dp, AccentBlue.copy(alpha = 0.55f))
        ) {
            Column(
                modifier = Modifier
                    .padding(24.dp)
                    .widthIn(min = 280.dp, max = 360.dp),
                horizontalAlignment = Alignment.CenterHorizontally
            ) {
                Text(
                    text = "Как тебя зовут?",
                    color = Color.White,
                    fontSize = 22.sp,
                    fontWeight = FontWeight.Bold
                )
                Spacer(modifier = Modifier.height(4.dp))
                Text(
                    text = "Имя появится в заголовке рейтинга. Пустое поле — будет «Игрок».",
                    color = SecondaryText,
                    fontSize = 13.sp,
                    textAlign = TextAlign.Center
                )
                Spacer(modifier = Modifier.height(16.dp))
                OutlinedTextField(
                    value = name,
                    onValueChange = { name = it },
                    label = { Text("Имя") },
                    singleLine = true,
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done),
                    colors = OutlinedTextFieldDefaults.colors(
                        focusedBorderColor = AccentBlue,
                        focusedLabelColor = AccentBlue,
                        cursorColor = AccentBlue,
                        // FEAT-11 S3 (AC-REL-03): тёмная тема — текст белый в обоих состояниях,
                        // unfocused-рамка BorderLight, лейбл SecondaryText.
                        focusedTextColor = Color.White,
                        unfocusedTextColor = Color.White,
                        unfocusedBorderColor = BorderLight,
                        unfocusedLabelColor = SecondaryText
                    ),
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(UiTags.INPUT_PLAYER_NAME)
                )
                Spacer(modifier = Modifier.height(20.dp))
                PressableButton(
                    text = "Сохранить",
                    onClick = { onIntent(UiIntent.SavePlayerName(name)) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_SAVE_NAME),
                    containerColor = AccentYellow,
                    contentColor = BgDark
                )
                Spacer(modifier = Modifier.height(8.dp))
                PressableOutlinedButton(
                    text = "Пропустить",
                    onClick = { onIntent(UiIntent.SkipPlayerName) },
                    modifier = Modifier
                        .fillMaxWidth()
                        .heightIn(min = 48.dp)
                        .testTag(UiTags.BTN_SKIP_NAME),
                    color = AccentBlue
                )
            }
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
                    // FEAT-10 (SPEC §3.1): персональный заголовок «Рейтинг: [Имя]»
                    text = state.ratingTitleText,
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
                // FEAT-10 (SPEC §3.2): честный 0% — при нулевом счёте процентиль «0%»
                // и приглашение сыграть первую партию вместо демотивирующего «Вы лучше 5%»
                Text(
                    text = state.ratingPercentileText,
                    color = AccentBlue,
                    fontSize = 16.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(UiTags.RATING_PERCENTILE)
                )
                val honestHint = state.ratingHonestHint
                if (honestHint != null) {
                    Text(
                        text = honestHint,
                        color = SecondaryText,
                        fontSize = 14.sp,
                        textAlign = TextAlign.Center,
                        modifier = Modifier.padding(top = 4.dp)
                    )
                }
                // FEAT-13 (SPEC §T4.1/§T4.2, §9): блок «Должность в НИИ» — 6 ступеней карьерной
                // лестницы вместо прежней резиденции (домик мёртв, иконку НЕ вводим — anti-ui-slop
                // против декоративного мусора). Тёмная плашка 0x66101820, радиус 12.dp, padding 12.dp,
                // fillMaxWidth; TalkBack: «Должность: …». Источник ступени — CareerLadder по
                // careerScore = max(totalScore, bestCampaignScore); должность роллается careerRandom
                // в CampaignViewModel при открытии рейтинга или смене ступени (SavedStateHandle).
                Spacer(modifier = Modifier.height(12.dp))
                Column(
                    modifier = Modifier
                        .fillMaxWidth()
                        .clip(RoundedCornerShape(12.dp))
                        .background(Color(0x66101820))
                        .padding(12.dp)
                        .semantics { contentDescription = "Должность: ${state.careerTitleText}" }
                        .testTag(UiTags.RATING_CAREER)
                ) {
                    Text(
                        text = "Должность в НИИ",
                        color = SecondaryText,
                        fontSize = 13.sp
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        text = state.careerTitleText,
                        color = TrophyGold,
                        fontSize = 16.sp,
                        fontWeight = FontWeight.Bold,
                        maxLines = 2,
                        overflow = TextOverflow.Ellipsis
                    )
                    Spacer(modifier = Modifier.height(2.dp))
                    Text(
                        // Ступени 1–5: «До повышения: N очков»; ступень 6: «Высшая должность достигнута»
                        text = state.careerHintText,
                        color = SecondaryText,
                        fontSize = 14.sp,
                        fontWeight = FontWeight.Medium
                    )
                }
                // FEAT-10 (SPEC §3.3): текущая серия vs лучший рекорд.
                // FEAT-13 (SPEC §T4.1): блок «История серий» (RATING_HISTORY) УДАЛЁН —
                // карьерную лестницу НИИ он в модалке рейтинга больше не заменял: её место занял блок карьеры выше.
                Spacer(modifier = Modifier.height(12.dp))
                Text(
                    text = "Лучший рекорд: ${state.bestCampaignScoreText}",
                    color = TrophyGold,
                    fontSize = 14.sp,
                    fontWeight = FontWeight.SemiBold,
                    modifier = Modifier.testTag(UiTags.RATING_BEST_RECORD)
                )
                Spacer(modifier = Modifier.height(12.dp))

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
                // FEAT-11 S2 (AC-REL-02): версия под «Закрыть» — 12.sp, SecondaryText@70%.
                Spacer(modifier = Modifier.height(8.dp))
                Text(
                    text = "Версия ${BuildConfig.VERSION_NAME}",
                    color = SecondaryText.copy(alpha = 0.7f),
                    fontSize = 12.sp,
                    textAlign = TextAlign.Center,
                    modifier = Modifier
                        .fillMaxWidth()
                        .testTag(UiTags.APP_VERSION)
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
    val levelInfo = remember(levelNumber) { io.github.figrov.tictactoe.domain.engine.CampaignEngine.getLevelInfo(levelNumber) }
    val timeSec = state.rating.levelTimesSec[levelNumber]
    val result = state.campaignState.levelScores[levelNumber]
    // FEAT-10-FIX: уровень уже принес очки в этой серии (levelBestScores), но ПОСЛЕДНЯЯ попытка —
    // LOSS → показываем «Пройден» (прогресс не потерян), а не демотивирующее «Поражение».
    val previouslyCleared = state.rating.levelBestScores.containsKey(levelNumber)
    val timeText = if (timeSec != null) CampaignUiState.formatStopwatch(timeSec) else "—"
    val (resultText, resultColor) = when {
        result == io.github.figrov.tictactoe.domain.model.LevelResult.WIN -> "Победа" to StatusGreen
        result == io.github.figrov.tictactoe.domain.model.LevelResult.LOSS && previouslyCleared -> "Пройден" to StatusGreen
        result == io.github.figrov.tictactoe.domain.model.LevelResult.LOSS -> "Поражение" to WinRed
        result == io.github.figrov.tictactoe.domain.model.LevelResult.DRAW -> "Ничья" to StatusAmber
        else -> "—" to SecondaryText
    }
    Row(
        modifier = Modifier
            .fillMaxWidth()
            .padding(vertical = 4.dp),
        verticalAlignment = Alignment.CenterVertically
    ) {
        // FEAT-10 (SPEC §5.3): 13.sp + перенос до 2 строк — названия уровней
        // не обрезаются на полуслове («Бесконечное поле (Гомоку» больше не позор»)
        Text(
            text = "Ур. $levelNumber • ${levelInfo.name}",
            color = Color.White,
            fontSize = 13.sp,
            maxLines = 2,
            overflow = TextOverflow.Ellipsis,
            modifier = Modifier.weight(1f)
        )
        Spacer(modifier = Modifier.width(8.dp))
        Text(
            text = timeText,
            color = SecondaryText,
            fontSize = 13.sp,
            fontWeight = FontWeight.SemiBold
        )
        Spacer(modifier = Modifier.width(12.dp))
        Text(
            text = resultText,
            color = resultColor,
            fontSize = 13.sp,
            fontWeight = FontWeight.Bold
        )
    }
}

/**
 * FEAT-13 (SPEC §T6.2, AC-DLG2/AC-DLG3): диалог ничьей в едином стиле с WinDialog —
 * тёмная карточка того же цвета, что и у победы (сверено по коду: 0xCC1E88E5), радиус 20.dp,
 * padding 24.dp, widthIn(280..360). Заголовок «Ничья!» 32.sp ExtraBold + подзаголовок
 * «Силы оказались равны» 16.sp SecondaryText + нейтральная плашка [UiTags.DRAW_NEUTRAL_PLATE]
 * (сердце #FF5252 + «Жизни сохранены», ≥ 48.dp, padding 12×16.dp, радиус 12.dp —
 * концентрические радиусы: плашка уже карточки, не выдумываем второй радиус).
 * Текст «(+0 ❤️)» и «не получилось заработать жизнь» УДАЛЁН полностью; оранжевая
 * карточка 0xFFFFA726 больше не используется (SPEC §9: #FFA726 — только индикаторы).
 * Кнопки «Заново»/«На карту» ≥ 48.dp, spacedBy(12.dp). Scrim оверлея центрирует диалог
 * (AC-DLG3, регресс FEAT-06 AC-B1 цел).
 */
@Composable
fun DrawDialog(
    onIntent: (UiIntent) -> Unit
) {
    val configuration = LocalConfiguration.current
    val isLandscape = configuration.screenWidthDp > configuration.screenHeightDp
    
    Card(
        modifier = Modifier
            .wrapContentSize()
            .padding(if (isLandscape) 16.dp else 24.dp)
            .testTag(UiTags.DIALOG_DRAW),
        // Тот же цвет карточки, что у WinDialog (единый стиль диалогов результата)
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
                text = "Ничья!",
                color = Color.White,
                fontSize = 32.sp,
                fontWeight = FontWeight.ExtraBold,
                textAlign = TextAlign.Center,
                maxLines = 1
            )
            Spacer(modifier = Modifier.height(6.dp))
            Text(
                text = "Силы оказались равны",
                color = SecondaryText,
                fontSize = 16.sp,
                fontWeight = FontWeight.SemiBold,
                textAlign = TextAlign.Center
            )
            Spacer(modifier = Modifier.height(20.dp))
            // Аналог WIN_BONUS_PLATE: тёмная контрастная плашка, сердце #FF5252 + «Жизни сохранены»
            Surface(
                modifier = Modifier
                    .heightIn(min = 48.dp)
                    .testTag(UiTags.DRAW_NEUTRAL_PLATE),
                color = CardDark,
                shape = RoundedCornerShape(12.dp),
                border = BorderStroke(1.dp, Color(0x59FFFFFF))
            ) {
                Row(
                    modifier = Modifier.padding(horizontal = 16.dp, vertical = 12.dp),
                    verticalAlignment = Alignment.CenterVertically,
                    horizontalArrangement = Arrangement.spacedBy(8.dp)
                ) {
                    Image(
                        painter = painterResource(id = io.github.figrov.tictactoe.R.drawable.heart),
                        contentDescription = "Жизни сохранены",
                        colorFilter = ColorFilter.tint(WinRed),
                        modifier = Modifier.size(26.dp)
                    )
                    Text(
                        text = "Жизни сохранены",
                        color = Color.White,
                        fontSize = 18.sp,
                        fontWeight = FontWeight.ExtraBold
                    )
                }
            }
            Spacer(modifier = Modifier.height(24.dp))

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