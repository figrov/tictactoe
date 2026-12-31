package io.github.figrov.tictactoe.domain.gift

import org.junit.jupiter.api.Assertions.assertEquals
import org.junit.jupiter.api.Assertions.assertNotEquals
import org.junit.jupiter.api.Assertions.assertNotNull
import org.junit.jupiter.api.Assertions.assertNull
import org.junit.jupiter.api.Assertions.assertTrue
import org.junit.jupiter.api.Test
import kotlin.random.Random

/**
 * FEAT-14 (SPEC §3–§4, AC-GIFT-01..05) + FEAT-15 (SPEC §4.1, AC-15-06) — чистые тесты
 * доменного [GiftEngine]: границы кулдауна 40–120 сек (FEAT-15: было 5–15 мин) и окна
 * 2–3 мин (ВКЛЮЧИТЕЛЬНО, оба края достижимы), тики IDLE→ACTIVE→IDLE, фиксация приза
 * в окне, исключение UNLOCK_ALL при allLevelsUnlocked == true, весовое распределение
 * пула и кап жизней 7. Random и часы инжектятся через конструктор (AC-GIFT-01) —
 * все тесты детерминированы.
 */
class GiftEngineTest {

    /** Управляемое «настенное» время — паттерн giftClock из CampaignViewModel. */
    private var now = 0L

    private fun engine(seed: Int) = GiftEngine(Random(seed), { now })

    // ===== Границы кулдауна 40_000..120_000 мс включительно (FEAT-15, несколько seed'ов) =====

    @Test
    fun `cooldown stays within 40000-120000 inclusive for many seeds`() {
        for (seed in 0..199) {
            now = 1_000_000L * seed
            val state = engine(seed).scheduleNextCooldown(GiftOfferState())
            val delta = (state.nextActivationAt ?: error("Кулдаун не запланирован")) - now
            assertTrue(
                delta in GiftEngine.GIFT_COOLDOWN_MIN_MS..GiftEngine.GIFT_COOLDOWN_MAX_MS,
                "seed=$seed: кулдаун $delta вне [40000..120000]"
            )
            assertEquals(GiftPhase.IDLE, state.phase)
            assertNull(state.offer, "Запланированный кулдаун не несёт приза")
        }
    }

    @Test
    fun `cooldown reaches BOTH bounds inclusively across 5000 seeds`() {
        now = 0L
        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        for (seed in 0..4999) {
            val delta = engine(seed).scheduleNextCooldown(GiftOfferState()).nextActivationAt!!
            min = minOf(min, delta)
            max = maxOf(max, delta)
        }
        // 5000 равномерных выборок на [40000..120000] (ширина 80000): min ≈ 40000,
        // max ≈ 120000 — оба края диапазона реально достижимы (включительность границ, AC-15-06)
        assertTrue(min <= GiftEngine.GIFT_COOLDOWN_MIN_MS + 1_000, "Нижний край недостижим: min=$min")
        assertTrue(max >= GiftEngine.GIFT_COOLDOWN_MAX_MS - 1_000, "Верхний край недостижим: max=$max")
    }

    // ===== Границы окна 120_000..180_000 мс включительно =====

    @Test
    fun `active window stays within 120000-180000 inclusive`() {
        now = 0L
        var min = Long.MAX_VALUE
        var max = Long.MIN_VALUE
        for (seed in 0..4999) {
            val active = engine(seed).activateOffer(GiftOfferState(), allLevelsUnlocked = false)
            val window = (active.offerExpiresAt ?: error("Окно не установлено")) - now
            assertTrue(
                window in GiftEngine.GIFT_WINDOW_MIN_MS..GiftEngine.GIFT_WINDOW_MAX_MS,
                "seed=$seed: окно $window вне [120000..180000]"
            )
            min = minOf(min, window)
            max = maxOf(max, window)
        }
        assertTrue(min <= GiftEngine.GIFT_WINDOW_MIN_MS + 200, "Нижний край окна недостижим: min=$min")
        assertTrue(max >= GiftEngine.GIFT_WINDOW_MAX_MS - 200, "Верхний край окна недостижим: max=$max")
    }

    // ===== Тики: IDLE → ACTIVE и ACTIVE → IDLE =====

    @Test
    fun `tick activates IDLE to ACTIVE exactly at nextActivationAt with fixed prize`() {
        now = 0L
        val engine = engine(0)
        val idle = engine.scheduleNextCooldown(GiftOfferState())
        val at = idle.nextActivationAt!!

        now = at - 1
        assertEquals(GiftPhase.IDLE, engine.tick(idle, false).phase, "За кулдаун — остаёмся IDLE")

        now = at
        val active = engine.tick(idle, false)
        assertEquals(GiftPhase.ACTIVE, active.phase)
        assertNotNull(active.offer, "Приз фиксируется при активации (AC-GIFT-03)")
        assertEquals(at, active.offer!!.generatedAt)
        val window = active.offerExpiresAt!! - at
        assertTrue(window in GiftEngine.GIFT_WINDOW_MIN_MS..GiftEngine.GIFT_WINDOW_MAX_MS)
    }

    @Test
    fun `tick deactivates ACTIVE to IDLE at expiry and schedules new cooldown immediately`() {
        now = 0L
        val engine = engine(1)
        val active = engine.activateOffer(GiftOfferState(), allLevelsUnlocked = false)
        val expires = active.offerExpiresAt!!

        now = expires - 1
        assertEquals(GiftPhase.ACTIVE, engine.tick(active, false).phase, "За минуту до истечения — окно живо")

        now = expires
        val idle = engine.tick(active, false)
        assertEquals(GiftPhase.IDLE, idle.phase)
        assertNull(idle.offer, "Истёкшее предложение сброшено (AC-GIFT-02)")
        val nextAt = idle.nextActivationAt ?: error("Новый кулдаун не запланирован сразу после истечения")
        val delta = nextAt - expires
        assertTrue(delta in GiftEngine.GIFT_COOLDOWN_MIN_MS..GiftEngine.GIFT_COOLDOWN_MAX_MS)
    }

