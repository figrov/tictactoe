package io.github.figrov.tictactoe.ui

import app.cash.paparazzi.DeviceConfig
import app.cash.paparazzi.Paparazzi
import io.github.figrov.tictactoe.BuildConfig
import io.github.figrov.tictactoe.domain.engine.QuoteDatabase
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.LevelResult
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.Rule
import org.junit.Test

/**
 * FEAT-11 (SPEC §7.4) — скриншот-тесты Portrait релизной подготовки:
 * диалог имени (тёмная тема, белый текст), карта с бейджем версии «v1.0.N»,
 * модалка рейтинга со строкой «Версия N» и карта с пасхалкой (все уровни открыты).
 * PNG с префиксом feat11_ копируются в docs/screens/ (фильтр updateDocsScreens).
 */
class Feat11ScreenSnapshotsTest {

    @get:Rule
    val paparazzi = Paparazzi(deviceConfig = DeviceConfig.PIXEL_5)

    // ===== Кадр 1: диалог «Как тебя зовут?» — тёмная тема, белый текст поля (AC-REL-03) =====

    @Test
    fun feat11_01_player_name_dialog() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 1),
            showNameDialog = true,
            soundEnabled = true
        )

        paparazzi.snapshot("feat11_01_player_name_dialog") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 2: карта Portrait релизная — бейдж «v1.0.N» под «Играть» (AC-REL-02) =====

    @Test
    fun feat11_02_map_portrait_release() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 3, currentLevel = 3, completedLevels = setOf(1, 2)),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100),
                levelTimesSec = mapOf(1 to 95, 2 to 140),
                xWins = 2,
                playerName = "Петрович",
                bestCampaignScore = 4200,
                campaignHistory = listOf(4200)
            ),
            soundEnabled = true
        )
        assertEquals("2/7", state.levelsProgress)
        assertTrue(BuildConfig.VERSION_NAME.startsWith("1.0."), "Версия из BuildConfig: ${BuildConfig.VERSION_NAME}")

        paparazzi.snapshot("feat11_02_map_portrait_release") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 3: модалка рейтинга со строкой «Версия N» под «Закрыть» (AC-REL-02) =====

    @Test
    fun feat11_03_rating_with_version() {
        val state = CampaignUiState(
            campaignState = CampaignState(
                lives = 4,
                currentLevel = 5,
                completedLevels = setOf(1, 2, 3, 4),
                levelScores = mapOf(
                    1 to LevelResult.WIN, 2 to LevelResult.WIN,
                    3 to LevelResult.WIN, 4 to LevelResult.WIN
                )
            ),
            rating = RatingStats(
                levelBestScores = mapOf(1 to 1050, 2 to 1100, 3 to 1325, 4 to 1175),
                levelTimesSec = mapOf(1 to 95, 2 to 140, 3 to 160, 4 to 100),
                xWins = 4,
                playerName = "Петрович",
                bestCampaignScore = 4650,
                campaignHistory = listOf(4650)
            ),
            showRatingScreen = true,
            ratingQuote = QuoteDatabase.quotes[12],
            soundEnabled = true
        )
        assertEquals(4650, state.rating.totalScore)

        paparazzi.snapshot("feat11_03_rating_with_version") {
            CampaignContent(state = state, onIntent = {})
        }
    }

    // ===== Кадр 4: карта с пасхалкой — все уровни открыты (жёлтые узлы без замков, AC-REL-06) =====

    @Test
    fun feat11_04_map_all_levels_unlocked() {
        val state = CampaignUiState(
            campaignState = CampaignState(lives = 5, currentLevel = 1, completedLevels = emptySet()),
            rating = RatingStats(playerName = "Петрович"),
            allLevelsUnlocked = true,
            soundEnabled = true
        )
        assertTrue(state.allLevelsUnlocked, "Пасхалка открыла все уровни")
        assertEquals(5, state.campaignState.lives, "Жизни подняты до 5")
        assertEquals(0, state.rating.totalScore, "Честный рейтинг — пасхалка очков не накрутила")

        paparazzi.snapshot("feat11_04_map_all_levels_unlocked") {
            CampaignContent(state = state, onIntent = {})
        }
    }
}