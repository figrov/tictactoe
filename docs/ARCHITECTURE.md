# Архитектура проекта (Single Source of Truth)

## 1. Стек
- Kotlin 2.0.21, Jetpack Compose (Material 3), Clean Architecture + MVI (`StateFlow` + `Channel`).
- Тесты: JUnit 5, MockK, Turbine, `StandardTestDispatcher`, Compose UI Test.

## 2. Структура пакетов (`com.example.game`)
- `domain/` — чистая игровая логика и State Machine
- `presentation/` — ViewModel, UiState, UiIntent, UiEffect
- `ui/` — Compose-экраны и компоненты

## 3. Реестр ключевых классов
- `MainActivity.kt` — точка входа (CampaignScreen).
- `CampaignEngine.kt` — логика кампании и уровней с FIFO механикой для VANISHING уровней, поддержка boardSize 3/5/9/11/15. FEAT-07 (AC-G2): `needsBoardExpansion(index, side)` — расширение нужно, если ход в ≤2 клетках от границы видимой области (ряд/колонка ≤2 или ≥side−3, только для базовой стороны 11); `expandBoard(board, 15)` — расширение 11×11→15×15 с центрированием фигур (offset=2), никогда не сжимается (null при newSide ≤ oldSide); `expansionHistoryShift(11, 15)` = +32 (сдвиг индексов `xMoves`/`oMoves`); `sideOf(board)`.
- `CampaignViewModel.kt` — управление состоянием кампании с историей ходов (`xMoves`, `oMoves`), сохранением через `SavedStateHandle`. AC-B3 (FEAT-06): дублирующего `private var selectedLevel` НЕТ — размер доски только из `_uiState.value.selectedLevel?.boardSize ?: 3`; `restoreState()` восстанавливает `selectedLevel` из handle ДО расчёта размера (9×9 выживает после поворота/рестарта). FEAT-06-FIX/07: `commitMove(current, player, move, engineResult)` — единая точка коммита хода для игрока и бота (FIFO-история + расширение Гомоку 11→15 со сдвигом истории + `vanishFlashCellIndex`); `scheduleVanishFlashClear()` — одноразовая корутина автосброса вспышки через `VANISH_FLASH_DURATION_MS = 300`; сложность бота из `levelInfo.difficulty` (AC-G5: L6/L7 = UNBEATABLE); `saveState()`/`restoreState()` переехали панораму (`game.boardPanX/Y`), вспышку (`game.vanishFlashCell`) и расширенную доску 15×15 (принимается любой точный квадрат больше базовой стороны уровня); `UiIntent.BoardPan` → `handleBoardPan`.
- `CampaignUiState.kt` — состояние UI с полями HUD, ботом, экранами, `vanishingOldestFigureIndex` для пульсации AC-04. FEAT-06-FIX/07: `vanishFlashCellIndex: Int?` (клетка-вспышка исчезнувшей фигуры, AC-F5), `boardPanX/boardPanY: Int` (offset панорамы 11×11+ в dp, AC-G3), `boardSide` (сторона текущего квадратного поля 3/5/9/11/15), `UiIntent.BoardPan(xDp, yDp)`; `vanishingOldestFigureIndex` устойчив к рассинхрону истории — возвращает первую фигуру, реально стоящую на доске (AC-F4: пульсация ВСЕГДА при набранных `maxFigures` и ходе игрока).
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой, адаптивная сетка 3×3/5×5/9×9/11×11/15×15, фон сага-карты + оверлей `0xA6101820`. FEAT-06: оверлей модалок `contentAlignment = Alignment.Center` (AC-B1), scrim реально блокирует клики, `testTag(UiTags.BTN_TO_MAP)` на кнопках «На карту» и `UiTags.BTN_BACK` вместо литералов (AC-B2), `navigationBarsPadding()` на игровом экране. FEAT-06-FIX (AC-F1/F2/F3/F5): `GameBoardSection` на `BoxWithConstraints` — квадрат доски = `min(maxWidth, maxHeight − reservedVertical)` (HUD 76.dp + статус 44.dp + контролы 76.dp), Landscape — двухколоночный `Row` (поле слева на всю высоту, HUD/статус/кнопки справа), внешние отступы 24→8.dp на полях ≥9×9; карта-сага в центрированном квадратном контейнере (`bg_saga_map` 1024×1024 = 1:1, `ContentScale.Fit`) — узлы не съезжают с тропинки при повороте; звезда ★ на активном узле L7. `PressableOutlinedButton` БЕЗ захардкоженного testTag (AC-G6) — теги только через modifier вызывающей стороны.
- `GameRules.kt` — обобщённые правила: `evaluate(board, winCondition, currentPlayer)` для любого размера доски; использует кэш линий `WinLines.cachedWinLines`.
- `WinLines.kt` — генератор `generateWinLines(boardSize, winCondition)`: горизонтали/вертикали/диагонали любой длины. AC-B4 (FEAT-06): кэш `cachedWinLines(boardSize, winCondition)` на `ConcurrentHashMap` — для 9×9/win=5 это 140 линий, вычисляемых один раз. FEAT-07: 11×11/win=5 → **252** линии (11·7·2 + 7·7·2), 15×15/win=5 → **572** линии (15·11·2 + 11·11·2).
- `BotEngine.kt` — ИИ-оппонент: minimax с alpha-beta, эвристика оценки позиций (линии 2–4 символов), Dispatchers.Default. FEAT-06 (AC-B4): параметр `opponentHistory` в `chooseMove()` — реальная история `xMoves`/`oMoves` оппонента для точной FIFO-симуляции (fallback `historyFromBoard`); `candidateMoves()` — кандидаты радиусом 2 (Чебышёв) от стоящих фигур для полей ≥5×5; `depthLimit()` — глубина 2 на 9×9+ / 3 на малых полях; `prioritizedMoves()` сортирует список кандидатов (центр → углы). FEAT-07 (AC-G4) gomoku-ветка (`levelType == GOMOKU`): перед minimax — немедленная победа/блокировка (`findWinningMove` для бота и оппонента — открытые/закрытые четвёрки есть критический приоритет); `evaluateGomokuPosition()` — своя/вражеская четвёрка 4+пустая = 10000/−9000 (критический), открытая тройка 3+2 = 600/−700, закрытая четвёрка ниже открытой; `gomokuCandidates()` — отбор кандидатов по «активности соседей» (радиус 1 Чебышёв) + привязка к центру: root ≤16, узел minimax ≤12 (бюджет <300 мс на 11×11 и 15×15).
- `WinDialog/LossDialog/DrawDialog.kt` — модальные диалоги в оверлее с затемнением `0xB8000000`.
- `BoardGrid/BoardCell/WinLineOverlay` — адаптивная сетка под `boardSize` (3×3 → 48.sp/4.dp/12dp; 5×5 → 28.sp/6.dp/8dp; 9×9 → 16.sp/2.dp/4dp; 11×11 → 14.sp/2.dp/4dp; 15×15 → 12.sp/1.dp/3dp). FEAT-06-FIX (AC-F4): пульсация старейшей фигуры — `rememberInfiniteTransition().animateFloat(0.35f→1.0f, infiniteRepeatable(tween(700), Reverse))` + красная ПУНКТИРНАЯ обводка `#FF5252` (Canvas + `PathEffect.dashPathEffect`, декоративный — клики не блокирует); транзишен создаётся только у пульсирующей клетки и перезапускается при recompose (работает при старте партии и после поворота). (AC-F5): fade-out вспышка `vanishFlashCellIndex` — `Animatable` 1.0→0 за 300 мс (первый кадр 1.0 — Paparazzi-friendly).

