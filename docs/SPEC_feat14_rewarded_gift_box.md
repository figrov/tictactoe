# SPEC FEAT-14 — Случайный подарок за рекламу («Rewarded Gift Box») на карте-саге

**Паспорт:** фича FEAT-14 · ветка `feat/rewarded-gift-box` · автор: Семёныч (game-analyst) · дата 2026-12-28 · статус `READY_FOR_DEV` · реализация: Петрович (android-dev) · QA: Кузьмич · визуальный аудит: Семёныч.
Все файлы — UTF-8 без BOM, переносы LF.

---

## 1. Цель и концепция

На главном экране карты-саги (`CampaignMapScreen`) периодически появляется кнопка-подарок (коробка с бантом, вектор `ic_gift_box.xml`). Тап открывает центрированный `GiftOfferDialog` со случайным призом; просмотр «рекламы» (в текущей сборке — симулятор) начисляет подарок. Пул — 10 призов с весами: мгновенные (жизни, джекпот «Открыть все уровни»), пассивные баффы на следующую партию (щит, сонный бот, фора, запасная фигура) и активные тактические инструменты (Undo, подсказка гроссмейстера).

Цель: добавить казуальной кампанию ощущение удачливости и тактический разгон, НЕ трогая честность рейтинга и карьерной лестницы НИИ.

## 2. Железный принцип честного рейтинга

**Ни один подарок НЕ добавляет очки в `RatingStats.totalScore`, НЕ меняет `levelBestScores`, `losses`, `bestCampaignScore`, `campaignHistory` и карьерную лестницу/ступени резиденции.** Подарки влияют только на: жизни (`campaignState.lives`), доступность уровней (`allLevelsUnlocked`, как пасхалка FEAT-11), тактику (баффы/инструменты) и удобство. Очки растут ТОЛЬКО от реальных результатов партий через `RatingEngine`. Нарушение — брак на юнит- и визуальном контроле (AC-GIFT-07).

## 3. Домен: `domain/gift/GiftModels.kt`

### 3.1 enum `GiftType` — пул из 10 призов (веса в относительных единицах, сумма = 1000; вес = точный процент)

| # | GiftType | Название (UI) | Описание (UI) | Вес | Шанс |
|---|----------|---------------|---------------|-----|------|
| 1 | `LIFE_PLUS_1` | «+1 жизнь» | «Очное сердечко в колоду кампании.» | 300 | 30.0% |
| 2 | `LIFE_PLUS_2` | «+2 жизни» | «Две запасные попытки для реванша.» | 150 | 15.0% |
| 3 | `LIFE_PLUS_3` | «+3 жизни» | «Целая горсть сердец сразу!» | 50 | 5.0% |
| 4 | `UNLOCK_ALL` | «Открыть все уровни» | «Вся сага открыта сразу — как по секретному коду!» | 5 | 0.5% |
| 5 | `SLEEPY_BOT` | «Сонный бот» | «В следующей партии бот задремлет — сложность падает до „Легко“.» | 80 | 8.0% |
| 6 | `DEFENSE_SHIELD` | «Щит от поражения» | «Следующее поражение не отнимет жизнь — щит сгорит вместо неё.» | 110 | 11.0% |
| 7 | `HEAD_START` | «Фора на старте» | «В следующей партии твоя фигура уже стоит в центре поля.» | 80 | 8.0% |
| 8 | `EXTRA_FIGURE` | «Запасная фигура +1» | «+1 фигура в следующей партии на исчезающих уровнях.» | 75 | 7.5% |
| 9 | `UNDO_CHARGE` | «Отмена хода» | «Один ход можно вернуть — вместе с ответным ходом бота.» | 85 | 8.5% |
| 10 | `HINT_CHARGE` | «Подсказка гроссмейстера» | «Институт подсветит лучшую клетку для твоего хода.» | 70 | 7.0% |

### 3.2 Классификация и эффект начисления

- **Мгновенные (1–4):** применяются сразу к `campaignState`.
  - `LIFE_PLUS_1/2/3`: `lives = (lives + N).coerceAtMost(GIFT_LIVES_CAP = 7)` — кап предотвращает бесконечный фарм жизней (аналитическое решение Семёныча; в диалоге успеха показывается фактический прирост).
  - `UNLOCK_ALL`: ровно как пасхалка FEAT-11 (`handleUnlockAllLevelsEasterEgg`): `allLevelsUnlocked = true`, `lives = maxOf(lives, 5)`, звук `L7_FINALE`; `totalScore` НЕ трогается.
- **Пассивные баффы (5–8):** хранятся в `PendingBuffs`, срабатывают автоматически на старте/результате партии (§7.3), чип-плашка в HUD уровня (`ACTIVE_BUFF_BADGE`).
- **Активные инструменты (9–10):** заряды `undoCharges` / `hintCharges` (0..2, стакаются, cap `TOOL_CHARGES_CAP = 2` — повторный подарок того же типа не пропадает «молча»), кнопка в HUD игры (`BTN_USE_GIFT_ACTION`).

### 3.3 Фильтрация пула

