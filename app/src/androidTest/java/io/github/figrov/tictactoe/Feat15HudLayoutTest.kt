package io.github.figrov.tictactoe

import android.app.Activity
import android.content.pm.ActivityInfo
import androidx.compose.ui.test.assertIsDisplayed
import androidx.compose.ui.test.getBoundsInRoot
import androidx.compose.ui.test.junit4.AndroidComposeTestRule
import androidx.compose.ui.test.junit4.createComposeRule
import androidx.compose.ui.test.onNodeWithTag
import androidx.compose.ui.test.onRoot
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.DpRect
import androidx.compose.ui.unit.dp
import androidx.test.ext.junit.runners.AndroidJUnit4
import io.github.figrov.tictactoe.domain.gift.GiftOffer
import io.github.figrov.tictactoe.domain.gift.GiftOfferState
import io.github.figrov.tictactoe.domain.gift.GiftPhase
import io.github.figrov.tictactoe.domain.gift.GiftType
import io.github.figrov.tictactoe.domain.model.CampaignState
import io.github.figrov.tictactoe.domain.model.RatingStats
import io.github.figrov.tictactoe.presentation.CampaignUiState
import io.github.figrov.tictactoe.ui.CampaignContent
import io.github.figrov.tictactoe.ui.UiTags
import org.junit.Assert.assertTrue
import org.junit.Rule
import org.junit.Test
import org.junit.runner.RunWith

/**
 * FEAT-15 (SPEC §4.2, AC-15-07) — Compose UI-тест: кнопка подарка BTN_GIFT_BOX в верхнем HUD.
 *
 * Программная проверка геометрии getBoundsInRoot() в обеих ориентациях (Portrait и Landscape) —
 * без зависимости от Vision/скриншотов. Bounds — в DpRect (dp), порог — ровно 48.dp:
 * 1) все 5 элементов верхнего HUD (блок жизней, прогресс, подарок, звук, рейтинг)
 *    не накладываются друг на друга;
 * 2) каждый интерактивный (подарок/звук/рейтинг) не сжат меньше 48.dp по меньшей оси
 *    (requiredSize(48.dp) — Row не сжимает);
 * 3) элементы полностью внутри экрана (без обрезания краями);
 * 4) порядок в строке HUD: [жизни] … [прогресс] [подарок] [звук] [рейтинг], зазоры ≥ 8.dp;
 * 5) подарок ВНУТРИ верхней карточки (одна строка со звуком, верхняя половина экрана),
 *    а не «висит» на боковом крае (плавающая кнопка FEAT-14 УДАЛЕНА);
 * 6) в IDLE кнопки подарка в дереве НЕТ вовсе (anti-ui-slop: без серых заглушек).
 *
 * Теги — единые константы UiTags (контракт проекта), ничего не выдумано.
 * ui-test-junit4 1.7.3: .activity доступен только на конкретном классе
 * AndroidComposeTestRule — через безопасный cast.
 */
@RunWith(AndroidJUnit4::class)
class Feat15HudLayoutTest {

    @get:Rule
    val composeTestRule = createComposeRule()

    private val minInteractiveSize = 48.dp
    private val minGap = 8.dp
    private val sameRowTolerance = 24.dp

    /** Карта с АКТИВНЫМ предложением подарка — кнопка в HUD рисуется. */
    private val giftState = CampaignUiState(
        campaignState = CampaignState(
            lives = 4,
            currentLevel = 3,
            completedLevels = setOf(1, 2)
        ),
        rating = RatingStats(
            levelBestScores = mapOf(1 to 1050, 2 to 1100),
            playerName = "Петрович"
        ),
        soundEnabled = true,
        giftOfferState = GiftOfferState(
            phase = GiftPhase.ACTIVE,
            offerExpiresAt = 200_000L,
            offer = GiftOffer(GiftType.LIFE_PLUS_2, generatedAt = 0L)
        )
    )

    /** Карта в IDLE — предложения нет, кнопки подарка в дереве быть не должно. */
    private val idleState = CampaignUiState(
        campaignState = CampaignState(
            lives = 3,
            currentLevel = 1,
            completedLevels = emptySet()
        ),
        rating = RatingStats(playerName = "Петрович"),
        soundEnabled = true
    )

    /** Активити под управлением правила (для явного поворота экрана). */
    private val activity: Activity
        get() = (composeTestRule as? AndroidComposeTestRule<*, *>)
            ?.activity
            ?: error("createComposeRule не обёрнут в AndroidComposeTestRule — поворот невозможен")

    /** Ожидание, пока окно реально приняло запрошенную ориентацию (не «верю и жду»). */
    private fun awaitOrientation(landscape: Boolean) {
        composeTestRule.waitUntil(15_000) {
            val r = composeTestRule.onRoot().getBoundsInRoot()
            val w = (r.right - r.left).value
            val h = (r.bottom - r.top).value
            if (landscape) w > h else w <= h
        }
    }