## 4. Реестр семантических тегов (`Modifier.testTag`)
- `level_node_1` .. `level_node_7` — узлы карты уровней
- `hearts_count` — счетчик жизней
- `lives_lost_badge` — бейдж потери жизни (-1 ❤️)
- `levels_progress` — прогресс прохождения
- `btn_play_current` — кнопка игры текущего уровня
- `campaign_screen` — экран кампании
- `hud_lives_container` — контейнер HUD с жизнями
- `hud_level_info` — информация об уровне в HUD
- `dialog_win` — диалог победы
- `dialog_loss` — диалог поражения
- `dialog_draw` — диалог ничьей
- `btn_to_map` — кнопка "На карту" (WinDialog/LossDialog/DrawDialog, из `UiTags.kt`)
- `btn_back` — кнопка "Назад" (из `UiTags.kt`, FEAT-06: литерал `"btn_back"` заменён на константу)
- `btn_rematch` — кнопка "Заново"
- `game_board` — игровое поле
- `status_text` — текст состояния игры
- `cell_0` .. `cell_80` — ячейки поля (индекс: 0-8 для 3×3, 0-24 для 5×5, 0-80 для 9×9)
- `cell_0` .. `cell_100` — ячейки поля 11×11 (FEAT-07, индекс `row * 11 + col`)
- `cell_0` .. `cell_144` — ячейки поля 15×15 (FEAT-07, индекс `row * 15 + col`)
- `board_zoom_level` — индикатор масштаба поля 11×11+ при панорамировании (FEAT-07, AC-G3)
- `bot_thinking_indicator` — индикатор хода бота