`UNLOCK_ALL` ИСКЛЮЧАЕТСЯ из генерации, если `campaignState.allLevelsUnlocked == true` (AC-GIFT-04). Остальные 9 — всегда в пуле. Генерация — только в момент активации предложения (§4), приз фиксируется и внутри одного окна НЕ перебрасывается (AC-GIFT-03).

## 4. Домен: `domain/gift/GiftEngine.kt` — чистая логика и таймеры

### 4.1 Константы (companion object, единственные источники)

| Константа | Значение | Смысл |
|---|---|---|
| `GIFT_COOLDOWN_MIN_MS` | `300_000L` (5 мин) | нижняя граница цикла активации |
| `GIFT_COOLDOWN_MAX_MS` | `900_000L` (15 мин) | верхняя граница цикла |
| `GIFT_WINDOW_MIN_MS` | `120_000L` (2 мин) | нижняя граница активного окна |
| `GIFT_WINDOW_MAX_MS` | `180_000L` (3 мин) | верхняя граница активного окна |
| `GIFT_LIVES_CAP` | `7` | потолок жизней после подарка |
| `AD_SIMULATED_DURATION_MS` | `1_500L` | длительность симулированного ролика |
| `TOOL_CHARGES_CAP` | `2` | максимум зарядов Undo/Hint каждого типа |

### 4.2 Конструктор — только инжекция (запрет глобальных источников)

```kotlin
class GiftEngine(
    private val random: Random,      // никогда Random.Default внутри
    private val clock: () -> Long,   // никогда System.currentTimeMillis() внутри методов
)
```
`CampaignViewModel` получает `giftRandom: Random` и `giftClock: () -> Long` по образцу `quoteRandom`/`levelClock` (FEAT-08); статические провайдеры — по образцу `ratingStorageProvider`. В тестах — `Random(seed)` + фиксированные часы.

### 4.3 Конечный автомат предложения (State Machine)

Фазы `GiftPhase`: `IDLE` → `ACTIVE` → `IDLE` (цикл). Состояние: `phase`, `nextActivationAt: Long?`, `offerExpiresAt: Long?`, `offer: GiftOffer?` (`GiftType` + момент генерации).

- `scheduleNextCooldown(): Long` — `clock() + random.nextLong(MIN..MAX)` (обе границы включительно) → `nextActivationAt`, фаза `IDLE`.
- Переход `IDLE → ACTIVE` (тикер `GiftTimerTick`, `clock() >= nextActivationAt`): `pickGift(allLevelsUnlocked)` ФИКСИРУЕТ приз; `offerExpiresAt = clock() + random.nextLong(WINDOW_MIN..WINDOW_MAX)`; фаза `ACTIVE`.
- Переход `ACTIVE → IDLE` (тикер, `clock() >= offerExpiresAt`): окно истекло — приз сброшен, кнопка скрывается, сразу `scheduleNextCooldown()`.
- Отмена `ACTIVE → IDLE` (уход на уровень / получение награды): приз сброшен, `scheduleNextCooldown()`.
- `pickGift(allLevelsUnlocked: Boolean): GiftType` — взвешенный выбор по §3.1; при `allLevelsUnlocked == true` пул без `UNLOCK_ALL` (нормализация по 995).

Тикер: UI-интент `GiftTimerTick` раз в секунду (паттерн `TimerTick` FEAT-08, не персистится). Деактивация по возврату на карту после истечения окна обеспечивается переходом `ACTIVE → IDLE` до отрисовки кнопки (AC-GIFT-02/19).

## 5. Реклама: `domain/ads/RewardedAdPlayer.kt` (без Android SDK)

```kotlin
enum class AdResult { REWARD_EARNED, NOT_REWARDED }

interface RewardedAdPlayer {
    suspend fun showRewardedAd(): AdResult
}
```
- `SimulatedRewardedAdPlayer(durationMs: Long = AD_SIMULATED_DURATION_MS)` — чистая корутина `delay(durationMs)` → `REWARD_EARNED` (гарантирован). Индикатор «Загрузка рекламы…» рисуется по состоянию VM, не плеером.
- Тесты: `FakeRewardedAdPlayer(result: AdResult = REWARD_EARNED)` — мгновенный детерминированный ответ без задержек.
- Задел под РСЯ/VK/AppMetrica: реальная реализация появится в `data/ads/` с Android SDK; домен и VM от SDK не зависят.
- `AdResult.NOT_REWARDED` (будущий реальный SDK): диалог возвращается в состояние предложения, окно живёт до истечения, кулдаун НЕ перезапускается. Симулятор всегда `REWARD_EARNED`.

## 6. Персистентность: поворот экрана + перезапуск

### 6.1 `SavedStateHandle` (поворот, паттерн FEAT-08/10)

Ключи: `gift.phase`, `gift.nextActivationAt`, `gift.offerExpiresAt`, `gift.offeredGift` (name enum), `gift.buffs.sleepy`, `gift.buffs.shield`, `gift.buffs.headStart`, `gift.buffs.extraFigure`, `gift.undoCharges`, `gift.hintCharges`, `gift.adState` (`OFFER`/`LOADING`/`SUCCESS`), `gift.dialogOpen`.

