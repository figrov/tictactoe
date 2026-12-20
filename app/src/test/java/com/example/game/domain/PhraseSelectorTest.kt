package com.example.game.domain

import com.example.game.domain.engine.PhraseSelector
import com.example.game.domain.engine.QuoteDatabase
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
    fun `AC-03 anti-repeat excludes the last 15 shown indices`() {
        val selector = PhraseSelector(Random(42))
        val shown = mutableListOf<Int>()
        var lastShown = emptyList<Int>()
        repeat(30) {
            val selection = selector.select(1, lastShown)
            val recentWindow = shown.takeLast(15)
            assertFalse(
                selection.index in recentWindow,
                "AC-03: повтор фразы с индексом ${selection.index} внутри окна 15"
            )
            shown.add(selection.index)
            lastShown = selection.lastShownIndices
            assertTrue(lastShown.size <= 15, "Окно анти-повтора — максимум 15 индексов")
            assertEquals(selection.index, lastShown.last(), "Выбранный индекс — последний в окне")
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
    fun `fully exhausted tier falls back to other phrases`() {
        val selector = PhraseSelector(Random(1))
        // Полное окно из 15 индексов, включающее весь Tier 1 (0..9) — кандидаты расширяются на всю базу
        val exhaustedWindow = (0..14).toList()
        val selection = selector.select(1, exhaustedWindow)
        assertTrue(selection.index !in exhaustedWindow, "Фразы Tier 1 исключены окном")
        assertTrue(selection.index in 15..59, "Фолбэк — индексы за пределами вычеркнутого окна")
        assertEquals(15, selection.lastShownIndices.size, "Окно остаётся равным 15")
        assertTrue(selection.lastShownIndices.contains(selection.index))
    }

    @Test
    fun `window keeps only the last 15 entries over long run`() {
        val selector = PhraseSelector(Random(3))
        var lastShown = emptyList<Int>()
        repeat(40) {
            lastShown = selector.select(3, lastShown).lastShownIndices
        }
        assertEquals(15, lastShown.size)
        assertEquals(15, lastShown.toSet().size, "Индексы окна уникальны")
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