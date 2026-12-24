package io.github.figrov.tictactoe.presentation

import androidx.lifecycle.SavedStateHandle
import io.github.figrov.tictactoe.domain.audio.SoundEvent
import io.github.figrov.tictactoe.domain.audio.SoundPlayer
import io.github.figrov.tictactoe.domain.engine.BotEngine
import io.github.figrov.tictactoe.domain.storage.InMemoryRatingStorage
import io.github.figrov.tictactoe.domain.storage.RatingStorage
import io.github.figrov.tictactoe.domain.model.RatingStats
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
 * FEAT-11 S5 (SPEC §3.2/§7.2) — юнит-тесты пасхалки «открыть все уровни»:
 * активация интента (флаг + жизни ≥ 5 + L7_FINALE), идемпотентность,
 * сохранность [CampaignUiState.allLevelsUnlocked] при повороте (SavedStateHandle)
 * и ОТСУТСТВИЕ накрутки rating.totalScore (честный рейтинг, anti-ui-slop).
 */
@OptIn(ExperimentalCoroutinesApi::class)
class Feat11CampaignViewModelTest {

    private val dispatcher = StandardTestDispatcher()

    /** Записывающий плеер: ловит SoundEvent для проверок L7_FINALE. */
    private class RecordingSoundPlayer : SoundPlayer {
        val events = mutableListOf<SoundEvent>()
        override fun play(event: SoundEvent) {
            events.add(event)
        }
    }

    private class FakeRatingStorage(initial: RatingStats = RatingStats()) : RatingStorage {
        private var current = initial
        override fun load(): RatingStats = current
        override fun save(stats: RatingStats) {
            current = stats
        }
    }

    @BeforeEach
    fun setUp() {
        Dispatchers.setMain(dispatcher)
    }

    @AfterEach
    fun tearDown() {
        // Статические провайдеры сбрасываются — изоляция тестов (никаких синглтонов между кейсами)
        CampaignViewModel.soundPlayerProvider = null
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

    @Test
    fun `пасхалка активирует флаг, жизни и финальную фанфару`() = runTest(dispatcher) {
        val player = RecordingSoundPlayer()
        CampaignViewModel.soundPlayerProvider = { player }
        val model = vm()
        assertFalse(model.uiState.value.allLevelsUnlocked, "До интента уровни закрыты")

        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)

        val state = model.uiState.value
        assertTrue(state.allLevelsUnlocked, "Флаг пасхалки поднят")
        assertEquals(5, state.campaignState.lives, "Жизни подняты до maxOf(lives, 5)")
        assertTrue(
            player.events.contains(SoundEvent.L7_FINALE),
            "Фанфары L7_FINALE сыграны, фактически: ${player.events}"
        )
    }

    @Test
    fun `жизни выше пяти не понижаются пасхалкой`() = runTest(dispatcher) {
        val player = RecordingSoundPlayer()
        CampaignViewModel.soundPlayerProvider = { player }
        val handle = SavedStateHandle(mapOf("campaign.lives" to 7))
        val model = vm(savedStateHandle = handle)
        assertEquals(7, model.uiState.value.campaignState.lives)

        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)

        assertEquals(7, model.uiState.value.campaignState.lives, "maxOf(7, 5) = 7 — вниз не опускаем")
        assertTrue(model.uiState.value.allLevelsUnlocked)
    }

    @Test
    fun `идемпотентность — повторный интент не спамит звуком`() = runTest(dispatcher) {
        val player = RecordingSoundPlayer()
        CampaignViewModel.soundPlayerProvider = { player }
        val model = vm()

        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)
        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)
        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)

        val finaleCount = player.events.count { it == SoundEvent.L7_FINALE }
        assertEquals(1, finaleCount, "L7_FINALE ровно один раз — no-op при уже открытых уровнях")
        assertEquals(5, model.uiState.value.campaignState.lives)
    }

    @Test
    fun `пасхалка не накручивает рейтинг — totalScore остаётся честным нулём`() = runTest(dispatcher) {
        val player = RecordingSoundPlayer()
        CampaignViewModel.soundPlayerProvider = { player }
        val storage = FakeRatingStorage(RatingStats(playerName = "Петрович"))
        val model = vm(storage = storage)
        assertEquals(0, model.uiState.value.rating.totalScore)

        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)

        val rating = model.uiState.value.rating
        assertEquals(0, rating.totalScore, "Пасхалка НЕ добавляет очков в сквозной рейтинг")
        assertTrue(rating.levelBestScores.isEmpty(), "levelBestScores пуст — фейковых побед нет")
        assertEquals(0, rating.clearedLevels, "clearedLevels не тронут")
    }

    @Test
    fun `флаг allLevelsUnlocked переживает поворот экрана`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val model = vm(savedStateHandle = handle)

        model.onIntent(UiIntent.UnlockAllLevelsEasterEgg)
        assertTrue(model.uiState.value.allLevelsUnlocked)

        // «Поворот»: новый VM с тем же SavedStateHandle (данные уже в saveState())
        val restored = vm(savedStateHandle = handle)
        assertTrue(
            restored.uiState.value.allLevelsUnlocked,
            "Флаг пасхалка выживает поворот через SavedStateHandle"
        )
        assertEquals(5, restored.uiState.value.campaignState.lives, "Жизни тоже переживают поворот")
    }

    @Test
    fun `без интента флаг остаётся выключенным и при восстановлении`() = runTest(dispatcher) {
        val handle = SavedStateHandle()
        val model = vm(savedStateHandle = handle)
        assertFalse(model.uiState.value.allLevelsUnlocked)

        val restored = vm(savedStateHandle = handle)
        assertFalse(restored.uiState.value.allLevelsUnlocked, "По умолчанию пасхалка выключена")
    }
}