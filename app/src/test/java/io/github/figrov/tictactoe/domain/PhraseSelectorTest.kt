package io.github.figrov.tictactoe.domain
import io.github.figrov.tictactoe.domain.engine.PhraseSelector
import io.github.figrov.tictactoe.domain.engine.QuoteDatabase
import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertFalse
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random
class PhraseSelectorTest {
 @Test
 fun `database contains 120 unique phrases across 6 tiers`() {
 assertEquals(120, QuoteDatabase.quotes.size)
 assertEquals(120, QuoteDatabase.quotes.toSet().size, "Все фразы уникальны")
 for (tier in 1..6) {
 val range = QuoteDatabase.indicesOfTier(tier)
 assertEquals(20, range.count(), "Tier $tier — ровно 20 фраз")
 range.forEach { assertEquals(tier, QuoteDatabase.tierOfIndex(it)) }
 }
 assertEquals(1, QuoteDatabase.tierOfIndex(0))
 assertEquals(1, QuoteDatabase.tierOfIndex(19))
 assertEquals(2, QuoteDatabase.tierOfIndex(20))
 assertEquals(6, QuoteDatabase.tierOfIndex(119))
 }
 @Test
 fun `AC-03 anti-repeat excludes shown indices while tier has free phrases`() {
 val selector = PhraseSelector(Random(42))
 var lastShown = emptyList<Int>()
 repeat(20) {
 val selection = selector.select(1, lastShown)
 assertFalse(
 selection.index in lastShown,
 "AC-03: повтор фразы с индексом ${selection.index} внутри окна"
 )
 lastShown = selection.lastShownIndices
 assertTrue(lastShown.size <= 20, "Окно анти-повтора — максимум 20 индексов")
 assertEquals(selection.index, lastShown.last(), "Выбранный индекс — последний в окне")
 }
 }
 @Test
 fun `FEAT-10 exhausted tier picks least recent phrase of the SAME tier`() {
 val selector = PhraseSelector(Random(1))
 val exhaustedWindow = (0..19).toList()
 val selection = selector.select(1, exhaustedWindow)
 assertTrue(
 selection.index in 0..19,
 "FEAT-10 SPEC §3.4: исчерпанный тир -> фраза СВОЕГО тира, получен ${selection.index}"
 )
 assertEquals(0, selection.index, "Наименее недавняя = первое вхождение в окне (индекс 0)")
 assertEquals(20, selection.lastShownIndices.size, "Окно остаётся равным 20")
 assertEquals(selection.index, selection.lastShownIndices.last(), "Повторён индекс — в конец окна")
 assertEquals(20, selection.lastShownIndices.toSet().size, "Дублей в окне нет")
 }
 @Test
 fun `FEAT-10 novice with 450 points never receives Tier 5 compliment`() {
 val percentile = io.github.figrov.tictactoe.domain.engine.RatingEngine.percentile(450)
 val tier = io.github.figrov.tictactoe.domain.engine.RatingEngine.tierForPercentile(percentile)
 assertEquals(1, tier)
 val selector = PhraseSelector(Random(7))
 repeat(25) {
 val selection = selector.select(tier, (0..19).toList())
 assertTrue(
 selection.index in 0..19,
 "Новичок с 450 очками обязан получить фразу Tier 1, а не ${selection.index}"
 )
 }
 }
 @Test
 fun `selection stays within requested tier`() {
 val selector = PhraseSelector(Random(7))
 repeat(120) {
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
 val exhaustedWindow = (0..19).toList()
 repeat(20) {
 val selection = selector.select(1, exhaustedWindow)
 assertTrue(selection.index in 0..19, "Только фразы своего тира, получен ${selection.index}")
 }
 }
 @Test
 fun `window never exceeds 20 entries and stays unique`() {
 val selector = PhraseSelector(Random(3))
 var lastShown = emptyList<Int>()
 repeat(60) {
 lastShown = selector.select(3, lastShown).lastShownIndices
 }
 assertEquals(20, lastShown.size, "Окно равно 20 уникальным индексам Tier 3")
 assertEquals(lastShown.size, lastShown.toSet().size, "Индексы окна уникальны")
 assertTrue(lastShown.all { it in 40..59 }, "Все индексы — Tier 3")
 }
 @Test
 fun `tier 6 selects only from the top tier indices`() {
 val selector = PhraseSelector(Random(11))
 repeat(30) {
 val selection = selector.select(6, emptyList())
 assertTrue(selection.index in 100..119, "Tier 6 — индексы 100..119, получен ${selection.index}")
 }
 }
}