### 6.2 `SharedPreferences` (перезапуск приложения)

Файл `campaign_gift_prefs` (образец `SharedPreferencesRatingStorage`): ключи `next_activation_at`, `offer_expires_at`, `offered_gift`, 4 флага баффов, `undo_charges`, `hint_charges`. Домен: интерфейс `domain/storage/GiftPrefs.kt` + `InMemoryGiftPrefs` (тесты); реализация `data/SharedPreferencesGiftPrefs.kt`. **Кулдаун при рестарте НЕ сбрасывается** — timestamps абсолютные.

### 6.3 Restore-логика (init VM и после поворота)

1. Загрузить из handle; при пустом handle — из `GiftPrefs`.
2. Если `phase == ACTIVE && now >= offerExpiresAt` → `IDLE` + `scheduleNextCooldown()`.
3. Если `phase == IDLE && nextActivationAt != null && now >= nextActivationAt` → немедленно `ACTIVE` (приз генерится при restore через `pickGift`).
4. `adState`/`dialogOpen` в prefs НЕ пишутся (транзиентный UI); после поворота во время загрузки реклама сбрасывается в `OFFER` (приз зафиксирован — не теряется).

## 7. MVI: интенты, состояние, ViewModel

### 7.1 Новые `UiIntent`

`ShowGiftOffer` (тап кнопки на карте), `WatchGiftAd` (тап «Смотреть рекламу»), `DeclineGiftOffer` («Позже»/«✕»), `CloseGiftSuccess` («Отлично!»), `UseGiftUndo`, `UseGiftHint`, `GiftTimerTick`.

### 7.2 Новые поля `CampaignUiState`

`giftPhase: GiftPhase`, `giftOfferTitle: String?`, `giftOfferDescription: String?`, `giftDialogOpen: Boolean`, `giftAdState: GiftAdUiState` (`OFFER | LOADING | SUCCESS(String)`), `buffSleepyBot: Boolean`, `buffShield: Boolean`, `buffHeadStart: Boolean`, `buffExtraFigure: Boolean`, `undoCharges: Int`, `hintCharges: Int`, `hintCellIndex: Int?`; производные: `giftOfferActive` (кнопка видна = `giftPhase == ACTIVE`), `activeBuffChips: List<String>` (чипы HUD), `canUseUndo` (§10.2), `giftActionLabel` («Отмена»/«Подсказка» по приоритету §10.3).

### 7.3 `CampaignViewModel` — обработчики

- **`GiftTimerTick`:** проверка порогов `nextActivationAt`/`offerExpiresAt` через `giftClock()` → переходы фаз (§4.3).
- **`ShowGiftOffer`:** только при `giftPhase == ACTIVE` — открыть диалог (`dialogOpen = true`, `adState = OFFER`); приз уже зафиксирован при активации.
- **`WatchGiftAd`:** игнорится при `adState == LOADING` (защита от дабл-тапа) или `SUCCESS`; иначе `adState = LOADING` → корутина `adPlayer.showRewardedAd()` → при `REWARD_EARNED`: начислить подарок (§8.3), `adState = SUCCESS(название)`, фаза `IDLE`, `scheduleNextCooldown()`, звук `LEVEL_WIN`; при `NOT_REWARDED`: `adState = OFFER`, окно не тронуто.
- **`DeclineGiftOffer` / `CloseGiftSuccess`:** закрыть диалог. Кнопка на карте остаётся активной до конца окна, если время не истекло (§9.3).
- **Старт партии (`CampaignPlayCurrent` / `CampaignLevelSelect`):** если предложение активно — ОТМЕНИТЬ его (фаза `IDLE`, новый кулдаун, диалог закрыт). Затем применить баффы (§10.4).
- **`UseGiftUndo` / `UseGiftHint`:** проверка `canUseUndo` / хода игрока; списать заряд; эффект §10.2/§10.3.
- **`recordLevelResult` (поражение):** если `buffShield` — жизни НЕ снимаются, щит сгорает, в `LossDialog` нейтральная плашка «Щит сберёг жизнь — жизнь не снята!» (без тега, по образцу `draw_neutral_plate`). При победе/ничьей щит НЕ сгорает (держится до первого поражения — аналитическое решение, щедрее и проще для тестов).

## 8. UI — карта-сага: кнопка подарка

### 8.1 Позиция (безопасная боковая зона, проверено по координатам FEAT-12)

- **Portrait:** `Modifier.align(Alignment.CenterEnd).padding(end = 12.dp)` — правый край, вертикальный центр экрана.
- **Landscape:** `Modifier.align(Alignment.CenterStart).padding(start = 12.dp)` — левый край (правая колонка 176.dp занята «Играть»/game-over — её не трогает).
- Геометрия 1080×2400 (Portrait): узлы занимают экран по x ≈ [0.17..0.68] (L2 … L7), тропица — центральная полоса; кнопка x ∈ [0.835·W, W−12dp] — зазор от ближайшего узла L4/L7 ≥ 40.dp; верхний HUD (< 0.10·H) и зона «Играть» + бейдж версии (> 0.85·H) не перекрываются. Landscape 2400×1080: узлы x ≥ 0.35·W — кнопка x ∈ [12dp, 68dp], зазор > 0.25·W; правая колонка не затрагивается.
- Верификация — Paparazzi-сцены `feat14_01_*`/`feat14_02_*` (AC-GIFT-14).

