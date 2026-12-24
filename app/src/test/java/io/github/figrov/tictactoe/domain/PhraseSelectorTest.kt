package io.github.figrov.tictactoe.domain

import io.github.figrov.tictactoe.domain.engine.PhraseSelector
import io.github.figrov.tictactoe.domain.engine.QuoteDatabase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-08 (SPEC §3, AC-03): база 60 фраз, 6 тиров и анти-повтор окна в 15 показов.
 * Random инжектится — все проверки детерминированные.
 */
class PhraseSelectorTest {

    @Test
    fun `database contains 60 unique phrases across 6 tiers`() {
        assertEquals(60, QuoteDatabase.quotes.size)
        assertEquals(60, QuoteDatabase.quotes.toSet().size, "Все фразы уникальны")
        for (tier in 1..6) {
            val range = QuoteDatabase.indicesOfTier(tier)
            assertEquals(10, range.count(), "Tier $tier — ровно 10 фраз")
            range.forEach { assertEquals(tier, QuoteDatabase.tierOfIndex(it)) }
        }
        assertEquals(1, QuoteDatabase.tierOfIndex(0))
        assertEquals(6, QuoteDatabase.tierOfIndex(59))
    }

    @Test
    fun `AC-03 anti-repeat excludes shown indices while tier has free phrases`() {
        val selector = PhraseSelector(Random(42))
        var lastShown = emptyList<Int>()
        // Первые 10 выборов тира: каждый обязан отличаться от уже показанных
        repeat(10) {
            val selection = selector.select(1, lastShown)
            assertFalse(
                selection.index in lastShown,
                "AC-03: повтор фразы с индексом ${selection.index} внутри окна"
            )
            lastShown = selection.lastShownIndices
            assertTrue(lastShown.size <= 15, "Окно анти-повтора — максимум 15 индексов")
            assertEquals(selection.index, lastShown.last(), "Выбранный индекс — последний в окне")
        }
    }

    @Test
    fun `FEAT-10 exhausted tier picks least recent phrase of the SAME tier`() {
        val selector = PhraseSelector(Random(1))
        // Окно целиком покрывает Tier 1 (0..9) — тир исчерпан
        val exhaustedWindow = (0..14).toList()
        val selection = selector.select(1, exhaustedWindow)
        assertTrue(
            selection.index in 0..9,
            "FEAT-10 SPEC §3.4: исчерпанный тир → фраза СВОЕГО тира, получен ${selection.index}"
        )
        assertEquals(0, selection.index, "Наименее недавняя = первое вхождение в окне (индекс 0)")
        assertEquals(15, selection.lastShownIndices.size, "Окно остаётся равным 15")
        assertEquals(selection.index, selection.lastShownIndices.last(), "Повторён индекс — в конец окна")
        assertEquals(15, selection.lastShownIndices.toSet().size, "Дублей в окне нет")
    }

    @Test
    fun `FEAT-10 novice with 450 points never receives Tier 5 compliment`() {
        // 450 очков → процентиль 12.2% → Tier 1 (SPEC §3.4: фолбэк НЕ переключает тир)
        val percentile = io.github.figrov.tictactoe.domain.engine.RatingEngine.percentile(450)
        val tier = io.github.figrov.tictactoe.domain.engine.RatingEngine.tierForPercentile(percentile)
        assertEquals(1, tier)
        val selector = PhraseSelector(Random(7))
        repeat(20) {
            val selection = selector.select(tier, (0..9).toList() + listOf(40, 41, 42, 43, 44))
            assertTrue(
                selection.index in 0..9,
                "Новичок с 450 очками обязан получить фразу Tier 1, а не ${selection.index}"
            )
        }
    }

    @Test
    fun `selection stays within requested tier`() {
        val selector = PhraseSelector(Random(7))
        repeat(60) {
            val tier = 1 + it % 6
            val selection = selector.select(tier, emptyList())
            assertTrue(
                selection.index in QuoteDatabase.indicesOfTier(tier),
                "Фраза тира $tier вышла за границы: ${selection.index}"
            )
            assertEquals(QuoteDatabase.quotes[selection.index], selection.text)
        }
    }

    @Test
    fun `fully exhausted tier stays in its own tier instead of falling back`() {
        val selector = PhraseSelector(Random(1))
        // FEAT-10 (SPEC §3.4): СТАРОЕ поведение (фолбэк на чужой тир) УДАЛЕНО —
        // исчерпанный Tier 1 больше НЕ может выдать фразу из 15..59
        val exhaustedWindow = (0..14).toList()
        repeat(10) {
            val selection = selector.select(1, exhaustedWindow)
            assertTrue(selection.index in 0..9, "Только фразы своего тира, получен ${selection.index}")
        }
    }

    @Test
    fun `window never exceeds 15 entries and stays unique`() {
        val selector = PhraseSelector(Random(3))
        var lastShown = emptyList<Int>()
        repeat(40) {
            lastShown = selector.select(3, lastShown).lastShownIndices
        }
        assertTrue(lastShown.size <= 15, "Окно не раздувается")
        assertEquals(lastShown.size, lastShown.toSet().size, "Индексы окна уникальны")
        // После исчерпания тира (10 фраз) окно содержит ровно 10 уникальных индексов тира
        assertEquals(10, lastShown.size, "Тир из 10 фраз → окно максимум 10 уникальных индексов")
        assertTrue(lastShown.all { it in 20..29 }, "Все индексы — Tier 3")
    }

    @Test
    fun `tier 6 selects only from the top tier indices`() {
        val selector = PhraseSelector(Random(11))
        repeat(25) {
            val selection = selector.select(6, emptyList())
            assertTrue(selection.index in 50..59, "Tier 6 — индексы 50..59, получен ${selection.index}")
        }
    }
}