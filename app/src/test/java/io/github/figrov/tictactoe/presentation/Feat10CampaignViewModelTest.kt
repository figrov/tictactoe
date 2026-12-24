package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.engine.LevelOutcome
import io.github.figrov.tictactoe.domain.engine.RatingEngine
import io.github.figrov.tictactoe.domain.model.CellState
import io.github.figrov.tictactoe.domain.model.GameStatus
import io.github.figrov.tictactoe.domain.model.Player
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.github.figrov.tictactoe.domain.storage.RatingStorage
import io.mockk.every
import io.mockk.mockk
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.resetMain
import kotlinx.coroutines.test.runTest
import kotlinx.coroutines.test.setMain
import org.junit.jupiter.api.AfterEach
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.BeforeEach
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-10 (SPEC §3–§4) — юнит-тесты: «честный 0» в рейтинге (AC-01),
 * персональное имя (диалог + поворот + перезапуск), bestCampaignScore при 7/7,
 * фиксация серии при поражении с 0 жизней, таймер переживает поворот,
 * сброс текущей серии при NewCampaign/ResetCampaign с сохранением вечных полей.
 *
 * Все зависимости (хранилище, Random, часы, диспетчер) — через конструктор:
 * никаких статических синглтонов и System.currentTimeMillis.
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat10CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        Dispatchers.resetMain()
    }

    private class FakeRatingStorage(initial: RatingStats = RatingStats()) : RatingStorage {
        var saved: RatingStats? = null
        private var current = initial
        override fun load(): RatingStats = current
        override fun save(stats: RatingStats) {
            current = stats
            saved = stats
        }
    }

    private fun vm(
        savedStateHandle: SavedStateHandle = SavedStateHandle(),
        botEngine: BotEngine = BotEngine(Random(0)),
        delayMs: Long = 0L,
        storage: RatingStorage = FakeRatingStorage(),
        quoteRandom: Random = Random(42),
        clock: () -> Long = { 0L }
    ) = CampaignViewModel(
        savedStateHandle = savedStateHandle,
        botEngine = botEngine,
        botDispatcher = dispatcher,
        botDelayMs = delayMs,
        ratingStorage = storage,
        quoteRandom = quoteRandom,
        levelClock = clock
    )

    private fun mockBot(vararg moves: Int): BotEngine {
        val bot = mockk<BotEngine>()
        every { bot.chooseMove(any(), any(), any(), any(), any(), any()) } answers {
            val board = arg<List<CellState>>(0)
            val availableMoves = board.indices.filter { board[it] == CellState.EMPTY }
            moves.filter { it in availableMoves }.firstOrNull() ?: availableMoves.firstOrNull()
        }
        return bot
    }

    // ===== AC-01: «честный 0» при нулевом счёте =====

    @Test
    fun `AC-01 новый игрок видит честный 0 и приглашение сыграть`() = runTest(dispatcher) {
        val storage = FakeRatingStorage(RatingStats(playerName = "Петрович"))
        val model = vm(storage = storage, clock = { 0L })
        model.onIntent(UiIntent.ShowRating)
        advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.showRatingScreen, "Имя задано — рейтинг открыт сразу")
        assertEquals(0, state.rating.totalScore)
        assertEquals("0%", state.ratingPercentileText, "НИКАКОГО «Вы лучше 5%» при нуле")
        assertEquals(
            RatingEngine.HONEST_ZERO_HINT,
            state.ratingHonestHint,
            "Текст «Сыграй первую партию, чтобы попасть в рейтинг»"
        )
        assertEquals("Рейтинг: Петрович", state.ratingTitleText, "Персональный заголовок (SPEC §3.1)")
    }

    @Test
    fun `отрицательный счёт после поражений тоже честный ноль`() {
        // FEAT-10-FIX: totalScore >= 0 (coerceAtLeast(0)) — «−300 очков» в UI не светится (SPEC §3.2)
        val stats = RatingStats(losses = 2, playerName = "Кузьмич")
        assertEquals(0, stats.totalScore, "Skvoznoy schet koertsitsya v 0")
        assertTrue(RatingEngine.isHonestZero(stats.totalScore, stats.clearedLevels, stats.losses))
        assertEquals("0%", RatingEngine.honestPercentileText(stats.totalScore, stats.clearedLevels, stats.losses))
    }

    // ===== SPEC §3.1: диалог имени =====

    @Test
    fun `первый вход в рейтинг открывает диалог имени, сохранение задаёт имя и открывает рейтинг`() =
        runTest(dispatcher) {
            val storage = FakeRatingStorage()
            val model = vm(storage = storage, clock = { 0L })

            model.onIntent(UiIntent.ShowRating)
            advanceUntilIdle()
            val dialogState = model.uiState.value
            assertTrue(dialogState.showNameDialog, "Имя пусто — диалог «Как тебя зовут?»")
            assertFalse(dialogState.showRatingScreen, "Рейтинг ещё закрыт")

            model.onIntent(UiIntent.SavePlayerName("  Петрович  "))
            advanceUntilIdle()
            val afterSave = model.uiState.value
            assertEquals("Петрович", afterSave.rating.playerName, "Имя тримится")
            assertFalse(afterSave.showNameDialog)
            assertTrue(afterSave.showRatingScreen, "После ввода имени рейтинг открывается")
            assertEquals("Петрович", storage.saved!!.playerName, "Имя персистит в хранилище")
        }

    @Test
    fun `пропуск диалога имени даёт дефолт Игрок`() = runTest(dispatcher) {
        val storage = FakeRatingStorage()
        val model = vm(storage = storage, clock = { 0L })
        model.onIntent(UiIntent.ShowRating)
        model.onIntent(UiIntent.SkipPlayerName)
        advanceUntilIdle()
        val state = model.uiState.value
        assertEquals(CampaignUiState.DEFAULT_PLAYER_NAME, state.rating.playerName)
        assertFalse(state.showNameDialog)
        assertTrue(state.showRatingScreen)
    }

    @Test
    fun `имя, рекорд и история серий переживают поворот через SavedStateHandle`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val storage = FakeRatingStorage(
            RatingStats(playerName = "Тест", bestCampaignScore = 5000, campaignHistory = listOf(5000, 7300))
        )
        val model = vm(savedStateHandle = handle, storage = storage, clock = { 0L })
        // Любое значимое событие пишет состояние в handle
        model.onIntent(UiIntent.ToggleSound)

        val restored = vm(savedStateHandle = handle, storage = storage, clock = { 0L })
        val rating = restored.uiState.value.rating
        assertEquals("Тест", rating.playerName, "Имя переживает поворот")
        assertEquals(5000, rating.bestCampaignScore, "Рекорд переживает поворот")
        assertEquals(listOf(5000, 7300), rating.campaignHistory, "История серий переживает поворот")
    }

    // ===== SPEC §3.3: bestCampaignScore и фиксация серии =====

    @Test
    fun `полная победа 7-7 фиксирует серию в историю и обновляет рекорд`() = runTest(dispatcher) {
        // Кампания с пройденными L1–L6 и текущим L7: победа закрывает серию 7/7
        val handle = SavedStateHandle(
            mapOf(
                "campaign.lives" to 3,
                "campaign.currentLevel" to 7,
                "campaign.completedLevels" to intArrayOf(1, 2, 3, 4, 5, 6),
                "game.board" to Array(121) { CellState.EMPTY.name },
                "game.statusType" to "playing",
                "game.currentPlayer" to "X",
                "game.mode" to "PVE",
                "game.difficulty" to "UNBEATABLE",
                "game.selectedLevel" to 7,
                "game.playerSide" to "X",
                "game.movesMade" to 0,
                "game.levelElapsedSec" to 0,
                "rating.bestScores" to "1:650,2:700,3:925,4:1175,5:1300,6:1400"
            )
        )
        val storage = FakeRatingStorage()
        // Ходы бота — в безопасной центральной зоне 11×11 (rows/cols 3..7):
        // 100..104 лежат на row 9 и триггерили бы расширение Гомоку 11→15 (FEAT-07 AC-G2)
        val model = vm(savedStateHandle = handle, botEngine = mockBot(69, 70, 71, 72, 73), storage = storage, clock = { 0L })

        // X собирает ряд 58..62 (row 5 — вдали от края, расширение Гомоку не нужно)
        listOf(58, 59, 60, 61, 62).forEach {
            model.onIntent(UiIntent.CellClicked(it)); advanceUntilIdle()
        }

        val state = model.uiState.value
        assertTrue(
            state.status is GameStatus.Win,
            "status=${state.status}, filled=${state.board.count { it != CellState.EMPTY }}, " +
                "xMoves=${state.xMoves}, oMoves=${state.oMoves}, locked=${state.isBoardLocked}"
        )
        assertEquals(Player.X, (state.status as GameStatus.Win).winner)
        assertEquals(7, state.campaignState.completedLevels.size, "Серия закрыта 7/7")
        // 6150 (L1–L6) + 2900 (L7: 2100 + 150 кэп скорости + 450 жизни + 200 победа) = 9050
        assertEquals(9050, state.rating.totalScore)
        assertEquals(listOf(9050), state.rating.campaignHistory, "Серия записана в историю (SPEC §3.3)")
        assertEquals(9050, state.rating.bestCampaignScore, "Рекорд обновлён")

        // Новая кампания: серия сброшена, рекорд и история — вечные
        model.onIntent(UiIntent.NewCampaign)
        val fresh = model.uiState.value
        assertEquals(0, fresh.rating.totalScore, "Очки текущей серии обнулены")
        assertEquals(9050, fresh.rating.bestCampaignScore, "Рекорд НЕ сбрасывается")
        assertEquals(listOf(9050), fresh.rating.campaignHistory, "История серий НЕ сбрасывается")
    }

    @Test
    fun `поражение с нулём жизней фиксирует провальную серию в историю`() = runTest(dispatcher) {
        // 1 жизнь — поражение бота обнуляет кампанию → серия фиксируется
        val handle = SavedStateHandle(
            mapOf(
                "campaign.lives" to 1,
                "campaign.currentLevel" to 1,
                "game.board" to Array(9) { CellState.EMPTY.name },
                "game.statusType" to "playing",
                "game.currentPlayer" to "X",
                "game.mode" to "PVE",
                "game.difficulty" to "EASY",
                "game.selectedLevel" to 1,
                "game.playerSide" to "X",
                "game.movesMade" to 0,
                "game.levelElapsedSec" to 0
            )
        )
        val storage = FakeRatingStorage()
        val model = vm(savedStateHandle = handle, botEngine = mockBot(0, 1, 2), storage = storage, clock = { 0L })

        // X ходит 3,5,6 — бот закрывает ряд 0,1,2
        model.onIntent(UiIntent.CellClicked(3)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(5)); advanceUntilIdle()
        model.onIntent(UiIntent.CellClicked(6)); advanceUntilIdle()

        val state = model.uiState.value
        assertTrue(state.status is GameStatus.Win)
        assertEquals(Player.O, (state.status as GameStatus.Win).winner)
        assertEquals(0, state.campaignState.lives, "Жизни кончились")
        // FEAT-10-FIX: totalScore >= 0 — провальный −150 коэрсится в честный 0 и в историю серии
        assertEquals(0, state.rating.totalScore, "Штраф −150 коэрсится: totalScore не уходит в минус")
        assertEquals(listOf(0), state.rating.campaignHistory, "Провальная серия зафиксирована (SPEC §3.3)")
        assertEquals(0, state.rating.bestCampaignScore, "Рекорд не становится отрицательным")
    }

    // ===== SPEC §4.1: таймер переживает поворот =====

    @Test
    fun `AC-01 таймер переживает поворот — первый TimerTick не обнуляет время`() = runTest(dispatcher) {
        val handle = SavedStateHandle(
            mapOf(
                "campaign.lives" to 3,
                "campaign.currentLevel" to 2,
                "game.board" to Array(9) { CellState.EMPTY.name },
                "game.statusType" to "playing",
                "game.currentPlayer" to "X",
                "game.mode" to "PVE",
                "game.difficulty" to "EASY",
                "game.selectedLevel" to 2,
                "game.playerSide" to "X",
                "game.movesMade" to 1,
                "game.levelElapsedSec" to 95
            )
        )
        val model = vm(savedStateHandle = handle, clock = { 0L })
        assertEquals(95, model.uiState.value.levelElapsedSec, "Восстановлено из SavedStateHandle")

        // Первый TimerTick после поворота — время НЕ обнуляется (LevelTimer инициализирован из handle)
        model.onIntent(UiIntent.TimerTick)
        assertEquals(95, model.uiState.value.levelElapsedSec, "SPEC §4.1: таймер не сбрасывается поворотом")

        // Второй «поворот» — новое состояние того же handle сохраняет 95
        model.onIntent(UiIntent.ToggleSound)
        val restored = vm(savedStateHandle = handle, clock = { 0L })
        assertEquals(95, restored.uiState.value.levelElapsedSec)
        model.onIntent(UiIntent.TimerTick)
        assertEquals(95, restored.uiState.value.levelElapsedSec)
    }

    // ===== SPEC §3.3: ResetCampaign сбрасывает серию, рекорд живёт =====

    @Test
    fun `ResetCampaign обнуляет текущую серию и сохраняет рекорд с историей`() = runTest(dispatcher) {
        val storage = FakeRatingStorage(
            RatingStats(
                levelBestScores = mapOf(1 to 1050),
                losses = 1,
                playerName = "Бондарев",
                bestCampaignScore = 8200,
                campaignHistory = listOf(8200, 3100)
            )
        )
        val model = vm(storage = storage, clock = { 0L })
        assertEquals(900, model.uiState.value.rating.totalScore, "1050 − 150 = 900 до сброса")

        model.onIntent(UiIntent.ResetCampaign)
        val state = model.uiState.value
        assertEquals(0, state.rating.totalScore, "Очки серии обнулены")
        assertEquals(0, state.rating.losses)
        assertTrue(state.rating.levelBestScores.isEmpty())
        assertEquals("Бондарев", state.rating.playerName)
        assertEquals(8200, state.rating.bestCampaignScore)
        assertEquals(listOf(8200, 3100), state.rating.campaignHistory)
        assertNotNull(storage.saved)
    }

    // ===== SPEC §4.3: «Бот думает…» =====

    @Test
    fun `статус Бот думает при isBotThinking`() = runTest(dispatcher) {
        val handle = SavedStateHandle(
            mapOf(
                "campaign.lives" to 3,
                "game.board" to Array(9) { CellState.EMPTY.name },
                "game.statusType" to "playing",
                "game.currentPlayer" to "O",
                "game.mode" to "PVE",
                "game.difficulty" to "EASY",
                "game.selectedLevel" to 1,
                "game.playerSide" to "X",
                "game.locked" to true,
                "game.movesMade" to 0
            )
        )
        val model = vm(savedStateHandle = handle, delayMs = 5_000L, clock = { 0L })
        // Задержка бота 5с не выиграна (advanceUntilIdle НЕ вызываем) — партия «на паузе ИИ»
        assertTrue(model.uiState.value.isBotThinking)
        assertEquals("Бот думает…", model.uiState.value.statusText, "SPEC §4.3: явный статус паузы ИИ")
        model.onIntent(UiIntent.CampaignBackToMap) // отмена корутины бота, чистим за тестом
    }

    // ===== SPEC §3.4: фразы — исчерпанный тир остаётся в своём тире =====

    @Test
    fun `фалбэк фраз не переключает новичка в чужой тир`() {
        // 450 очков → 12.2% → Tier 1; все 10 фраз тира в окне — выбор строго из 0..9
        val percentile = RatingEngine.percentile(450)
        val tier = RatingEngine.tierForPercentile(percentile)
        assertEquals(1, tier)
        val selector = io.github.figrov.tictactoe.domain.engine.PhraseSelector(Random(5))
        val window = (0..9).toList() + listOf(45, 46, 47)
        repeat(15) {
            val selection = selector.select(tier, window)
            assertTrue(selection.index in 0..9, "Tier 1 не покидается, получен ${selection.index}")
        }
        // Опечатка SPEC §3.4 исправлена
        assertTrue(
            io.github.figrov.tictactoe.domain.engine.QuoteDatabase.quotes.none { it.contains("Ботучка") },
            "Фраза «Ботучка научится» заменена на «Бот научится»"
        )
    }
}