### 8.2 Внешний вид и состояние

- Размер `56×56.dp` (хит-зона ≥ 48.dp), радиус `16.dp`, подложка `0xCC101820` (тон HUD-карты), рамка `#FFD700` 2.dp, иконка `ic_gift_box` 32.dp по центру.
- Лёгкая пульсация: рамка/свечение alpha `0.65 → 1.0` + scale `1.00 → 1.06`, `tween(900, Reverse, InfiniteRepeatable)`; первый кадр — полная видимость (Paparazzi-friendly, alpha/scale НЕ стартуют с 0); при `ANIMATOR_DURATION_SCALE = 0` — snap без анимации.
- Тап: `HapticFeedbackType`/`VIRTUAL_KEY` (паттерн проекта) → `ShowGiftOffer`. scale-on-press `0.96`.
- `semantics { contentDescription = "Подарок за рекламу — доступен" }`; декоративных оверлеев поверх кнопки нет (клики не блокируются).
- **Видимость:** кнопка ОТРИСОВЫВАЕТСЯ только при `giftPhase == ACTIVE` (в IDLE карта чистая — без серой заглушки и «молчаливых» таймеров). Диалог открыт — кнопка под скримом (визуально видна, клики блокирует скрим).

### 8.3 Начисление подарка (после `REWARD_EARNED`)

`LIFE_PLUS_*` → жизни с капом 7 (§3.2); `UNLOCK_ALL` → механика FEAT-11 (§3.2); баффы → флаги `PendingBuffs`; инструменты → заряды `coerceAtMost(2)`. `RatingStats` НЕ изменяется нигде в этом потоке (AC-GIFT-07).

## 9. UI — `GiftOfferDialog`

### 9.1 Геометрия и центр

- Оверлей по паттерну FEAT-06 (AC-B1): `contentAlignment = Alignment.Center` — карточка СТРОГО по центру экрана (Portrait и Landscape); скрим `0xB8000000`, `clickable(indication = null)` реально блокирует клики.
- Карточка: `fillMaxWidth(0.88f)`, max width `360.dp`, радиус `20.dp`, фон `0xF2101820`, рамка `#FFD700` (alpha 0.8) 1.5.dp, padding `20.dp`; `statusBarsPadding`/`navigationBarsPadding` в расчёте доступной высоты.
- Тег `DIALOG_GIFT_OFFER` на карточке.

### 9.2 Состояния диалога (три, без «молчаливых»)

1. **`OFFER`:** иконка `ic_gift_box` 72.dp на тёмной подложке; заголовок «Подарок от Института» 20.sp ExtraBold белый; название приза 18.sp ExtraBold `#FFD700`; описание 14.sp `#CFD8DC`, `textAlign = Center`; Primary CTA «Смотреть рекламу» — `fillMaxWidth`, `heightIn(min = 56.dp)`, фон `#FEE715`, текст `#101820` 16.sp Bold, иконка видео `ic_ad_play.xml` 24.dp слева от текста, радиус `14.dp`, тег `BTN_WATCH_AD`; Secondary «Позже» — outlined: рамка `#CFD8DC` 1.5.dp, текст белый 14.sp, `heightIn(min = 48.dp)`, тег `BTN_DECLINE_GIFT`; «✕» 48×48.dp в правом верхнем углу карточки, `contentDescription = "Закрыть"`, БЕЗ testTag (урок FEAT-12: два узла с одним тегом = `AmbiguousModifierException`).
2. **`LOADING`:** содержимое заменяется на `CircularProgressIndicator` 40.dp `#FEE715` + «Загрузка рекламы…» 16.sp `#CFD8DC`; кнопки скрыты; повторный тап игнорируется (§7.3).
3. **`SUCCESS`:** иконка `ic_gift_box` 72.dp; «Подарок получен!» 24.sp ExtraBold белый; название приза `#FFD700` 16.sp; кнопка «Отлично!» — стиль Primary, `heightIn(min = 48.dp)`, тег `BTN_GIFT_OK` (дополнение к списку — единственный способ явного закрытия, anti-ui-slop).

### 9.3 Закрытие и истечение окна

«Позже»/«✕» закрывают диалог; если `now < offerExpiresAt` — кнопка на карте остаётся активной до конца окна (тап снова открывает ТОТ ЖЕ зафиксированный приз — AC-GIFT-03). Если окно истекло при открытом диалоге (`GiftTimerTick`) — диалог закрывается, кнопка скрывается, новый кулдаун (AC-GIFT-02).

## 10. UI — игровой экран: баффы, инструменты, подсказка, отмена

