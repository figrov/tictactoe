package io.github.figrov.tictactoe.domain.gift

import io.github.figrov.tictactoe.domain.model.CellState

/**
 * FEAT-14 (SPEC §3): модели пула призов «Rewarded Gift Box».
 *
 * Чистый домен — без Android SDK. Пул из 10 призов с весами из SPEC §3.1
 * (сумма весов = 1000, вес = точный процент шанса).
 */

/** Категория приза — определяет канал начисления (SPEC §3.2). */
enum class GiftCategory {
    /** Мгновенные: применяются сразу к campaignState (жизни, джекпот). */
    INSTANT,

    /** Пассивные баффы на следующую партию (PendingBuffs, SPEC §7.3/§10.4). */
    BUFF,

    /** Активные тактические заряды (Undo / подсказка, кап 2 на тип). */
    TOOL
}

/**
 * FEAT-14 (SPEC §3.1): пул из 10 призов. Вес = относительные единицы
 * (сумма = 1000). [livesBonus] заполнен только для LIFE_PLUS_*.
 *
 * Железный принцип (SPEC §2 / AC-GIFT-07): ни один приз НЕ трогает
 * RatingStats.totalScore, levelBestScores, losses, bestCampaignScore,
 * campaignHistory и карьерную лестницу.
 */
enum class GiftType(
    val weight: Int,
    val displayName: String,
    val description: String,
    val category: GiftCategory,
    val livesBonus: Int = 0
) {
    LIFE_PLUS_1(300, "+1 жизнь", "Очное сердечко в колоду кампании.", GiftCategory.INSTANT, livesBonus = 1),
    LIFE_PLUS_2(150, "+2 жизни", "Две запасные попытки для реванша.", GiftCategory.INSTANT, livesBonus = 2),
    LIFE_PLUS_3(50, "+3 жизни", "Целая горсть сердец сразу!", GiftCategory.INSTANT, livesBonus = 3),
    UNLOCK_ALL(5, "Открыть все уровни", "Вся сага открыта сразу — как по секретному коду!", GiftCategory.INSTANT),
    SLEEPY_BOT(80, "Сонный бот", "В следующей партии бот задремлет — сложность падает до «Легко».", GiftCategory.BUFF),
    DEFENSE_SHIELD(110, "Щит от поражения", "Следующее поражение не отнимет жизнь — щит сгорит вместо неё.", GiftCategory.BUFF),
    HEAD_START(80, "Фора на старте", "В следующей партии твоя фигура уже стоит в центре поля.", GiftCategory.BUFF),
    EXTRA_FIGURE(75, "Запасная фигура +1", "+1 фигура в следующей партии на исчезающих уровнях.", GiftCategory.BUFF),
    UNDO_CHARGE(85, "Отмена хода", "Один ход можно вернуть — вместе с ответным ходом бота.", GiftCategory.TOOL),
    HINT_CHARGE(70, "Подсказка гроссмейстера", "Институт подсветит лучшую клетку для твоего хода.", GiftCategory.TOOL);

    companion object {
        /**
         * FEAT-14 (SPEC §3.3 / AC-GIFT-04): пул для генерации.
         * UNLOCK_ALL ИСКЛЮЧАЕТСЯ, если все уровни уже открыты
         * (campaignState.allLevelsUnlocked == true); остальные 9 — всегда в пуле.
         */
        fun pool(allLevelsUnlocked: Boolean): List<GiftType> =
            entries.filter { it != UNLOCK_ALL || !allLevelsUnlocked }

        /** Сумма весов пула (1000 — полный; 995 — без джекпота, SPEC §4.3). */
        fun poolWeight(allLevelsUnlocked: Boolean): Long =
            pool(allLevelsUnlocked).sumOf { it.weight.toLong() }
    }
}

/** Фазы конечного автомата предложения (SPEC §4.3): IDLE → ACTIVE → IDLE. */
enum class GiftPhase { IDLE, ACTIVE }

/**
 * FEAT-14 (SPEC §4.3): зафиксированное предложение — приз + момент генерации.
 * Приз фиксируется при активации окна и в рамках одного окна НЕ перебрасывается
 * (AC-GIFT-03).
 */
data class GiftOffer(
    val type: GiftType,
    val generatedAt: Long
)

/**
 * FEAT-14 (SPEC §4.3): состояние цикла предложения — фаза, момент следующей
 * активации (кулдаун) и момент истечения активного окна. Immutable: тикер и
 * переходы фаз возвращают новый экземпляр.
 */
data class GiftOfferState(
    val phase: GiftPhase = GiftPhase.IDLE,
    val nextActivationAt: Long? = null,
    val offerExpiresAt: Long? = null,
    val offer: GiftOffer? = null
) {
    val isOfferActive: Boolean get() = phase == GiftPhase.ACTIVE && offer != null
}

/**
 * FEAT-14 (SPEC §7.2/§10.4): пассивные баффы на следующую партию.
 * Хранятся до срабатывания: Сонный бот (НЕ тратится на EASY-уровне), Щит
 * (сгорает ТОЛЬКО при поражении), Фора на старте (сгорает после старта партии),
 * Запасная фигура (хранится до ближайшего VANISHING-уровня).
 */
data class PendingBuffs(
    val sleepyBot: Boolean = false,
    val defenseShield: Boolean = false,
    val headStart: Boolean = false,
    val extraFigure: Boolean = false
) {
    /** Пустое состояние — контейнер ACTIVE_BUFF_BADGE не рисуется вовсе (SPEC §14.7). */
    val isEmpty: Boolean get() = !sleepyBot && !defenseShield && !headStart && !extraFigure
}

/**
 * FEAT-14 (SPEC §3.2): заряды активных тактических инструментов (Undo / подсказка).
 * Кап [GiftEngine.TOOL_CHARGES_CAP] на тип — повторный подарок того же типа не
 * пропадает «молча»; заряды НЕ сгорают с окончанием партии (SPEC §10.4).
 */
data class GiftToolCharges(val undoCharges: Int = 0, val hintCharges: Int = 0) {
    fun addUndo(cap: Int): GiftToolCharges =
        copy(undoCharges = (undoCharges + 1).coerceAtMost(cap))

    fun addHint(cap: Int): GiftToolCharges =
        copy(hintCharges = (hintCharges + 1).coerceAtMost(cap))

    fun spendUndo(): GiftToolCharges =
        copy(undoCharges = (undoCharges - 1).coerceAtLeast(0))

    fun spendHint(): GiftToolCharges =
        copy(hintCharges = (hintCharges - 1).coerceAtLeast(0))
}

/**
 * FEAT-15 (SPEC §2.2): снимок состояния партии для надёжного Undo через прямое восстановление.
 * 
 * Сохраняется ПЕРЕД каждым раундом игрока (на обычном и VANISHING уровнях).
 * При активации UseGiftUndo восстанавливает доску, обе очереди и movesMade напрямую —
 * без replay-пересимуляции, которая ломалась на длинных VANISHING-партиях (QA-14-02/03).
 * 
 * @property board полное состояние доски перед последним раундом
 * @property xMoves активная FIFO-очередь фигур X перед раундом
 * @property oMoves активная FIFO-очередь фигур O перед раундом
 * @property movesMade счётчик ходов игрока перед раундом
 */
data class UndoSnapshot(
    val board: List<CellState>,
    val xMoves: List<Int>,
    val oMoves: List<Int>,
    val movesMade: Int
)