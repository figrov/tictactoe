package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.storage.RatingStorage
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-12 (AC-POLISH-02, SPEC §3) — юнит-тесты просмотра доски при поражении:
 * [UiIntent.DismissLossDialog] поднимает флаг только на поражении, флаг переживает
 * поворот через SavedStateHandle и сбрасывается при запуске уровня, рематче и
 * выходе на карту. Статус-текст «Поражение. Бот собрал линию.» — anti-ui-slop.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat12CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    private class FakeRatingStorage : RatingStorage {
        private var current = io.github.figrov.tictactoe.domain.model.RatingStats()
        override fun load() = current
        override fun save(stats: io.github.figrov.tictactoe.domain.model.RatingStats) {
            current = stats
        }
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private fun vm(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        storage: RatingStorage = FakeRatingStorage()
    ) = CampaignViewModel(
        savedStateHandle = savedStateHandle,
        botEngine = BotEngine(Random(0)),
        botDispatcher = dispatcher,
        botDelayMs = 0L,
        ratingStorage = storage,
        quoteRandom = Random(42),
        levelClock = { 0L }
    )

    /**
     * Состояние «поражение на уровне 1»: бот (O) собрал линию 0-1-2, игрок — X,
     * жизни остались (lives = 2 по умолчанию), экран игрового поля.
     */
    private fun lossHandle(lives: Int = 2): SavedStateHandle {
        val board = Array(9) { CellState.EMPTY.name }
        board[0] = CellState.O.name
        board[1] = CellState.O.name
        board[2] = CellState.O.name
        board[3] = CellState.X.name
        board[4] = CellState.X.name
        return SavedStateHandle(
            mapOf(
                "campaign.lives" to lives,
                "campaign.currentLevel" to 1,
                "game.board" to board,
                "game.statusType" to "win",
                "game.winner" to "O",
                "game.winLine" to intArrayOf(0, 1, 2),
                "game.mode" to "PVE",
                "game.difficulty" to "EASY",
                "game.playerSide" to "X",
                "game.currentScreen" to "GameBoard",
                "game.selectedLevel" to 1,
                "game.xMoves" to intArrayOf(3, 4),
                "game.oMoves" to intArrayOf(0, 1, 2)
            )
        )
    }

    @Test
    fun `DismissLossDialog поднимает флаг только на поражении и меняет статус-текст`() = runTest(dispatcher) {
        val model = vm(lossHandle())
        assertTrue(model.uiState.value.isLossScreen, "Бот победил — это поражение")
        assertFalse(model.uiState.value.isLossDialogDismissed, "До интента диалог виден")

        model.onIntent(UiIntent.DismissLossDialog)

        assertTrue(model.uiState.value.isLossDialogDismissed, "Флаг «посмотреть поле» поднят")
        assertEquals(
            "Поражение. Бот собрал линию.",
            model.uiState.value.statusText,
            "Статус объясняет итог на доске (anti-ui-slop)"
        )
    }

    @Test
    fun `DismissLossDialog — no-op при победе игрока`() = runTest(dispatcher) {
        val handle = lossHandle().apply { set("game.winner", "X") }
        val model = vm(handle)
        assertFalse(model.uiState.value.isLossScreen, "Победа игрока — не поражение")

        model.onIntent(UiIntent.DismissLossDialog)

        assertFalse(model.uiState.value.isLossDialogDismissed, "Флаг не поднимается на победе")
    }

    @Test
    fun `флаг переживает поворот экрана через SavedStateHandle`() = runTest(dispatcher) {
        val handle = lossHandle(lives = 2)
        val first = vm(handle)
        first.onIntent(UiIntent.DismissLossDialog)
        assertTrue(first.uiState.value.isLossDialogDismissed)

        // «Поворот»: новый VM с тем же handle — доска и флаг восстанавливаются
        val restored = vm(handle)
        assertTrue(restored.uiState.value.isLossDialogDismissed, "AC-POLISH-02b: диалог не возвращается")
        assertTrue(restored.uiState.value.isLossScreen, "Состояние партии (линия бота) не потеряно")
        val win = restored.uiState.value.status as GameStatus.Win
        assertEquals(listOf(0, 1, 2), win.winningLine, "WinLineOverlay продолжит рисовать линию бота")
        assertEquals(2, restored.uiState.value.campaignState.lives)
    }

    @Test
    fun `рематч сбрасывает флаг и перезапускает уровень`() = runTest(dispatcher) {
        val model = vm(lossHandle(lives = 2))
        model.onIntent(UiIntent.DismissLossDialog)
        assertTrue(model.uiState.value.isLossDialogDismissed)

        model.onIntent(UiIntent.Rematch)

        assertFalse(model.uiState.value.isLossDialogDismissed, "AC-POLISH-02d: «Заново» сбрасывает флаг")
        assertTrue(model.uiState.value.status is GameStatus.Playing, "Уровень перезапущен")
        assertEquals(Player.X, (model.uiState.value.status as GameStatus.Playing).currentPlayer)
    }

    @Test
    fun `выход на карту сбрасывает флаг`() = runTest(dispatcher) {
        val model = vm(lossHandle())
        model.onIntent(UiIntent.DismissLossDialog)
        assertTrue(model.uiState.value.isLossDialogDismissed)

        model.onIntent(UiIntent.CampaignBackToMap)

        assertFalse(model.uiState.value.isLossDialogDismissed, "AC-POLISH-02d: «На карту» сбрасывает флаг")
        assertEquals(GameScreen.CampaignMap, model.uiState.value.currentScreen)
    }

    @Test
    fun `выбор уровня на карте сбрасывает флаг`() = runTest(dispatcher) {
        val model = vm(lossHandle(lives = 3))
        model.onIntent(UiIntent.DismissLossDialog)
        assertTrue(model.uiState.value.isLossDialogDismissed)

        model.onIntent(UiIntent.CampaignLevelSelect(2))

        assertFalse(model.uiState.value.isLossDialogDismissed, "Запуск уровня сбрасывает флаг")
        assertTrue(model.uiState.value.status is GameStatus.Playing)
    }

    @Test
    fun `PlayCurrentLevel сбрасывает флаг`() = runTest(dispatcher) {
        val model = vm(lossHandle(lives = 3))
        model.onIntent(UiIntent.DismissLossDialog)
        assertTrue(model.uiState.value.isLossDialogDismissed)

        model.onIntent(UiIntent.CampaignPlayCurrent)

        assertFalse(model.uiState.value.isLossDialogDismissed, "«Играть» с карты сбрасывает флаг")
        assertTrue(model.uiState.value.status is GameStatus.Playing)
    }

    @Test
    fun `поражение при lives equals 0 — флаг сбрасывается, Rematch работает на уровне VM`() = runTest(dispatcher) {
        // UI не показывает «Заново» при lives == 0 (анти-мёртвая-кнопка, AC-POLISH-02c),
        // но если интент всё же пришёл — состояние остаётся консистентным.
        val model = vm(lossHandle(lives = 0))
        model.onIntent(UiIntent.DismissLossDialog)
        assertTrue(model.uiState.value.isLossDialogDismissed)

        model.onIntent(UiIntent.Rematch)

        assertFalse(model.uiState.value.isLossDialogDismissed)
        assertEquals(0, model.uiState.value.campaignState.lives, "Жизни не восстанавливаются рематчем")
    }
}