### 10.1 Чипы активных баффов (`ACTIVE_BUFF_BADGE`)

В `GameHudCard` под информацией об уровне — `Row` чипов (wrap): для каждого активного пассивного баффа — плашка: фон `0xCC101820`, рамка 1.dp `#FFD700` (alpha 0.6), радиус `8.dp`, padding `6×3.dp`, текст 11.sp белый (`tnum` не требуется). Теги чипов: «Сонный бот», «Щит от поражения», «Фора на старте», «Запасная фигура +1». Тег `ACTIVE_BUFF_BADGE` — на контейнере Row (уникальный узел; чипы — без тегов). `contentDescription` контейнера перечисляет активные баффы (TalkBack).

### 10.2 Кнопка тактического инструмента (`BTN_USE_GIFT_ACTION`)

- Одна кнопка в контрольном ряду HUD игры (не две!) — приоритет: **Undo → Подсказка**; после использования Undo кнопка автоматически становится «Подсказка», если есть заряд. Обоснование: единственный тег `btn_use_gift_action` должен всегда указывать на ОДИН узел (урок FEAT-12).
- Стиль: `heightIn(min = 48.dp)`, фон `0xCC101820`, рамка 1.5.dp `#4FC3F7`, текст белый 13.sp Bold + счётчик зарядов «×N» 11.sp `#CFD8DC`. При обоих зарядах рядом — инфор-чип «Подсказка ×N» (без тега, только информация).
- `canUseUndo` (кнопка «Отмена» кликабельна): партия активна, ход игрока, `!isBotThinking`, `xMoves.isNotEmpty() && oMoves.isNotEmpty()`, `undoCharges > 0`, игра не завершена. Иначе кнопка НЕ рисуется (никаких серых «молчаливых» блокировок — anti-ui-slop; заряд виден в счётчике).
- «Подсказка» кликабельна: ход игрока, `!isBotThinking`, `hintCharges > 0`.

### 10.3 Подсказка гроссмейстера

`UseGiftHint`: лучший ход игрока вычисляется через `BotEngine` (тактический слой / minimax для стороны игрока — контракт: результат `tacticalBestMove`/`minimaxBestMove` для текущего игрока); клетка сохраняется в `hintCellIndex` и подсвечивается золотым кольцом `#FEE715` 3.dp с пульсацией alpha `0.5 → 1.0` (tween 500, Reverse) поверх клетки (декоративно — клики НЕ блокирует, паттерн `vanishingOldestFigureIndex`). Сброс `hintCellIndex`: ход игрока (любой), отмена хода, конец партии. Заряд списывается при нажатии.

### 10.4 Механики баффов и Undo (контракт домена)

- **Сонный бот:** на старте следующей партии сложность бота = `EASY` (UNBEATABLE→EASY, MEDIUM→EASY); бафф сгорает после старта партии; если уровень уже EASY (L1) — бафф НЕ тратится (остаётся до уровня сложнее).
- **Щит от поражения:** сгорает ТОЛЬКО при поражении (жизнь не снимается, плашка в `LossDialog`); победа/ничья щит не тратят.
- **Фора на старте:** на старте следующей партии фигура игрока ставится в центр доски — индекс `(side² − 1) / 2` (3×3→4, 5×5→12, 9×9→40, 11×11→60); мгновенной победы не даёт (1 фигура); на VANISHING-уровнях учитывается в FIFO-лимите и является старейшей. Сгорает после старта партии.
- **Запасная фигура +1:** если следующая партия на `VANISHING_*` — `maxFigures + 1` на эту партию (инвариант FEAT-08 «лимит == победа» для этого уровня ВРЕМЕННО расширяется на +1 — осознанно, это тактический подарок); если уровень не VANISHING — бафф ХРАНИТСЯ до ближайшего VANISHING-уровня.
- **Отмена хода (Undo):** откатывает РАУНД — ход игрока и ответный ход бота: `xMoves`/`oMoves` минус по последней записи, доска восстанавливается ПОВТОРОМ (replay) усечённой истории через `CampaignEngine` (VANISHING-safe: исчезнувшая при отменённом ходе фигура возвращается; фора на старте, если применялась к этой партии, сохраняется), `vanishFlashCell` очищается, ход снова у игрока. Заряд списывается.
- Заряды инструментов живут до использования (кап 2/тип) и НЕ сгорают с окончанием партии (аналитическое решение: щедрее, нет «молчаливых» потерь).

## 11. Арт-дирекция: палитра и вектор `ic_gift_box.xml`

### 11.1 Палитра FEAT-14 (дополнение к общей)

| Роль | HEX / ARGB |
|---|---|
| Подложка кнопки/карточек HUD | `0xCC101820` |
| Фон карточки диалога | `0xF2101820` |
| Золотой акцент (рамки, заголовок приза) | `#FFD700` |
| Primary CTA (фон / текст) | `#FEE715` / `#101820` |
| Красная коробка (тело / крышка) | `#E53935` / `#C62828` |
| Лента и бант | `#FFD700`, блик `#FFF176` |
| Обводка вектора | `#101820`, 2 px |
| Вторичный текст | `#CFD8DC` |
| Скрим диалога | `0xB8000000` |
| Рамка тактического инструмента | `#4FC3F7` |
| Кольцо подсказки | `#FEE715` |

