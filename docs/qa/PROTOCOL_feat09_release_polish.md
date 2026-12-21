# Протокол QA — FEAT-09 Release Polish

**QA-инженер:** Кузьмич
**Дата:** 21.12.2026
**Ветка:** `feat/release-polish-and-sound`
**Спека:** `docs/SPEC_feat09_release_polish.md` (AC-01…AC-08)

## 1. Итоги CI-прогонов

### Прогон 1 (совместный вызов) — инфраструктурный флаяк
`./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain`
→ **Exit code: 1**, BUILD FAILED in 1m 34s, 225 tests / **3 failed**. Лог: `docs/qa/qa_feat09_full.log`.

Разбор падений (все три — НЕ дефекты `src/main/`):
1. `Feat07LandscapeSnapshotsTest.feat07_sagaMapLandscape` и `feat07_landscapeBoardTwoColumns` —
   `kotlin.io.FileAlreadyExistsException: Tried to overwrite the destination, but failed to delete it`
   при копировании PNG в `app/src/test/snapshots/images/` (стек: `Paparazzi.snapshot` → `copyTo`).
   Причина: конфликт record-режима Paparazzi при совместном вызове `testDebugUnitTest` +
   `updateDocsScreens` (зависит от `recordPaparazziDebug`) в одном graph-вызове + блокировка файлов Windows.
2. `Feat06Engine9x9Test.AC-04 bot move on partially filled 9x9 LARGE fits 500ms budget` — 682 мс > 500 мс.
   Тайминг-тест под нагрузкой совместного прогона; в изолированном прогоне (Exit 0) зелёный.
   Контроль: CI Бондарева на том же коде — 225/225, Exit 0.

### Прогон 2 — изолированный (по отдельности, как рекомендовал Кузьмич)
1. `./gradlew testDebugUnitTest --console=plain` → **Exit code: 0**, BUILD SUCCESSFUL in 1m 7s.
   Лог: `docs/qa/qa_feat09_rerun_tests.log`. Итог по XML-отчётам: **225/225** (0 failed, 0 errors, 0 skipped).
   `Feat06Engine9x9Test.AC-04 budget 9x9` — **зелёный** (точное мс не логируется: тест печатает
   elapsed только при падении; зелёный прогон означает < 500 мс).
2. `./gradlew updateDocsScreens --console=plain` → **Exit code: 0**, BUILD SUCCESSFUL in 1m 3s.
   Лог: `docs/qa/qa_feat09_rerun_screens.log`. `docs/screens/` пересняты и актуальны.

**Вывод:** первый прогон — инфраструктурный флаяк (record-режим Paparazzi + тайминг под нагрузкой),
не баг приложения. Изолированные прогоны — 100% зелёные.

## 2. Таблица критериев приемки

| AC | Результат | Доказательства |
|----|-----------|----------------|
| AC-01 (AI Threat Search) | **PASS** | `Feat09BotEngineTest` (11 тестов): немедленная победа/блок чётвёрок 5×5/9×9/11×11, блок открытых троек, вилка `[59,60,62]→61`, FIFO VANISHING через `CampaignEngine.evaluateVanishingBoard` (строки 153–182), бюджеты < 300 мс на 9×9/11×11/15×15 (187–233). Код: `BotEngine.kt:41-50` (Threat Search перед minimax при `board.size >= TACTICAL_MIN_BOARD`), `GameModels.kt:44-53` (L3–L7 = UNBEATABLE). |
| AC-02 (Карта-сага) | **PASS** | `CampaignScreen.kt:182-187` — `ContentScale.Crop` + `fillMaxSize` (чёрных полос нет); координаты 7 узлов `:489-497`, узлы 6 (0.33, 0.28) и 7 (0.55, 0.19) разнесены. Скрины: `feat09_01_map_portrait` (461×1000), `feat09_02_map_landscape` (1000×461). Визуальный контроль — программно (см. §4). |
| AC-03 (Диалоги) | **PASS** | `CampaignScreen.kt:1419` «Победа!», `:1427` «Уровень пройден», `:1434-1458` плашка `WIN_BONUS_PLATE` с сердцем #FF5252 и «+1» без скобок; `:1513-1530` — `ic_trophy_broken_wood` при `lives <= 0` + «Кампания провалена» (`:1535`), иначе `ic_broken_heart`; `:1490` Landscape-иконка 72.dp, `:1507` без вертикального скролла в Landscape, кнопки «Заново»/«На карту» `heightIn(min = 48.dp)` (`:1573,1595`). Скрины: `feat09_04`, `feat09_05`. |
| AC-04 (Зум Гомоку) | **PASS** | `CampaignScreen.kt:1010-1040` — кнопки «−»/«+» 48.dp, `contentPadding = PaddingValues(0.dp)`, 24.sp Bold, теги `BTN_ZOOM_OUT`/`BTN_ZOOM_IN`; `CampaignViewModel.kt:623-628` кламп `coerceIn(75, 150)`, `:997-998` константы, шаг `ZOOM_STEP_PERCENT = 25` (`CampaignScreen.kt:127`); тест клампа `Feat08CampaignViewModelTest:179-187` (75 снизу, 150 сверху). Скрин: `feat09_03_gomoku_zoom_buttons`. |
| AC-05 (Рейтинг L1–L4) | **PASS** | `RatingEngineTest`: `SPEC example L4 gives exactly 1175 points`; `campaign rating sums best scores minus loss penalty` (Σbest − 150×losses); `best-per-level never inflates on replay`; `scenario L1-L4 good play lands in 2500-4000 (AC-05)` с процентилем 45–55%. Скрин: `feat09_06_rating_screen_llm_quote` (4500 = 4650 − 150, «Вы лучше 60% игроков» — утверждения в тесте). |
| AC-06 (Рейтинг L1–L7) | **PASS** | `RatingEngineTest.scenario L1-L7 ideal play reaches at least 8500 (AC-06)`: ≥ 8500 и процентиль ≥ 90%. |
| AC-07 (Звук) | **PASS** | `SoundManagerTest` (6 тестов): no-op плеер, выключенный/включённый звук, падающий плеер и провайдер — без падений; `CampaignViewModel` тесты тумблера (переживает поворот через SavedStateHandle и перезапуск через SoundPreferences). 7 событий: `AndroidSoundPlayer.kt:25-31` (CLICK_X 440 Гц / CLICK_O 523.25 Гц — разные тоны, VANISH_SWOOSH, LEVEL_WIN, LIFE_LOSS/GAME_LOSS, L7_FINALE), PCM-генерация кодом, без внешних файлов. Тогл `BTN_SOUND_TOGGLE` ≥ 48.dp: `CampaignScreen.kt:303` (HUD карты), `:900` (игровой HUD), `UiTags.kt:78`. SharedPreferences: `SharedPreferencesSoundPreferences`. |
| AC-08 (Тесты) | **PASS** | Изолированный прогон: **225/225**, 0 failed/errors/skipped, Exit code 0 (`qa_feat09_rerun_tests.log`, XML-агрегация). Первый прогон 3 failed — инфраструктурный флаяк, разобран в §1. |