## 5. S-образная кривая координат (FEAT-04)
| Уровень | X    | Y    | Описание |
|---------|------|------|----------|
| L1 | 0.45 | 0.82 | Начальная точка |
| L2 | 0.33 | 0.67 | Первый изгиб влево |
| L3 | 0.49 | 0.54 | Центральная точка |
| L4 | 0.63 | 0.42 | Изгиб вправо |
| L5 | 0.48 | 0.34 | Центральная точка |
| L6 | 0.76 | 0.31 | Верхняя правая дуга (РАУНД 3) |
| L7 | 0.68 | 0.25 | Площадка перед крыльцом (РАУНД 3) |

## 6. MVI-состояния FEAT-04 + РАУНД 3 + FEAT-05
- `heartsCount: String` — только число (без emoji)
- `livesLostBadge: String?` — бейдж «-1 ❤️» ТОЛЬКО при `currentScreen == GameBoard && status is Win && winner != playerSide`
- `levelsProgress: String` — формат `${completedLevels.size}/7`
- `levelInfoText: String` — «Ур. N • Название» (`maxLines=1`, `Ellipsis`)
- **FEAT-05 (Уровни 3–4, поле 5×5)**:
  - `vanishingOldestFigureIndex: Int?` — индекс старейшей фигуры игрока для пульсации (AC-04), возвращается когда игрок имеет ровно `maxFigures` фигур на VANISHING уровне и его ход.
  - Конфигурация уровней из `LevelInfo.all()`:
    | Ур. | Type | boardSize | winCondition | maxFigures | Описание |
    |-----|------|-----------|--------------|------------|----------|
    | 3 | MEDIUM_5X5 | 5 | 4 | null | Классика 5×5, победа 4 в ряд |
    | 4 | VANISHING_5X5 | 5 | 4 | 4 | Исчезающие фигуры, FIFO при >4 |
  - `GameRules.evaluate(board, winCondition, currentPlayer)` — обобщённая проверка победы для любого размера доски.
  - `WinLines.generateWinLines(boardSize, winCondition)` — генерация линий: горизонтали/вертикали/диагонали любой длины. Для 5×5(win=4): 10 горизонталей + 10 вертикалей + 8 диагоналей = 28 линий.
  - Стратегия бота на 5×5 (AC-05): minimax с alpha-beta pruning, глубина ≤3, эвристика оценки позиций (почти-готовые линии *10, открытые линии *5, вражеские угрозы *-15). Выполнение в `Dispatchers.Default`, UI не фризит.
  - Сетка 5×5: `fontSize=28.sp`, `cellPadding=6.dp`, `gridGap=8.dp`, контрастные X/O (`#FEE715`/`#4FC3F7`).
  - Пульсация кандидата на удаление: `animateFloatAsState` с `infiniteRepeatable(tween(800), RepeatMode.Reverse)`, alpha от 0.6 до 1.0, красная пунктирная обводка.
