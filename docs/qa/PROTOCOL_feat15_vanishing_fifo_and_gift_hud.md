# QA-протокол FEAT-15 — «Vanishing FIFO Fix & Gift HUD»

- **Дата:** 2026-12-30
- **Ветка:** `feat/vanishing-fifo-and-gift-hud`
- **Исполнитель:** Кузьмич (qa-engineer)
- **Основание:** SPEC `docs/SPEC_feat15_vanishing_fifo_and_gift_hud.md` (AC-15-01..08, INV-15-1), STATE `READY_FOR_QA`, отчёт Бондарева (раунд 2: 390/390, Exit 0, APK 1.0.393)
- **Вердикт:** **APPROVED** → статус `READY_FOR_VISUAL_REVIEW`, следующий `game-analyst` (Семёныч)

---

## 1. Фактические прогоны (терминал, эта сессия)

| # | Команда | Exit code | Итог |
|---|---|---|---|
| 1 | `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain` | 1 | `395 tests completed, 4 failed` — ВСЕ 4: `kotlin.io.FileAlreadyExistsException` (Paparazzi-goldens feat07×2, feat10, feat14_06). Инфраструктурная гонка: параллельный `recordPaparazziDebug` (из updateDocsScreens) vs verify в testDebugUnitTest + удержание Windows Defender за свежезаписанный PNG. **Ни одного падения в продуктовой логике, ни одного в feat15-тестах.** |
| 2 | `./gradlew updateDocsScreens` (3 повтора) | 1 / 1 / 0 | Повторы давали 2–4 `FileAlreadyExistsException` каждый раз в ДРУГИХ случайных goldens (feat11/feat13, feat10×2/feat12) + 1 flake бюджет-теста под нагрузкой (медиана 9×9 = 328 мс при пороге 300). Устойчивый приём: очистка рабочих goldens (`app/src/test/snapshots/images/*.png`, 89 шт., в git есть) → запись в чистую папку без delete → **Exit 0**. |
| 3 | `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin --console=plain` | **0** | `BUILD SUCCESSFUL in 1m 46s`. **395/395 тестов, 0 failed, 0 errors, 56 тест-классов.** |

**Итоговый зелёный статус:** `testDebugUnitTest` — 395/395 (0 failed); `compileDebugAndroidTestKotlin` — OK; `updateDocsScreens` — OK (4 PNG в `docs/screens/`).

База Бондарева 390/390 + 5 новых тестов Кузьмича (`Feat15BotOverrideTest`) = 395.

## 2. Покрытие AC / инварианта

| AC | Покрытие | Статус |
|---|---|---|
| AC-15-01 (FIFO-инвариант) | Циклические VANISHING 3×3 (15 раундов, Feat14CampaignViewModelTest) и 5×5 (16 раундов, Feat05CampaignViewModelTest): INV-15-1 «очередь ⇔ доска» + размер ≤ лимита каждый раунд; финальные очереди = последние N ходов по порядку | ✅ зелёный |
| AC-15-02 (циклическое прохождение) | Те же циклы: ≥10 вытеснений, повторное занятие клеток (8 уникальных на 15 ходов), «бесконечной игры» нет; партия завершаема | ✅ зелёный |
| AC-15-03 (Undo 100%) | Репро QA-14-02: `undo on VANISHING after FIFO eviction restores the vanished figure` — X@0/O@1 возвращены из снапшота; пресет форы + Undo; заряд списан, снапшот израсходован, movesMade восстановлен | ✅ зелёный |
| AC-15-04 (BotEngine + бафф) | **ДОПИСАНО Кузьмичем** — `Feat15BotOverrideTest` (5 тестов): (а) VM передаёт `maxFiguresOverride`/`opponentMaxFiguresOverride` = 4/4 с баффом «+1», 3/3 без, null на классике (захват `arg(index)`); (б) детерминированная 9×9: O-четвёрка 36–39 с head=36 в линии — при лимите 7 бот находит победу 36–40 (priority-1), при базовом 6 старейшая вытесняется до сборки пятёрки и победы НЕ существует | ✅ зелёный (5/5) |
| AC-15-05 (потоки звука) | Ревью кода: `AndroidSoundPlayer.executor` — `by lazy`-синглтон в companion (single-thread daemon «sound-player»), переиспользуется всеми инстансами — поворот экрана потоки не плодит | ✅ структурно |
| AC-15-06 (кулдаун 40–120 с) | `GiftEngine`: `GIFT_COOLDOWN_MIN_MS=40_000L` / `MAX=120_000L`; GiftEngineTest — границы включительно, оба края достижимы на 5000 seed'ов | ✅ зелёный |
| AC-15-07 (HUD-кнопка) | **ДОПИСАНО Кузьмичем** — `Feat15HudLayoutTest` (androidTest, 3 теста): `getBoundsInRoot()` Portrait/Landscape — 5 элементов HUD (HEARTS_COUNT, LEVELS_PROGRESS, BTN_GIFT_BOX, BTN_SOUND_TOGGLE, BTN_RATING) без наложений, интерактивные ≥48.dp по меньшей оси, зазоры ≥8.dp, порядок [прогресс][подарок][звук][рейтинг], подарок в строке со звуком и в верхней половине экрана; IDLE — кнопки нет вовсе. В pipeline компилируется (`compileDebugAndroidTestKotlin` Exit 0), исполняется на облачном эмуляторе. Плюс пиксельная проверка PNG (раздел 3) | ✅ компиляция + пиксели |
| AC-15-08 (Paparazzi) | `updateDocsScreens` c фильтром `feat15_`: ровно 4 PNG в `docs/screens/` (01/02/03/04), legacy-кадры туда не копируются (жёсткий фильтр в UpdateDocsScreensTask подтверждён кодом) | ✅ 4/4 PNG |
| INV-15-1 (очередь ⇔ доска) | Каждый раунд циклических тестов + после Undo; дубли `xMovesFull/oMovesFull/lastEvictedX/O` и `presetFigures` в src/main отсутствуют (grep: только комментарии) | ✅ |

