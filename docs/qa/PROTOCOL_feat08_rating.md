# QA-ПРОТОКОЛ FEAT-08: Рейтинг кампании, кубки, таймер (feat/rating-and-trophies)

**Агент:** Кузьмич (qa-engineer)
**Дата:** 20.12.2026
**QA_ATTEMPT:** 0 → 0 (цикл не увеличен, багов не найдено)
**Вердикт:** ✅ **APPROVED** → статус `READY_FOR_VISUAL_REVIEW`, следующий агент — Семёныч (`game-analyst`)

## Прогон CI (реальный запуск, без -q)

Команда: `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain`

- **Exit code: 0**, `BUILD SUCCESSFUL in 1m 6s` (37 actionable tasks: 8 executed, 29 up-to-date).
- JUnit XML (25 сьютов): **188 тестов, 0 failures, 0 errors, 0 skipped**.
- `recordPaparazziDebug` + `updateDocsScreens` отработали, 8 сцен feat08_* перезаписаны.

## Критерии приёмки (SPEC §6 + пункты заказчика)

| # | Критерий | Результат | Доказательства |
|---|----------|-----------|----------------|
| 1 | Рейтинг и персистентность | ✅ PASS | `RatingEngineTest` (11): пример §2.2 L4 MEDIUM 100s/3 жизни/WIN/15 ходов → ровно **2900**; BasePoints 1000/1500/2500/5000; коэфф 1.0/1.2/1.5; SpeedBonus ParTime 45–300; lives×150; WIN+200/DRAW+100/LOSS−400/REMATCH−100; штраф (moves−par)×50. `Feat08CampaignViewModelTest`: AC-01 (формула+время+storage), поворот через SavedStateHandle, SharedPreferencesRatingStorage (Bundle-safe строки). |
| 2 | Таймер | ✅ PASS | `LevelTimer` (инжектированные часы): старт с первого хода игрока (`movesMade==0`), `pause()` в `recordLevelResult`, `reset()` при уходе на карту/рематче. Тест «паузится на модалке и не копит время»: TimerTick после победы при now=500s даёт прежние 60s. HUD: «Время: м:сс» (тест: `timerText=="1:15"` при 75s). |
| 3 | Процентиль | ✅ PASS | Таблица §2.3: <5000→5%, ≥15000→30%, ≥35000→65%, ≥55000→90%, ≥75000→99.8%. AC-02: 35000 → «Вы лучше 65% игроков». Тесты границ (4999/15000/35000/55000/75000) зелёные. |
| 4 | 60 фраз / 6 тиров | ✅ PASS | `QuoteDatabase.quotes` — 60 строк, сверено с SPEC §3 дословно; 6 тиров × 10; `tierOfIndex=i/10+1`. AC-03: `PhraseSelectorTest` (6) — окно last-15 исключается (30 итераций), фолбэк при вычерканном тире, Tier 6 только 50..59. Тиры в VM: поражение → coerceAtMost(2), финал L7 → Tier 6 (тесты). |
| 5 | Золотой кубок | ✅ PASS | `FinalScreen`: `ic_trophy_gold` 120dp (`trophy_gold`), рейтинг (`rating_score`), процентиль, `finalQuote` Tier 6, кнопки «Рейтинг» и «Начать новую кампанию» (`btn_new_campaign`). Тест: победа L7 7/7 → `isFinalVictory`, фраза индекс ≥ 50, «Вы лучше 99.8% игроков». Скрин feat08_03 (148 420 bytes, валидный PNG). |
| 6 | Сломанный деревянный кубок | ✅ PASS | `LossDialog`: `ic_trophy_broken_wood` 120dp (`trophy_broken_wood`), текущий рейтинг, `lossQuote` Tier 1–2. Тест VM: поражение → индекс фразы 0..19. Скрин feat08_04 (137 073 bytes). |
| 7 | Баланс L4 + VANISHING-индикаторы | ✅ PASS | `LevelInfo(4, VANISHING_5X5, …, 5, 3, 3)` — maxFigures=3 **и** winCondition=3 (инвариант «лимит == победа» restored, обоснование в ARCHITECTURE §9). «Фигур на поле: X / max» (`figures_counter`) + «Старейшая фигура исчезнет на следующем ходу» (`vanishing_indicator`) на всех трёх VANISHING. Тест: лимит 3, предупреждение, `vanishingOldestFigureIndex==0`. Скрин feat08_05. |
| 8 | Гомоку L7 | ✅ PASS | Ячейка `PAN_CELL_SIZE=44.dp` фиксирована; `detectDragGestures` 2D (dx+dy, minPan-клампы); зум «+»/«−» шаг 25% с клампом 75..150 в VM (тест AC-05: −25/−50→75, +25/+100→150); «Центр» (`gomoku_center_btn`) — камера к `lastMoveIndex` (тест: индекс 59). Расширение 11→15 (`expandBoard`, margin 2, сдвиг истории) не тронуто — регрессионные тесты FEAT-07 зелёные. Скрин feat08_06. |
| 9 | Landscape | ✅ PASS | Карта: Row с `statusBarsPadding()`, правая колонка `width(176.dp)` с «Играть» — физически вне зоны карты, узел L1 не перекрывается (AC-06). Игровой экран: `Box(modifier=Modifier.statusBarsPadding())` вокруг `GameBoardArea` + резерв 48.dp в `boardSquare`. Скриншоты feat08_07/08 (373/367 KB). |
| 10 | Скриншоты | ✅ PASS | Все 8 сцен feat08_* в `docs/screens/`: валидный PNG (сигнатура `89 50 4E 47`), размеры 109–390 KB, свежие (recordPaparazzi переснял в этом прогоне). Примечание: модель не принимает image-вход — визуальная верификация «глазами» передана Семёнычу (его прямая задача Этапа 5). Фильтр `updateDocsScreens` = feat06_/feat07_/feat08_, регрессионные скриншоты не попадают. |

## Кодировка

Все новые исходники и тесты FEAT-08 проверены байтово: **UTF-8 без BOM, LF** (BOM=False, CRLF=False).

## Замечания (не блокеры)

- SPEC §5.2 упоминает pinch-to-zoom; реализованы кнопки «+»/«−» (в брифе заказчика это допустимая альтернатива). Кламп 75–150% и ячейка 44dp — по ТЗ. На заметку Семёнычу для UX-аудита.
- Финальная верификация «глазами» невозможна для Кузьмича (модель без image-входа) — 8 PNG формально валидны, визуальное качество подтверждает Семёныч.

## Что запушено

`docs/reports/kuzmich.md`, `docs/qa/`, `docs/screens/` — без кода `src/main/` (релизный пуш после одобрения Семёныча — Петрович).

— Кузьмич. Молоток опущен до следующего бага.