**РАунд 3.1 — стабилизация корутин и тестов:**
- `CampaignViewModel.handleCampaignLevelSelect` — перед запуском нового уровня вызывается `botJob?.cancel()`, чтобы фоновая корутина бота с предыдущего матча не могла «просочить» ход на пустую доску после сброса `xMoves/oMoves`.
- `CampaignEngineTest` (сценарий multiple moves) — исправлена последовательность: после 7-го хода X (`index=7`, удалил самую старую фигуру в 0) свободна только клетка 5 (`freeCell`). 8-й ход O теперь корректно записывается в `oMoveHistory.add(freeCell)` и проходит без `IllegalStateException`.
- `CampaignViewModelTest` (сценарии 1-4) — стабильность прогона обеспечена отменой `botJob` при выборе уровня; `advanceUntilIdle()` после `Rematch` не находит «затесавшуюся» корутину бота.
- `DebugVanishingTest` — проходит: 8 ходов X на `VANISHING_3X3` с FIFO, финальная победа X верхней линией, ограничение ≤3 фигур каждого игрока соблюдается.

## 7. FEAT-06 — Уровни 5–6 (9×9: 5 в ряд; исчезающие фигуры, лимит 5)

**Конфигурация уровней (дополнение к таблице FEAT-05):**

| Ур. | Type | boardSize | winCondition | maxFigures | Описание |
|-----|------|-----------|--------------|------------|----------|
| 5 | LARGE_9X9 | 9 | 5 | null | Большая классика 9×9, победа 5 в ряд (AC-01) |
| 6 | VANISHING_9X9 | 9 | 5 | 5 | Исчезающие фигуры 9×9: FIFO — на 6-м ходу игрока старейшая фигура стирается ПЕРЕД установкой новой; на 5-м ходу (ровно 5 фигур, ход игрока) старейшая пульсирует (`vanishingOldestFigureIndex`, AC-02/AC-03) |

**Баг-фиксы аудита FEAT-05 (AC-B1..B4):**
- **AC-B1:** оверлей модальных диалогов в `GameBoardSection` — `contentAlignment = Alignment.Center`; scrim (`0xB8000000`) реально блокирует клики (`clickable(indication = null)`, без ripple).
- **AC-B2:** `UiTags.BTN_TO_MAP` на кнопках «На карту» всех трёх диалогов; `UiTags.BTN_BACK` вместо строкового литерала в `PressableOutlinedButton`. Магических строк в `testTag` не осталось.
- **AC-B3:** `CampaignViewModel` — единственное хранилище выбранного уровня это `CampaignUiState.selectedLevel` (приватного дубля нет); `emptyBoard()` читает `_uiState.value.selectedLevel?.boardSize ?: 3`; `restoreState()` поднимает `selectedLevel` из `SavedStateHandle` до вычисления `expectedSize` — после поворота экрана 9×9 остаётся 9×9.
- **AC-B4:** `WinLines.cachedWinLines` (ConcurrentHashMap по паре boardSize/winCondition); `BotEngine.candidateMoves()` — радиус 2 (Чебышёв) от фигур для сторон ≥5; `depthLimit()` — 2 на 9×9, 3 на 3×3/5×5; `chooseMove(opponentHistory)` — реальная история оппонента для FIFO в ветках minimax. Бюджет: < 300 мс/ход на `Dispatchers.Default`.
- Сетка 9×9: `fontSize=16.sp`, `cellPadding=2.dp`, `radius=4.dp`; X `#FEE715`, O `#4FC3F7`; теги ячеек `cell_0`..`cell_80` (индекс `row * 9 + col`).
- Тесты: MockK-стабы `chooseMove` расширены до 6 `any()` (новый параметр `opponentHistory`); golden-PNG Paparazzi перезаписаны (`recordPaparazziDebug`) из-за центрирования диалогов; прогон `testDebugUnitTest` — 99/99 зелёных.

## 8. FEAT-06-FIX + FEAT-07 — Гомоку 11×11/15×15, адаптивность, пульсация, панорама