Контраст: белый/жёлтый текст на `0xCC101820` ≥ 7:1 (WCAG AA+); `#CFD8DC` на тёмном ≥ 4.5:1.

### 11.2 `app/src/main/res/drawable/ic_gift_box.xml` (VectorDrawable, viewport 48×48)

Петровичу — точная геометрия (пути/прямоугольники, всё со stroke `#101820`):
- Тело коробки: скруглённый прямоугольник (10, 20)–(38, 40), радиус 2, fill `#E53935`, stroke 2.
- Крышка: прямоугольник (7, 13)–(41, 21), радиус 1.5, fill `#C62828`, stroke 2; блик на крышке (9, 15)–(19, 17), fill `#FF8A80` alpha 0.6.
- Вертикальная лента: прямоугольник (21, 13)–(27, 40), fill `#FFD700`, stroke 1.5.
- Бант: два лепестка-эллипса — левый центр (16.5, 9) rx 5.5 / ry 4, правый центр (31.5, 9) rx 5.5 / ry 4, fill `#FFD700`, stroke 1.5; узел — круг центр (24, 11) r 3, fill `#FFF176`, stroke 1.5.
- Блик на теле: прямоугольник (12, 23)–(16, 27), fill `#FFFFFF` alpha 0.25.

### 11.3 `app/src/main/res/drawable/ic_ad_play.xml` (дополнение, viewport 24×24)

Треугольник «play» (полноэкранная иконка видео): path `M8,5 L19,12 L8,19 Z`, fill `#101820` (на жёлтой кнопке CTA — контраст ≥ 7:1). Растровые ассеты НЕ генерируются — `scripts/gen_art.ps1` в FEAT-14 не используется.

## 12. Теги (`UiTags.kt` — ТОЛЬКО дополнение; существующие константы и значения НЕ переименовывать)

| Константа | Значение | Узел |
|---|---|---|
| `BTN_GIFT_BOX` | `"btn_gift_box"` | кнопка подарка на карте |
| `DIALOG_GIFT_OFFER` | `"dialog_gift_offer"` | карточка диалога подарка |
| `BTN_WATCH_AD` | `"btn_watch_ad"` | Primary CTA «Смотреть рекламу» |
| `BTN_DECLINE_GIFT` | `"btn_decline_gift"` | «Позже» |
| `ACTIVE_BUFF_BADGE` | `"active_buff_badge"` | контейнер чипов баффов в HUD |
| `BTN_USE_GIFT_ACTION` | `"btn_use_gift_action"` | кнопка Undo/Подсказка (ОДИН узел, §10.2) |
| `BTN_GIFT_OK` | `"btn_gift_ok"` | «Отлично!» в состоянии SUCCESS (дополнение к списку ТЗ — единственный явный способ закрытия успеха) |

## 13. Критерии приёмки (Given-When-Then)