    @Test
    fun `AC-15-07 portrait gift button sits in top HUD without overlap`() {
        activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_PORTRAIT)
        composeTestRule.waitForIdle()
        composeTestRule.setContent {
            CampaignContent(state = giftState, onIntent = {})
        }
        awaitOrientation(landscape = false)
        assertHudGeometry()
    }

    @Test
    fun `AC-15-07 landscape gift button keeps 48dp and HUD does not overlap`() {
        activity.setRequestedOrientation(ActivityInfo.SCREEN_ORIENTATION_LANDSCAPE)
        composeTestRule.waitForIdle()
        composeTestRule.setContent {
            CampaignContent(state = giftState, onIntent = {})
        }
        awaitOrientation(landscape = true)
        assertHudGeometry()
    }

    @Test
    fun `AC-15-07 idle no gift button in the tree at all`() {
        composeTestRule.setContent {
            CampaignContent(state = idleState, onIntent = {})
        }
        composeTestRule.onNodeWithTag(UiTags.BTN_GIFT_BOX).assertDoesNotExist()
        // Остальные элементы HUD не пострадали от переезда
        composeTestRule.onNodeWithTag(UiTags.BTN_SOUND_TOGGLE).assertIsDisplayed()
        composeTestRule.onNodeWithTag(UiTags.BTN_RATING).assertIsDisplayed()
        composeTestRule.onNodeWithTag(UiTags.LEVELS_PROGRESS).assertIsDisplayed()
    }

    /** Общая геометрия верхнего HUD (Portrait и Landscape). Все значения — в dp. */
    private fun assertHudGeometry() {
        val rule = composeTestRule
        val root = rule.onRoot().getBoundsInRoot()
        val rootW = root.right - root.left
        val rootH = root.bottom - root.top

        val hearts = rule.onNodeWithTag(UiTags.HEARTS_COUNT).getBoundsInRoot()
        val progress = rule.onNodeWithTag(UiTags.LEVELS_PROGRESS).getBoundsInRoot()
        val gift = rule.onNodeWithTag(UiTags.BTN_GIFT_BOX).getBoundsInRoot()
        val sound = rule.onNodeWithTag(UiTags.BTN_SOUND_TOGGLE).getBoundsInRoot()
        val rating = rule.onNodeWithTag(UiTags.BTN_RATING).getBoundsInRoot()

        // 2) Интерактивные кнопки не сжаты строкой: >= 48.dp по меньшей оси
        checkAtLeast(gift, minInteractiveSize, "BTN_GIFT_BOX")
        checkAtLeast(sound, minInteractiveSize, "BTN_SOUND_TOGGLE")
        checkAtLeast(rating, minInteractiveSize, "BTN_RATING")

        // 3) Все 5 элементов целиком внутри экрана (ничего не обрезано краями)
        val elements = linkedMapOf(
            "HEARTS_COUNT" to hearts,
            "LEVELS_PROGRESS" to progress,
            "BTN_GIFT_BOX" to gift,
            "BTN_SOUND_TOGGLE" to sound,
            "BTN_RATING" to rating
        )
        elements.forEach { (tag, bounds) ->
            assertTrue(
                "$tag выходит за пределы экрана: $bounds (root $root)",
                bounds.left >= 0.dp && bounds.top >= 0.dp &&
                    bounds.right <= rootW && bounds.bottom <= rootH
            )
        }

        // 1) Наложений нет: ни одна пара элементов не пересекается
        val tags = elements.keys.toList()
        for (i in tags.indices) {
            for (j in i + 1 until tags.size) {
                val a = elements[tags[i]]!!
                val b = elements[tags[j]]!!
                assertTrue(
                    "Наложение HUD: ${tags[i]} ($a) пересекает ${tags[j]} ($b)",
                    !a.intersects(b)
                )
            }
        }

        // 4) Порядок строки: [жизни] … [прогресс] [подарок] [звук] [рейтинг], зазоры >= 8.dp
        assertTrue(
            "Прогресс стоит не после блока жизней: $progress vs $hearts",
            progress.left >= hearts.right
        )
        assertTrue(
            "Зазор прогресс→подарок < 8.dp: ${gift.left - progress.right}",
            gift.left - progress.right >= minGap
        )
        assertTrue(
            "Зазор подарок→звук < 8.dp: ${sound.left - gift.right}",
            sound.left - gift.right >= minGap
        )
        assertTrue(
            "Зазор звук→рейтинг < 8.dp: ${rating.left - sound.right}",
            rating.left - sound.right >= minGap
        )

        // 5) Подарок в верхней карточке HUD: одна строка со звуком (центры в пределах 24.dp)
        // и в ВЕРХНЕЙ половине экрана, а не плавающая кнопка на боковом крае
        val giftCenterY = gift.top + (gift.bottom - gift.top) / 2f
        val soundCenterY = sound.top + (sound.bottom - sound.top) / 2f
        assertTrue(
            "Подарок не в строке HUD со звуком: centerY $giftCenterY против $soundCenterY",
            kotlin.math.abs(giftCenterY.value - soundCenterY.value) <= sameRowTolerance.value
        )
        assertTrue(
            "Подарок утонул ниже верхней половины экрана: bottom ${gift.bottom} (root $rootH)",
            gift.bottom <= rootH / 2f
        )
    }

    private fun checkAtLeast(bounds: DpRect, minSize: Dp, tag: String) {
        val w = bounds.right - bounds.left
        val h = bounds.bottom - bounds.top
        assertTrue(
            "$tag сжат строкой HUD: ${w.value}x${h.value}dp < 48dp",
            w >= minSize && h >= minSize
        )
    }

    private fun DpRect.intersects(other: DpRect): Boolean =
        left < other.right && right > other.left && top < other.bottom && bottom > other.top
}