**Конфигурация уровней (дополнение к таблице FEAT-06):**

| Ур. | Type | boardSize | winCondition | maxFigures | difficulty | Описание |
|-----|------|-----------|--------------|------------|------------|----------|
| 7 | GOMOKU | 11 | 5 | null | UNBEATABLE | Гомоку: победа «5 в ряд» (горизонталь/вертикаль/обе диагонали), расширение 11→15 у края |

**Прогрессия сложности (AC-G5, таблица SPEC):** L1 EASY, L2 MEDIUM, L3–L5 MEDIUM, L6 UNBEATABLE, L7 UNBEATABLE — поле `LevelInfo.difficulty`, `CampaignViewModel` берёт сложность из уровня (раньше был хардкод MEDIUM).

**FEAT-06-FIX (AC-F1..F5):**
- **AC-F1/F2:** `GameBoardSection` — `BoxWithConstraints`; доска = `min(maxWidth, maxHeight − reservedVertical)` (HUD 76.dp / статус 44.dp / контролы 76.dp), `BoardGrid` получает явный `modifier` (привязки только к `fillMaxWidth()` больше нет). Landscape — двухколоночный `Row`: слева квадратное поле на всю доступную высоту, справа HUD + статус + индикатор + кнопка «К карте» — всё помещается без обрезания.
- **AC-F3:** карта-сага — центрированный квадратный контейнер под пропорции `bg_saga_map` (1024×1024, `ContentScale.Fit`); узлы — доли квадрата, при повороте не съезжают с тропинки; звезда ★ на активном L7.
- **AC-F4:** пульсация старейшей фигуры — `rememberInfiniteTransition` (alpha 0.35f→1.0f) + пунктирная обводка `#FF5252`; подсветка `vanishingOldestFigureIndex` ВСЕГДА при набранных `maxFigures` и ходе игрока; индекс устойчив к рассинхрону истории.
- **AC-F5:** `vanishFlashCellIndex` в UiState/SavedStateHandle, fade-out 300 мс на клетке исчезнувшей фигуры (автосброс в VM); внешние отступы игрового экрана 24→8.dp на полях ≥9×9.

**FEAT-07 (AC-G1..G6):**
- **AC-G1:** `LevelType.GOMOKU` (L7, 11×11, win=5) в `LevelInfo.all()`; `GameRules.evaluate` и `WinLines` работают на 11×11 (252 линии) и 15×15 (572 линий) без изменений ядра.
- **AC-G2:** расширение 11×11→15×15: ход в ≤2 клетках от границы видимой области → `expandBoard` с центрированием (offset=2), история ходов сдвигается на +32; назад НЕ сжимается; состояние (доска 225 клеток) переживает поворот через `SavedStateHandle`.
- **AC-G3:** панорамирование (drag) для 11×11+: фиксированные ячейки 44.dp, `detectDragGestures` с touch-slop ~8dp (тап < порога ставит фигуру, > порога двигает вид), offset в `CampaignUiState.boardPanX/Y` + `UiIntent.BoardPan`, реставрация после поворота; индикатор `UiTags.BOARD_ZOOM_LEVEL` («Масштаб: N%»).
- **AC-G4:** BotEngine gomoku-ветка: немедленная победа/блокировка (четвёрки — критический приоритет), `evaluateGomokuPosition` (открытая четвёрка 10000 / закрытая 8000 / открытая тройка 600), резание ветвления root 16 / узел 12; бюджет <300 мс — юнит-тесты на 11×11 и 15×15.
- **AC-G6:** `PressableOutlinedButton` без внутреннего testTag; «К карте» — только `UiTags.BTN_TO_MAP` через modifier.

**Тесты FEAT-07:** `Feat07EngineGomokuTest` (13), `Feat07CampaignViewModelTest` (8), `Feat07ScreenSnapshotsTest` + `Feat07LandscapeSnapshotsTest` (9 сцен feat07_*). Фильтр `updateDocsScreens`: `feat06_|feat07_` → 15 PNG в `docs/screens/`. Прогон `testDebugUnitTest` — 154/154 зелёных.