- **AC-GIFT-01 (цикл 5–15 мин).** Given инжектированные `Random(seed)` и часы; When происходит активация предложения; Then интервал до следующего предложения ∈ [300 000; 900 000] мс включительно, распределение случайно (seed-детерминированно), внутри `GiftEngine` нет `Random.Default`/`System.currentTimeMillis()`.
- **AC-GIFT-02 (истечение окна).** Given фаза `ACTIVE`, `offerExpiresAt` наступил (тикер/возврат на карту); When `clock() >= offerExpiresAt`; Then фаза `IDLE`, приз сброшен, кнопка на карте скрыта, сразу запланирован новый кулдаун.
- **AC-GIFT-03 (фиксация приза).** Given активное окно с призом X; When игрок закрыл диалог («Позже»/«✕») и открыл его повторно в том же окне; Then приз ТОТ ЖЕ X (не перебрасывается).
- **AC-GIFT-04 (исключение джекпота).** Given `campaignState.allLevelsUnlocked == true`; When `pickGift` вызван 1000 раз; Then `UNLOCK_ALL` НЕ выпал ни разу; остальные 9 типов в пуле.
- **AC-GIFT-05 (начисление всех 10 призов).** For each `GiftType`; When подарок начислён после `REWARD_EARNED`; Then эффект применён корректно: жизни +1/+2/+3 (кап 7), `allLevelsUnlocked = true` + `lives = maxOf(lives, 5)`, баффы/заряды установлены.
- **AC-GIFT-06 (честность рейтинга).** Given любые исходные `RatingStats`; When начислён ЛЮБОЙ из 10 призов; Then `RatingStats.totalScore`, `levelBestScores`, `losses`, `bestCampaignScore`, `campaignHistory` и ступени карьеры НЕ изменились.
- **AC-GIFT-07 (щит).** Given бафф «Щит» активен; When партия завершилась поражением; Then жизни НЕ сняты, щит сгорает, в LossDialog плашка «Щит сберёг жизнь»; при победе/ничьей щит НЕ сгорает.
- **AC-GIFT-08 (сонный бот).** Given бафф активен, уровень L6/L7 (UNBEATABLE); When партия стартовала; Then сложность бота = EASY на эту партию, бафф израсходован; на уровне L1 (EASY) бафф НЕ тратится.
- **AC-GIFT-09 (фора на старте).** Given бафф активен; When партия стартовала; Then фигура игрока стоит в индексе `(side²−1)/2`, ход первый у игрока/бота по правилам уровня, мгновенной победы нет; на VANISHING фигура учитывается в FIFO-лимите.
- **AC-GIFT-10 (запасная фигура).** Given бафф активен; When стартовал не-VANISHING уровень; Then бафф сохранён; When затем стартовал VANISHING-уровень; Then `maxFigures` этой партии = базовый + 1, бафф израсходован.
- **AC-GIFT-11 (Undo).** Given партия с ≥1 ходом игрока и ответным ходом бота, заряд Undo; When нажата кнопка инструмента «Отмена»; Then доска и `xMoves`/`oMoves` откачены на 1 раунд (replay усечённой истории, VANISHING-safe: исчезнувшая фигура восстановлена), ход снова у игрока, заряд списан.
- **AC-GIFT-12 (подсказка).** Given ход игрока, заряд подсказки; When нажата кнопка «Подсказка»; Then `hintCellIndex` = лучший ход `BotEngine` для стороны игрока, клетка подсвечена, заряд списан; подсветка снята после хода игрока/отмены/конца партии.
- **AC-GIFT-13 (диалог).** Given активное предложение; When тап по `btn_gift_box`; Then `dialog_gift_offer` виден, карточка СТРОГО по центру (Alignment.Center), скрим `0xB8000000` блокирует клики, `btn_watch_ad` ≥ 48.dp, «Позже»/«✕» ≥ 48.dp, весь текст на русском.
- **AC-GIFT-14 (кнопка на карте).** Given фаза `ACTIVE`; When карта отрисована в Portrait и Landscape; Then `btn_gift_box` ≥ 48.dp (факт 56.dp), НЕ перекрывает `level_node_1..7`, верхний HUD, «Играть» и бейдж версии; подложка контрастная, пульсация видна; в IDLE кнопка скрыта.
- **AC-GIFT-15 (реклама).** Given `SimulatedRewardedAdPlayer`; When «Смотреть рекламу»; Then индикатор «Загрузка рекламы…» ≥ 1.5 с, затем гарантированный `REWARD_EARNED`, состояние «Подарок получен!», кнопка деактивирована/скрыта, запущен новый таймер 5–15 мин; дабл-тап во время загрузки игнорируется.
- **AC-GIFT-16 (персистентность).** Given активный кулдаун/окно/баффы/заряды; When поворот экрана ИЛИ перезапуск приложения (новый VM с тем же handle/prefs); Then фаза, timestamps, приз, баффы и заряды восстановлены; кулдаун НЕ сброшен рестартом.
- **AC-GIFT-17 (уход на уровень).** Given активное предложение; When игрок выбрал уровень («Играть»/узел); Then предложение отменено, кулдаун перезапущен, баффы/инструменты (полученные ранее) применены к этой партии.
- **AC-GIFT-18 (скриншоты и тесты).** Given сборка; When `./gradlew testDebugUnitTest updateDocsScreens --console=plain -q`; Then все юнит-тесты зелёные, в `docs/screens/` 5–7 PNG с префиксом `feat14_` (§15), фильтр `UpdateDocsScreensTask` дополнён `feat14_`.

## 14. Граничные случаи

1. **Поворот экрана при открытом диалоге / загрузке рекламы:** диалог и приз восстановлены (§6.3); LOADING сбрасывается в OFFER (симулятор мгновенно перезапускаем).
2. **Дабл-тап «Смотреть рекламу»:** второй тап игнорируется (`adState == LOADING`), двойное начисление невозможно.
3. **Окно истекло при открытом диалоге:** диалог закрывается автоматически, новый кулдаун.
4. **Жизни у потолка 7:** подарок «+3» даёт фактический прирост до капа; в SUCCESS-плашке — фактическое число.
5. **`UNLOCK_ALL` при 7/7 пройденных:** допустим (lives top-up до 5), открытие уровней no-op; из пула исключается только по `allLevelsUnlocked == true`.
6. **Undo без ходов / во время «Бот думает…».**»:** кнопка не рисуется (§10.2) — никаких серых блокировок.
7. **Пустое состояние баффов:** чипов нет — контейнер `ACTIVE_BUFF_BADGE` не рисуется вовсе (пустая плашка = шум).
8. **Landscape-карта:** кнопка слева (правая колонка 176.dp — «Играть»/game-over), узлы не затрагиваются (§8.1).
9. **Системные панели:** кнопка и диалог внутри `statusBarsPadding`/`navigationBarsPadding`-слоёв; на 48.dp-кнопках не экономим.
10. **Reduce Motion:** `ANIMATOR_DURATION_SCALE = 0` → пульсация и scale-on-press через snap (compose-game-feel).