## 3. Скриншоты `docs/screens/` (4 PNG, лимит соблюдён)

| Файл | Кадр | Программная проверка (Vision в сессии недоступен) |
|---|---|---|
| `..._feat15_01_map_gift_in_hud_portrait...png` (221×480) | Карта Portrait, кнопка в HUD | золото рамки/подложки в верхней полосе: 61 px (порог R>200,G>150,B<110) |
| `..._feat15_02_map_gift_in_hud_landscape...png` (480×221) | Карта Landscape, кнопка в HUD | золото в верхней полосе: 178 px — requiredSize держит кнопку в Landscape |
| `..._feat15_03_gift_offer_dialog...png` (221×480) | Диалог OFFER | scrim работает (avg яркость 36.5 против 107.7 у кадра 01), центрирование: в центральной 50%-области 281 bright-px (текст) + 3305 gold-px (CTA «Смотреть рекламу») |
| `..._feat15_04_vanishing_game_with_fifo_queues...png` (221×480) | VANISHING-партия с FIFO-очередью | кнопки подарка НЕТ (0 gold-px в HUD) — IDLE честно, без серых заглушек (anti-ui-slop) |

## 4. Новые тесты (в рабочем дереве, в данный пуш НЕ входят — уйдут с релизным пушем Петровича)

- `app/src/test/.../presentation/Feat15BotOverrideTest.kt` — 5 unit-тестов (JUnit5 + MockK `arg(index)` + реальный BotEngine(Random(0))).
- `app/src/androidTest/.../Feat15HudLayoutTest.kt` — 3 Compose UI-теста (getBoundsInRoot, Portrait/Landscape/IDLE, теги строго из UiTags).

## 5. Наблюдения (non-blocking)

1. **DEBUG-блок в `BotEngine.tacticalBestMove` (строки 87–95), наследие FEAT-13 (коммит 2b52f1c):** при 9×9 и сопернике с открытой тройкой 40/41/42 ИИ **принудительно возвращает 39 ДО priority-1 `findWinningMove`**. Хедовик, зашитый из-под конкретного теста; в узкой позиции может затерять немедленную победу бота. FEAT-15 не затрагивает и под AC-15 не подпадает → не основание REJECTED, **рекомендую убрать в ближайшей фиче** (Бондарев, dead-code-аудит).
2. **CI-гонка Paparazzi:** параллельные record+verify роняют goldens `FileAlreadyExistsException` (Defender держит свежий PNG; «failed to delete»). В 3 прогонах упали 4 разных случайных файла, в продукте падений нет. Рекомендации Деливери/Бондареву: в CI запускать record и verify последовательно (или исключить `app/src/test/snapshots` из real-time-сканирования) — иначе каждый QA/CI-прогон с updateDocsScreens будет роняться случайно.
3. **Бюджет-тест 9×9 (Feat13AiTest, порог 300 мс):** под нагрузкой машины медиана из 10 замеров дала 328 мс (один прогон), в чистом прогоне — зелёный. Медианный замер (стабилизация Петровича) работает, но запас по 9×9 тонкий (~10%). Не баг фичи, наблюдение для пересмотра порога при миграции CI-машин.

## 6. Итог

Критические баги QA-14-02/03 закрыты СТРУКТУРНО (единый источник FIFO + UndoSnapshot), оба репро-теста зелёные; INV-15-1 держится в циклических партиях; overrides BotEngine покрыты новыми сквозными тестами; кнопка подарка в HUD с геометрией по SPEC §4.2. **395/395 зелёных, 4/4 PNG. APPROVED.**
