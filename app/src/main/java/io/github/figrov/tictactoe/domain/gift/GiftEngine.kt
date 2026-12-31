package io.github.figrov.tictactoe.domain.gift

import kotlin.random.Random

/**
 * FEAT-14 (SPEC §4): чистая доменная логика цикла предложения «Rewarded Gift Box».
 *
 * Железное правило тестируемости (AC-GIFT-01): [random] и [clock] инжектятся
 * ТОЛЬКО через конструктор (паттерн quoteRandom/levelClock FEAT-08) — внутри класса
 * НЕТ вызовов `Random.Default` / `System.currentTimeMillis()`. Все переходы фаз
 * иммутабельны: методы возвращают новый [GiftOfferState], предыдущее состояние не мутируется.
 */
class GiftEngine(
    private val random: Random,
    private val clock: () -> Long
) {

    /**
     * SPEC §4.3: плановая активация предложения — кулдаун random(5..15 мин, обе
     * границы включительно), фаза IDLE, прежнее предложение сброшено.
     * Возвращает момент следующей активации в `nextActivationAt`.
     */
    fun scheduleNextCooldown(state: GiftOfferState): GiftOfferState {
        val delayMs = GiftEngine.GIFT_COOLDOWN_MIN_MS +
            random.nextLong(GiftEngine.GIFT_COOLDOWN_MAX_MS - GiftEngine.GIFT_COOLDOWN_MIN_MS + 1)
        return state.copy(
            phase = GiftPhase.IDLE,
            nextActivationAt = clock() + delayMs,
            offerExpiresAt = null,
            offer = null
        )
    }

    /**
     * SPEC §4.3 / AC-GIFT-03: переход IDLE → ACTIVE. Приз ФИКСИРУЕТСЯ при активации
     * ([pickGift]) и в рамках одного окна НЕ перебрасывается; окно —
     * random(2..3 мин, обе границы включительно).
     */
    fun activateOffer(state: GiftOfferState, allLevelsUnlocked: Boolean): GiftOfferState {
        val now = clock()
        val windowMs = GiftEngine.GIFT_WINDOW_MIN_MS +
            random.nextLong(GiftEngine.GIFT_WINDOW_MAX_MS - GiftEngine.GIFT_WINDOW_MIN_MS + 1)
        return state.copy(
            phase = GiftPhase.ACTIVE,
            nextActivationAt = null,
            offerExpiresAt = now + windowMs,
            offer = GiftOffer(type = pickGift(allLevelsUnlocked), generatedAt = now)
        )
    }

    /**
     * SPEC §4.3: отмена предложения (уход на уровень / получение награды, AC-GIFT-17) —
     * приз сброшен, сразу запускается новый кулдаун.
     */
    fun cancelOffer(state: GiftOfferState): GiftOfferState = scheduleNextCooldown(state)

    /**
     * SPEC §4.3: тикер предложения (UI-интент GiftTimerTick раз в секунду, не персистится).
     * - IDLE → ACTIVE при `clock() >= nextActivationAt` (приз генерится здесь же);
     * - ACTIVE → IDLE при `clock() >= offerExpiresAt` — окно истекло: приз сброшен,
     *   кнопка скрыта, новый кулдаун запланирован сразу (AC-GIFT-02).
     */
    fun tick(state: GiftOfferState, allLevelsUnlocked: Boolean): GiftOfferState {
        val now = clock()
        return when (state.phase) {
            GiftPhase.IDLE ->
                if (state.nextActivationAt != null && now >= state.nextActivationAt) {
                    activateOffer(state, allLevelsUnlocked)
                } else {
                    state
                }
            GiftPhase.ACTIVE ->
                if (state.offerExpiresAt != null && now >= state.offerExpiresAt) {
                    scheduleNextCooldown(state)
                } else {
                    state
                }
        }
    }

    /**
     * SPEC §3.1/§3.3 / AC-GIFT-04: взвешенный выбор приза из пула 10 типов.
     * При `allLevelsUnlocked == true` пул БЕЗ UNLOCK_ALL (нормализация по 995);
     * остальные 9 типов — всегда в пуле. Детерминирован при инжектированном Random(seed).
     */
    fun pickGift(allLevelsUnlocked: Boolean): GiftType {
        val pool = GiftType.pool(allLevelsUnlocked)
        var roll = random.nextLong(GiftType.poolWeight(allLevelsUnlocked))
        for (type in pool) {
            roll -= type.weight
            if (roll < 0) return type
        }
        return pool.last()
    }

    /**
     * SPEC §3.2 / AC-GIFT-05: начисление бонуса жизней с капом GIFT_LIVES_CAP = 7
     * (анти-фарм; фактический прирост до капа показывает UI, SPEC §14.4).
     */
    fun applyLivesBonus(lives: Int, bonus: Int): Int =
        (lives + bonus).coerceAtMost(GIFT_LIVES_CAP)

    companion object {
        /** Единственные источники констант цикла предложения (SPEC §4.1, FEAT-15). */
        const val GIFT_COOLDOWN_MIN_MS = 40_000L // 40 секунд — нижняя граница кулдауна (FEAT-15: было 300 000)
        const val GIFT_COOLDOWN_MAX_MS = 120_000L // 2 минуты — верхняя граница кулдауна (FEAT-15: было 900 000)
        const val GIFT_WINDOW_MIN_MS = 120_000L // 2 минуты — нижняя граница активного окна (без изменений)
        const val GIFT_WINDOW_MAX_MS = 180_000L // 3 минуты — верхняя граница активного окна (без изменений)
        const val GIFT_LIVES_CAP = 7 // потолок жизней после подарка
        const val AD_SIMULATED_DURATION_MS = 1_500L // длительность симулированного ролика
        const val TOOL_CHARGES_CAP = 2 // максимум зарядов Undo/Hint каждого типа
    }
}