## 15. Тесты и скриншоты (план для Кузьмича)

### 15.1 Юнит-тесты

- `GiftEngineTest`: границы кулдауна 300 000/900 000 и окна 120 000/180 000 (включительно); переходы фаз по тикку; фиксация приза в окне; исключение `UNLOCK_ALL` при `allLevelsUnlocked == true` (1000 вызовов); весовое распределение (частоты ±допуск на seed); детерминизм `Random(seed)`.
- `Feat14CampaignViewModelTest`: полный цикл активация→диалог→реклама→начисление→новый таймер; отмена при уходе на уровень; истечение окна при возврате на карту; начисление каждого из 10 призов (parametrized); щит на поражении (жизни целы) и при победе/ничьей (щит не сгорает); сонный бот (L6/L7→EASY, L1 без траты); фора в центр `(side²−1)/2`; запасная фигура (хранение до VANISHING, +1 к лимиту); Undo — откат `xMoves`/`oMoves` на 1 раунд + VANISHING-replay; подсказка — `hintCellIndex` из BotEngine; отсутствие влияния на `RatingStats` для всех 10 призов; поворот через `SavedStateHandle`; перезапуск через `InMemoryGiftPrefs` (кулдаун не сброшен); дабл-тап рекламы; кап жизней 7.
- `Feat14AdPlayerTest`: симулятор гарантированно `REWARD_EARNED` ≥ duration; фейк — мгновенный детерминизм; `NOT_REWARDED` → возврат в OFFER без перезапуска кулдауна.

### 15.2 Paparazzi-сцены (префикс `feat14_`, 5–7 экранов, `updateDocsScreens`)

1. `feat14_01_map_gift_active_portrait` — карта с активной пульсирующей кнопкой подарка (Portrait).
2. `feat14_02_map_gift_active_landscape` — то же в Landscape (кнопка слева, правая колонка цела).
3. `feat14_03_gift_offer_dialog` — `GiftOfferDialog` (OFFER) по центру, Portrait.
4. `feat14_04_gift_offer_dialog_landscape` — диалог в Landscape.
5. `feat14_05_ad_loading` — состояние «Загрузка рекламы…».
6. `feat14_06_gift_success` — «Подарок получен!» + «Отлично!».
7. `feat14_07_hud_buff_and_tool` — игровой HUD: чипы баффов (`active_buff_badge`) + кнопка Undo/Подсказки + подсветка подсказки на доске.

Сцены строятся на детерминированных VM (фиксированный seed, фиксированные часы, `FakeRewardedAdPlayer`); первый кадр пульсации — полная видимость (Paparazzi-friendly).

## 16. План реализации (Sub-tasks для Петровича)

1. **Домен:** `domain/gift/GiftModels.kt` (enum, константы, описания), `domain/gift/GiftEngine.kt` (§4), `domain/ads/RewardedAdPlayer.kt` (§5), `domain/storage/GiftPrefs.kt` + `InMemoryGiftPrefs`.
2. **Данные:** `data/SharedPreferencesGiftPrefs.kt` (`campaign_gift_prefs`).
3. **Presentation:** поля `CampaignUiState` (§7.2), интенты (§7.1), обработчики `CampaignViewModel` (§7.3, §8.3, §10.4), провайдеры `giftRandomProvider`/`giftClockProvider`/`giftPrefsProvider`/`adPlayerProvider`, `saveState`/`restoreState` + restore-логика (§6.3), интеграция баффов в старт партии и `recordLevelResult` (щит), Undo-replay через `CampaignEngine`, подсказка через `BotEngine`.
4. **UI (CampaignScreen.kt):** кнопка подарка (§8.1/§8.2 — анкоры Portrait/Landscape), `GiftOfferDialog` (§9 — три состояния, центр, скрим), чипы баффов + кнопка инструмента + подсветка подсказки (§10), интеграция в `GameHudCard`.
5. **Ресурсы:** `app/src/main/res/drawable/ic_gift_box.xml` (§11.2), `ic_ad_play.xml` (§11.3). Растровая генерация НЕ требуется.
6. **Теги:** `UiTags.kt` — 7 констант §12 (только дополнение).
7. **Тесты:** §15.1 (три класса); golden-PNG не переснимать, если не сломались (Paparazzi-сцены FEAT-14 не трогают старые composables, кроме GameHudCard — проверить регресс feat06–feat13).
8. **Скриншоты:** фильтр `UpdateDocsScreensTask` дополнить `feat14_`; 7 сцен §15.2; прогон `./gradlew compileDebugKotlin updateDocsScreens --console=plain -q`.
9. **Документация:** обновить `docs/ARCHITECTURE.md` (раздел FEAT-14: классы, теги, тесты), перезаписать `docs/reports/petrovich.md`, статус `READY_FOR_BUILD_CHECK`.

**Definition of Done фичи:** все AC-GIFT-01..18 зелёные; `testDebugUnitTest` 100%; 7 PNG `feat14_*` в `docs/screens/`; код чистый (домен без Android SDK), UTF-8/LF.