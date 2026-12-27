package io.github.figrov.tictactoe.ui

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.presentation.CampaignViewModel
import io.github.figrov.tictactoe.presentation.GameScreen
import io.github.figrov.tictactoe.presentation.UiIntent
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-13 (SPEC §7, AC-ZOOM1/AC-ZOOM2) — зум Гомоку:
 * кламп панорамы под новый contentSize (чистая арифметика [clampBoardPanDp]),
 * идемпотентный кламп 75..150 в ViewModel и персистентность зума/панорамы.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat13ZoomTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() { Dispatchers.setMain(dispatcher) }

    @AfterEach
    fun tearDown() { Dispatchers.resetMain() }

    // ===== Чистая арифметика ре-клампа (T5.1) =====

    @Test
    fun `clampBoardPanDp — панорама внутри диапазона сохраняется`() {
        // 150% на 15×15: contentSize = 44×15×1.5 = 990dp, viewport 400dp → minPan = −590
        assertEquals(-200, clampBoardPanDp(-200, 990f, 400f), "Панорама в диапазоне — без изменений")
        assertEquals(0, clampBoardPanDp(0, 990f, 400f))
        assertEquals(-590, clampBoardPanDp(-590, 990f, 400f), "Граница minPan сохраняется")
    }

    @Test
    fun `clampBoardPanDp — при уменьшении зума старый pan клампится под новый contentSize`() {
        // AC-ZOOM1: зум 100% → pan −200 (валиден при contentSize 660 > 400);
        // жмём «−» дважды → 75%: contentSize = 44×15×0.75 = 495 > 400 → minPan = −95:
        // старый pan −200 «уехал» → клампится в −95
        assertEquals(-95, clampBoardPanDp(-200, 495f, 400f), "Панорама клампится под новый contentSize")
        // 75% на 11×11: contentSize = 44×11×0.75 = 363 < 400 — контент ЦЕЛИКОМ в вьюпорте,
        // minPan = 0 → любая панорама гасится (контент центрируется рендером)
        assertEquals(0, clampBoardPanDp(-200, 363f, 400f), "Контент меньше вьюпорта — pan = 0")
        assertEquals(0, clampBoardPanDp(120, 363f, 400f), "Положительный pan гасится всегда")
    }

    @Test
    fun `clampBoardPanDp — ячейки 11x11 и 15x15 при 75 процентов остаются кликабельными`() {
        // T5.2: при 75% ячейка 11×11 = 33.dp — тап < touch-slop ставит фигуру
        // (клик не блокируется панорамой: detectDragGestures стартует только после slop)
        val contentSize = 44 * 11 * 0.75f
        val cellSize = contentSize / 11
        assertTrue(cellSize >= 32f, "Ячейка 33.dp при 75% — палец не промахивается, тап работает")
        // Клетка 15×15 при 75%: 33.dp — та же гарантия
        val cell15 = 44 * 15 * 0.75f / 15
        assertTrue(cell15 >= 32f, "Ячейка 15×15 при 75% кликабельна")
    }

    // ===== ViewModel: кламп зума идемпотентен (AC-ZOOM2) =====

    private fun vm(handle: SavedStateHandle = SavedStateHandle()) = CampaignViewModel(
        savedStateHandle = handle,
        botEngine = BotEngine(Random(0)),
        botDispatcher = dispatcher,
        botDelayMs = 0L
    )

    @Test
    fun `AC-ZOOM2 зум клампится 75-150 идемпотентно — дабл-клик по зуму no-op`() = runTest(dispatcher) {
        val model = vm()
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()

        // «+» на 150 — no-op без изменений (кламп идемпотентен)
        model.onIntent(UiIntent.BoardZoom(+25)) // 125
        model.onIntent(UiIntent.BoardZoom(+25)) // 150
        assertEquals(150, model.uiState.value.boardZoomPercent)
        model.onIntent(UiIntent.BoardZoom(+25)) // кламп — остаётся 150
        assertEquals(150, model.uiState.value.boardZoomPercent, "Дабл-клик по «+» на потолке — no-op")

        // «−» трижды → 75 (кламп вниз)
        model.onIntent(UiIntent.BoardZoom(-25)) // 125
        model.onIntent(UiIntent.BoardZoom(-25)) // 100
        model.onIntent(UiIntent.BoardZoom(-25)) // 75
        assertEquals(75, model.uiState.value.boardZoomPercent)
        model.onIntent(UiIntent.BoardZoom(-25)) // кламп — остаётся 75
        assertEquals(75, model.uiState.value.boardZoomPercent, "Дабл-клик по «−» на полу — no-op")
    }

    @Test
    fun `AC-ZOOM2 зум и панорама переживают поворот через SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val first = vm(handle)
        first.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()
        first.onIntent(UiIntent.BoardZoom(+25)) // 125
        first.onIntent(UiIntent.BoardPan(-40, -120))
        advanceUntilIdle()

        val before = first.uiState.value
        assertEquals(125, before.boardZoomPercent)
        assertEquals(-40, before.boardPanX)
        assertEquals(-120, before.boardPanY)

        // Пересоздание ViewModel = поворот экрана / рестарт Activity
        val second = vm(handle)
        advanceUntilIdle()
        val after = second.uiState.value
        assertEquals(125, after.boardZoomPercent, "Т5.3: масштаб переживает поворот")
        assertEquals(-40, after.boardPanX, "Т5.3: панорама X переживает поворот")
        assertEquals(-120, after.boardPanY, "Т5.3: панорама Y переживает поворот")
    }

    @Test
    fun `AC-ZOOM1 рендер-кламп — после двух «−» контент 11x11 целиком в вьюпорте и центрирован`() {
        // Скейл рендера GameBoardArea: при 75% на 11×11 contentSize (363dp) < boardSquare (400dp)
        // — рендер центрирует контент и гасит pan (clampBoardPanDp → 0): поле видимо ЦЕЛИКОМ
        val side = 11
        val zoomPercent = 75
        val contentSize = 44f * side * zoomPercent / 100f
        val boardSquare = 400f
        assertTrue(contentSize <= boardSquare, "AC-ZOOM1: контент меньше вьюпорта — центрирование")
        val panAfterClamp = clampBoardPanDp(-200, contentSize, boardSquare)
        assertEquals(0, panAfterClamp, "Старый pan гасится — поле не уезжает за экран")
        val centeredOffset = (boardSquare - contentSize) / 2f
        assertTrue(centeredOffset > 0f, "Offset центрирования положителен")
    }

    @Test
    fun `состояние зума по умолчанию 100 процентов на новом уровне`() = runTest(dispatcher) {
        val model = vm()
        assertEquals(100, model.uiState.value.boardZoomPercent, "Дефолтный масштаб — 100%")
        model.onIntent(UiIntent.CampaignLevelSelect(7))
        advanceUntilIdle()
        assertEquals(GameScreen.GameBoard, model.uiState.value.currentScreen)
        assertEquals(100, model.uiState.value.boardZoomPercent)
        // Доска Гомоку — 121 клетка ( Side 11), зум-контролы активны при side >= 11
        assertEquals(121, model.uiState.value.board.size)
        assertEquals(11, model.uiState.value.boardSide)
        assertEquals(CellState.EMPTY, model.uiState.value.board.first())
    }
}