    // ===== Фиксация приза в активном окне =====

    @Test
    fun `prize is NOT re-rolled within the active window across many ticks`() {
        now = 0L
        val engine = engine(2)
        val active = engine.activateOffer(GiftOfferState(), allLevelsUnlocked = false)
        val frozen = active.offer!!.type
        for (i in 1..50) {
            now = active.offerExpiresAt!! - i * 1_000L
            val ticked = engine.tick(active, false)
            assertEquals(GiftPhase.ACTIVE, ticked.phase)
            assertEquals(frozen, ticked.offer!!.type, "Тик #$i внутри окна перебросил приз!")
        }
        // cancelOffer — тот же контракт, что и истечение окна: сброс + новый кулдаун
        val cancelled = engine.cancelOffer(active)
        assertEquals(GiftPhase.IDLE, cancelled.phase)
        assertNull(cancelled.offer)
        assertNotNull(cancelled.nextActivationAt)
    }

    // ===== Исключение UNLOCK_ALL (AC-GIFT-04) =====

    @Test
    fun `UNLOCK_ALL never picked when allLevelsUnlocked but possible otherwise`() {
        val engine = engine(3)
        repeat(5_000) {
            assertNotEquals(
                GiftType.UNLOCK_ALL,
                engine.pickGift(allLevelsUnlocked = true),
                "Джекпот выпадал при allLevelsUnlocked == true!"
            )
        }
        var jackpotSeen = false
        repeat(5_000) {
            if (engine.pickGift(allLevelsUnlocked = false) == GiftType.UNLOCK_ALL) jackpotSeen = true
        }
        assertTrue(jackpotSeen, "Джекпот (вес 5/1000) ни разу не выпал за 5000 выборк")
        // Структура пула: 9 типов без джекпота, 10 — полный.
        // ВАЖНО: заголовок SPEC §3.1 («сумма = 1000») и §4.3 («нормализация по 995»)
        // противоречат СОБСТВЕННОЙ таблице SPEC §3.1: веса 300+150+50+5+80+110+80+75+85+70
        // дают 1005 (полный пул) и 1000 (без UNLOCK_ALL). Таблица — конкретный контракт
        // (реализация stage 1 точь-в-точь по ней), сумма в прозе — арифметический
        // «полёт фантазии» Семёныча; тесты сверяются с ТАБЛИЦЕЙ.
        assertEquals(9, GiftType.pool(allLevelsUnlocked = true).size)
        assertEquals(10, GiftType.pool(allLevelsUnlocked = false).size)
        assertEquals(1000L, GiftType.poolWeight(allLevelsUnlocked = true))
        assertEquals(1005L, GiftType.poolWeight(allLevelsUnlocked = false))
    }

    // ===== Весовое распределение (SPEC §3.1) =====

    @Test
    fun `weighted distribution follows SPEC weights across 20000 picks`() {
        val engine = engine(4)
        val counts = mutableMapOf<GiftType, Int>()
        repeat(20_000) {
            val pick = engine.pickGift(allLevelsUnlocked = false)
            counts[pick] = (counts[pick] ?: 0) + 1
        }
        assertEquals(10, counts.keys.size, "Все 10 призов пула достижимы")
        val life1 = counts.getValue(GiftType.LIFE_PLUS_1) // вес 300 → ~6000
        val unlockAll = counts.getValue(GiftType.UNLOCK_ALL) // вес 5 → ~100
        assertTrue(life1 > unlockAll * 10, "LIFE_PLUS_1 ($life1) не доминирует над UNLOCK_ALL ($unlockAll)")
        // LIFE_PLUS_1 (300) в ~2 раза чаще LIFE_PLUS_2 (150) — с большим запасом на шум
        val life2 = counts.getValue(GiftType.LIFE_PLUS_2)
        assertTrue(life1 > life2, "Вес 300 должен перебарывать вес 150: $life1 vs $life2")
    }

    // ===== Кап жизней 7 (AC-GIFT-05) =====

    @Test
    fun `applyLivesBonus caps at 7`() {
        val engine = engine(5)
        assertEquals(4, engine.applyLivesBonus(3, 1))
        assertEquals(6, engine.applyLivesBonus(3, 3))
        assertEquals(7, engine.applyLivesBonus(6, 3), "6 + 3 → кап 7")
        assertEquals(7, engine.applyLivesBonus(7, 1), "Уже на капе — остаётся 7")
        assertEquals(7, engine.applyLivesBonus(5, 3))
        assertEquals(3, engine.applyLivesBonus(0, 3))
        assertEquals(7, GiftEngine.GIFT_LIVES_CAP)
    }

    // ===== Детерминизм (AC-GIFT-01) =====

    @Test
    fun `same seed produces same sequence`() {
        val a = GiftEngine(Random(42), { 0L })
        val b = GiftEngine(Random(42), { 0L })
        val sa = a.scheduleNextCooldown(GiftOfferState())
        val sb = b.scheduleNextCooldown(GiftOfferState())
        assertEquals(sa.nextActivationAt, sb.nextActivationAt)
        assertEquals(a.pickGift(false), b.pickGift(false))
        assertEquals(
            a.activateOffer(sa, false).offer!!.type,
            b.activateOffer(sb, false).offer!!.type
        )
    }
}