**Итог: 8/8 AC PASS.**

## 3. Скриншоты `docs/screens/` (пересняты `updateDocsScreens`, Exit 0)

Всего 29 PNG (23 регрессионных feat06–08 + 6 сцен feat09). Все валидны программно
(System.Drawing: корректные заголовки PNG, размеры 461×1000 portrait / 1000×461 landscape,
размеры файлов 132–653 КБ — ни одного пустого/битого):

| Файл | Сцена | Размер |
|------|-------|--------|
| `..._feat09_01_map_portrait.png` | Карта-сага Portrait: Crop-фон, S-тропа, 7 узлов, тогл звука, «Рейтинг 2150» | 461×1000, 619 КБ |
| `..._feat09_02_map_landscape.png` | Карта-сага Landscape: Crop на весь экран, HUD не перекрывает узлы | 1000×461, 652 КБ |
| `..._feat09_03_gomoku_zoom_buttons.png` | Гомоку 11×11: кнопки «−»/«+», «Масштаб: 100%», «Центр» | 461×1000, 328 КБ |
| `..._feat09_04_loss_broken_heart_landscape.png` | LossDialog Landscape, жизни > 0: разбитое сердце, кнопки без скролла | 1000×461, 145 КБ |
| `..._feat09_05_loss_broken_trophy_zero_lives.png` | LossDialog, жизни = 0: сломанный деревянный кубок, «Кампания провалена» | 461×1000, 135 КБ |
| `..._feat09_06_rating_screen_llm_quote.png` | Экран рейтинга: 4500 баллов, «Вы лучше 60% игроков», LLM-фраза | 461×1000, 218 КБ |

## 4. Ограничения проверки

**Визуальный просмотр PNG недоступен** текущей QA-модели (без image-входа) — та же ситуация,
что зафиксировал Семёныч на UX-аудите FEAT-08. Валидация скриншотов проведена программно:
(а) корректность PNG-заголовков и размеров (System.Drawing); (б) содержание сцен подтверждено
утверждениями Paparazzi-тестов (`assertEquals` на прогресс/баллы/процентиль/жизни в
`Feat09ScreenSnapshotsTest` и `Feat09LandscapeSnapshotsTest`); (в) соответствие UI-кода спеки
(строки приведены в §2). Финальный визуальный контроль — за Семёнычем (этап 5 конвейера).

## 5. Дефекты

**Не найдено.** Дефектов в `src/main/` нет. Замечание (не блокер, уже принято Бондаревым):
deprecation-конструктор `AudioTrack` (`AndroidSoundPlayer.kt:40`). Инфраструктурная заметка:
не запускать `testDebugUnitTest` и `updateDocsScreens` одним вызовом на Windows — record-режим
Paparazzi конфликтует с блокировкой golden-PNG (см. §1, прогон 1).

## 6. Вердикт

**APPROVED.** 8/8 AC PASS, 225/225 тестов зелёных (изолированный прогон, Exit 0),
скриншоты feat09_* актуальны и валидны. Статус: `READY_FOR_VISUAL_REVIEW`, следующий — Семёныч.