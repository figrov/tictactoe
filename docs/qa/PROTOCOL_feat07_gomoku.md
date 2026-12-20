# QA-Протокол FEAT-06-FIX + FEAT-07 (Гомоку) — Кузьмич

Дата: 20.12.2026 | Ветка: `feat/saga-map-7-levels` | QA_ATTEMPT: 0/3

## Фактический прогон (без `-q` у CI, но с `-q` у меня — тише мыши)
Команда: `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q`
**Exit code: 0.** `testDebugUnitTest`: **154 тестов, 0 failures, 0 errors, 0 skipped** (20 сьютов, JUnit XML пересчитан вручную — Бондареву верю, но пересчитал сам).

## Скриншоты (`docs/screens/`, 15 PNG, все свежие)
- feat06 (6): `01_map`, `02_large_9x9_start`, `03_vanishing_pulse`, `04_vanishing_fifo`, `05_win_dialog`, `06_ai_thinking`
- feat07 (9): `01_saga_map`, `01_saga_map_landscape`, `02_portrait_9x9`, `03_landscape_board`, `04_vanishing_pulse`, `05_vanishing_flash`, `06_gomoku_board`, `07_gomoku_zoom`, `08_win_dialog`
Все 8 сцен SPEC §6 присутствуют + бонус landscape-вариант сага-карты. Фильтр `updateDocsScreens` отбирает `feat06_|feat07_` — старых мусорных PNG нет.

## Аудит 11 AC

| AC | Метод проверки | Результат | Вердикт |
|----|----------------|-----------|---------|
| AC-F1 | Код-чек: `GameBoardSection` на `BoxWithConstraints` (CampaignScreen.kt:512), доска = `maxWidth.coerceAtMost(maxHeight − reservedVertical)`, reservedVertical = HUD 76 + статус 44 + контролы 76 = 196.dp (:523, :564). `BoardGrid` принимает явный modifier, привязки только к `fillMaxWidth()` нет | Ландшафт-скрин `feat07_03_landscape_board` — поле, HUD и кнопка целиком | **PASS** |
| AC-F2 | Код-чек: двухколоночный `Row` в Landscape (справа `rightColumnMin = 168.dp`, :528); скрин `feat07_03_landscape_board` + `feat07_01_saga_map_landscape` | Поле слева на всю высоту, HUD/статус/кнопки справа, без обрезки | **PASS** |
| AC-F3 | Код-чек: сага-карта в квадратном контейнере 1:1 с `ContentScale.Fit`, узлы — доли квадрата; скрин `feat07_01_saga_map` (L7 активен, звезда ★) и `feat07_01_saga_map_landscape` | Узлы на тропинке в обеих ориентациях | **PASS** |
| AC-F4 | Код-чек: `rememberInfiniteTransition(label = "vanish_pulse")` с `initialValue = 0.35f → targetValue = 1.0f` (:909–912), пунктирная обводка `#FF5252` через `PathEffect.dashPathEffect` (:998) — декоративный Canvas, клики не блокирует; тест `AC-F4 индекс старейшей фигуры стабилен и устойчив к рассинхрону истории` (Feat07CampaignViewModelTest:201); скрин `feat07_04_vanishing_pulse` | Пульсация ВСЕГДА при набранных maxFigures; транзишен на recompose переживает поворот | **PASS** |
| AC-F5 | Тест `AC-F5 вспышка исчезновения ставится при FIFO и автосбрасывается через 300 мс` (Feat07CampaignViewModelTest:181); код-чек: `outerPadding = 8.dp при boardSide >= 9` (:506–508), `VANISH_FLASH_DURATION_MS = 300` + автосброс в VM; скрин `feat07_05_vanishing_flash`, `feat07_02_portrait_9x9` | Вспышка 300 мс есть, отступы 8.dp на 9×9/11×11 | **PASS** |
| AC-G1 | Тесты Feat07EngineGomokuTest: 252 линии 11×11 (:44), 572 линии 15×15 (:53), `evaluate` видит 5 в ряд по всем 4 направлениям (:61), четвёрка ≠ победа (:89), L7 = 11×11 win=5 UNBEATABLE (:105); VM-тест: старт L7 с доски 11×11 (:71) | Победа 5 в ряд: гориз/верт/обе диагонали — все покрыты | **PASS** |
| AC-G2 | Тесты: условие расширения ≤2 от границы (:132), центрирование offset=2 и запрет сжатия 15→11 (:145), угловая → 2-2 (:160), сдвиг истории +32 (:167); VM: расширение у края + сдвиг истории (:96), центр не расширяет (:123), **расширенная доска переживает поворот через SavedStateHandle** (:137) | Все граничные случаи есть, включая «15→15 запрещено» | **PASS** |
| AC-G3 | Код-чек: `PAN_CELL_SIZE = 44.dp` (:113), `detectDragGestures` стартует после touch-slop ~8dp (:775–786), offset пана в `boardPanX/Y` + `UiIntent.BoardPan`, индикатор `UiTags.BOARD_ZOOM_LEVEL` (:745); VM-тест: offset живёт в состоянии и SavedStateHandle (:160); скрин `feat07_07_gomoku_zoom` | Drag не конфликтует с тапом (clickable ячеек отменяется при перетаскивании), ячейки 44.dp | **PASS** |
| AC-G4 | Тесты: блокировка открытой четвёрки (:174), немедленная победа своей четвёркой (:190), кандидаты только свободные (:205), **бюджет <300 мс на заполненной 11×11 (:214) и 15×15 (:230)**; код-чек gomoku-ветки BotEngine (победа/блок до minimax, `evaluateGomokuPosition` 10000/−9000/600) | Оба теста бюджета зелёные, эвристика по SPEC | **PASS** |
| AC-G5 | Тест `AC-G5 прогрессия сложности совпадает с таблицей SPEC` (:117) — сверил с таблицей SPEC §3: L1 EASY, L2–L5 MEDIUM, L6–L7 UNBEATABLE; VM-тест: L6 VANISHING тоже UNBEATABLE (:87) | Сложность берётся из `levelInfo.difficulty`, хардкода MEDIUM нет | **PASS** |
| AC-G6 | Код-чек: литерал `"btn_to_map"` встречается ТОЛЬКО в `UiTags.kt:51`; внутри `PressableOutlinedButton` testTag больше не захардкожен (:1241–1267) — теги только через modifier (:733, :1103, :1174, :1231) | Дублей в UI-дереве нет | **PASS** |

## Замечания (не блокирующие, зафиксированы Бондаревым)
- SPEC L2 = CLASSIC_3X3, в коде исторически VANISHING_3X3 — на решение Семёныча (GDD-расхождение, не AC-F/G).
- `saveState()` вызывается на каждый кадр пана — перф-кандидат на оптимизацию, не баг.

## Вердикт
**[APPROVED]** — 154/154 зелёных, Exit code 0, 15/15 PNG на месте, 11/11 AC PASS. Статус: `READY_FOR_VISUAL_REVIEW`, следующий — Семёныч (`game-analyst`).