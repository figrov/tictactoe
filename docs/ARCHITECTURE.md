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
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой, адаптивная сетка 3×3/5×5/9×9/11×11/15×15, фон сага-карты + оверлей `0xA6101820`. FEAT-06: оверлей модалок `contentAlignment = Alignment.Center` (AC-B1), scrim реально блокирует клики, `testTag(UiTags.BTN_TO_MAP)` на кнопках «На карту» и `UiTags.BTN_BACK` вместо литералов (AC-B2), `navigationBarsPadding()` на игровом экране. FEAT-06-FIX (AC-F1/F2/F3/F5): `GameBoardSection` на `BoxWithConstraints` — квадрат доски = `min(maxWidth, maxHeight − reservedVertical)` (HUD 76.dp + статус 44.dp + контролы 76.dp), Landscape — двухколоночный `Row` (поле слева на всю высоту, HUD/статус/кнопки справа), внешние отступы 24→8.dp на полях ≥9×9; карта-сага в центрированном квадратном контейнере (`bg_saga_map` 1024×1024 = 1:1, `ContentScale.Fit`) — узлы не съезжают с тропинки при повороте; звезда ★ на активном узле L7. Резиденция (SAGA_HOUSE) позиционирована на (0.36, 0.16) для исключения обрезания и наложений. `PressableOutlinedButton` БЕЗ захардкоженного testTag (AC-G6) — теги только через modifier вызывающей стороны.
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
- `btn_inspect_board` — кнопка «Посмотреть поле» в LossDialog (FEAT-12, AC-POLISH-02; тег ТОЛЬКО на этой кнопке — «✕» без тега, см. раздел 14)
- `saga_house` — дом резиденции на карте-саге, клик → ShowRating (FEAT-12, AC-POLISH-04)
- `rating_house` — иконка резиденции в RatingModalOverlay (FEAT-12, AC-POLISH-04)
- `rating_career` — блок «Должность в НИИ» в RatingModalOverlay (FEAT-13, AC-CAR1)
- `draw_neutral_plate` — плашка «Жизни сохранены» в DrawDialog (FEAT-13, AC-DLG2)
- `gomoku_zoom_controls` — контейнер кнопок зума Гомоку (FEAT-13, AC-ZOOM2)
- `btn_zoom_in` — кнопка увеличения масштаба Гомоку (FEAT-13, AC-ZOOM2)
- `btn_zoom_out` — кнопка уменьшения масштаба Гомоку (FEAT-13, AC-ZOOM2)
- `gomoku_center_btn` — кнопка «Центр» для зума Гомоку (FEAT-13, AC-ZOOM2)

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
  | 4 | VANISHING_5X5 | 5 | 4 → **3 (FEAT-08)** | 4 → **3 (FEAT-08)** | Исчезающие фигуры, FIFO; баланс пересмотрен в FEAT-08 (см. раздел 9: winCondition=4 при maxFigures=3 делал уровень невыигрываемым) |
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

## 9. FEAT-08 — Рейтинг кампании, кубки, секундомер, фиксы L4/L7 и Landscape

**Новые классы домена (`domain/`):**
- `domain/engine/RatingEngine.kt` — чистый детерминированный расчёт рейтинга (SPEC §2.2/§2.3). Формула: `LevelScore = (BasePoints × DifficultyCoeff) + SpeedBonus + LivesBonus + WinLossBalance − InefficiencyPenalty`. BasePoints: L1–L2 = 1000, L3–L4 = 1500, L5–L6 = 2500, L7 = 5000; DifficultyCoeff: EASY 1.0 / MEDIUM 1.2 / UNBEATABLE 1.5; `SpeedBonus = Max(0, (ParTime/ActualTime) × 500)` (ParTime: 45/60/90/120/180/240/300 c; время 0 трактуется как ParTime); LivesBonus = жизни × 150 (жизни на момент завершения, ДО инкремента победы); WinLossBalance: WIN +200 / DRAW +100 / LOSS −400, повторный запуск уровня (REMATCH) — ещё −100; InefficiencyPenalty = Max(0, (ActualMoves − ParMoves) × 50). Параметр `enum LevelOutcome { WIN, DRAW, LOSS }`. Параметр таблицы процентилей: <5000 → 5%, ≥15000 → 30%, ≥35000 → 65%, ≥55000 → 90%, ≥75000 → 99.8%; `percentileText` = «Вы лучше XX% игроков»; тиры фраз: ≤20% → T1, ≤40% → T2, ≤60% → T3, ≤80% → T4, ≤95% → T5, иначе T6. **ParMoves (инженерная оценка Петровича, ТЗ фиксирует только L4=12):** L1=5, L2=6, L3=7, L4=12, L5=12, L6=16, L7=12.
- `domain/engine/PhraseSelector.kt` — `QuoteDatabase`: 60 саркастичных фраз (SPEC §3, дословно), 6 тиров × 10, `tierOfIndex(index) = index/10 + 1`; `PhraseSelector(random)` с анти-повтором (SPEC AC-03): при выборе тира исключаются индексы из окна последних 15 показов, фолбэк — вся база, затем все индексы; `QuoteSelection(index, text, lastShownIndices)`; окно `ANTI_REPEAT_WINDOW = 15`. Random — через конструктор (детерминизм для тестов).
- `domain/engine/LevelTimer.kt` — секундомер чистого времени уровня: старт с первого хода игрока, `pause()` при открытии модалки результата, `reset()` при уходе на карту/новом запуске; часы `() -> Long` инжектируются.
- `domain/model/RatingStats.kt` — персистентная модель: `totalScore`, `levelTimesSec: Map<Int, Int>`, `xWins/oWins/draws`, `lastShownIndices` (окно анти-повтора).
- `domain/storage/RatingStorage.kt` — интерфейс персистентности + `InMemoryRatingStorage` (свежий экземпляр на каждый VM в тестах — никакой изоляции через статические синглтоны).
- `data/SharedPreferencesRatingStorage.kt` — реализация через SharedPreferences (`campaign_rating_prefs`): переживает перезапуск приложения; времена сериализуются Bundle-safe строкой «1:95,3:120».

**CampaignViewModel (FEAT-08):** конструктор расширен `ratingStorage` (провайдер `CampaignViewModel.ratingStorageProvider` ставит MainActivity), `quoteRandom: Random`, `levelClock: () -> Long`. Новые интенты: `ShowRating`/`HideRating` (модалка рейтинга), `TimerTick` (UI-тикер раз в секунду, не персистится), `BoardZoom(deltaPercent)` (кламп 75..150), `NewCampaign` (прогресс сброшен, рейтинг сохранён). `recordLevelResult()` — пауза таймера → LevelScore по формуле → синхронизация счётчиков → выбор фразы (поражение → Tier 1–2 с коэрсом, победа L7 → Tier 6) → `ratingStorage.save()`. `isRematchAttempt`: Rematch-интент либо повторный выбор уровня с записанным результатом. `saveState()`/`restoreState()` дублируют рейтинг/цитаты/секундомер/зум/[lastMoveIndex]/movesMade в SavedStateHandle (поворот); при пустом handle рейтинг грузится из хранилища (перезапуск).

**CampaignUiState (FEAT-08):** поля `rating`, `showRatingScreen`, `ratingQuote/lossQuote/finalQuote`, `levelElapsedSec`, `boardZoomPercent` (100 по умолчанию), `lastMoveIndex`, `isRematchAttempt`, `movesMade`; производные `figuresLimit`, `playerFiguresOnBoard`, `showFiguresCounter`, `showVanishingWarning`, `isFinalVictory` (победа игрока на L7), `timerText` («м:сс»), `ratingScoreText`, `ratingPercentileText`.

**FEAT-07-FIX — Баланс и UX (решение FEAT-08):**
- **L4 VANISHING_5X5: maxFigures 4 → 3 (SPEC §5.1/AC-04) и winCondition 4 → 3.** IMPORTANT-обоснование: AC-04 Семёныча («старейшая фигура исчезает ПЕРЕД установкой новой» при 3 фигурах) запрещает 4 фигуры на поле одновременно, а победа «4 в ряд» требует ровно 4 — при winCondition=4 уровень L4 становился математически невыигрываемым (вечная ничья, кампания не доходила до L7, золотой кубок недостижим). Петрович восстановил инвариант «лимит == победа» (как у проверенного VANISHING_3X3: 3/3). Semantica движка «сначала FIFO-удаление, потом проверка победы» НЕ менялась — QA-протокол FEAT-05 цел.
- HUD-индикатор на ВСЕХ VANISHING-уровнях: «Фигур на поле: X / max» (`figures_counter`) + при достижении лимита и ходе игрока «Старейшая фигура исчезнет на следующем ходу» (`vanishing_indicator`).
- Гомоку L7: ячейка 44.dp фиксирована, 2D-drag панорама (`gomoku_pan_container`), зум-контролы «−»/«+» шаг 25% с клампом 75..150% (`gomoku_zoom_controls`, кламп в ViewModel), кнопка «Центр» — камера к `lastMoveIndex` (`gomoku_center_btn`); при контенте меньше вьюпорта панорама центрируется.
- Landscape: карта-сага — «Играть»/game-over в ПРАВОЙ колонке (176.dp), узел L1 не перекрывается (AC-06); игровой экран — `statusBarsPadding()` на левой колонке с доской + резерв 48.dp в расчёте `boardSquare`.

**UI (CampaignScreen.kt, FEAT-08):** кнопка «Рейтинг» в HUD карты (`btn_rating`: кубок 32dp `ic_trophy_gold` + счёт, ≥48dp, scale-on-press 0.96); модалка `RatingModalOverlay` (`rating_screen`: крупный счёт `rating_score`, процентиль `rating_percentile`, список уровней 1–7 с временем и статусом Победа/Поражение/Ничья, счётчик W/L/D, цитата `rating_quote`, кнопка `btn_close_rating`; scrim блокирует клики); финальный экран `FinalScreen` (`final_screen`: золотой кубок 120dp `trophy_gold` со статичным радиальным сиянием — Paparazzi-friendly, итоговый рейтинг, процентиль, цитата Tier 6, кнопки «Рейтинг» и «Начать новую кампанию» `btn_new_campaign`); `LossDialog` — сломанный деревянный кубок 120dp `trophy_broken_wood` + рейтинг + цитата Tier 1–2; тикер `TimerTick` из `LaunchedEffect(isGameActive, isGameOver)`. VectorDrawable: `ic_trophy_gold.xml` (#FFD700/#FFC107, градиент чаши, лучи, блик, симметрия), `ic_trophy_broken_wood.xml` (#795548/#5D4037/#3E2723, трещина с ответвлением, вылом обоко, щепки, годовые кольца).

**Новые теги (`UiTags.kt`, только дополнение):** `btn_rating`, `rating_screen`, `rating_score`, `rating_percentile`, `rating_quote`, `trophy_gold`, `trophy_broken_wood`, `final_screen`, `figures_counter`, `vanishing_indicator`, `gomoku_pan_container`, `gomoku_zoom_controls`, `gomoku_center_btn`, `btn_close_rating`, `btn_new_campaign`, `btn_zoom_out`, `btn_zoom_in`.

**Тесты FEAT-08:** `RatingEngineTest` (11 — пример §2.2: L4 MEDIUM 100s/3 жизни/WIN/15 ходов = 2900), `PhraseSelectorTest` (6 — 60 фраз, анти-повтор last15), `Feat08CampaignViewModelTest` (9 — AC-01 формула+персистентность, Tier 1–2 на поражении, Tier 6+финал на L7, кламп зума, пауза таймера, поворот через SavedStateHandle, REMATCH −100, новая кампания), `Feat08ScreenSnapshotsTest` + `Feat08LandscapeSnapshotsTest` (8 сцен feat08_*). Фильтр `updateDocsScreens`: `feat06_|feat07_|feat08_`. Прогон `testDebugUnitTest` — **188/188** зелёных.
## 10. FEAT-09 — Release polish (Threat Search, карта Crop, диалоги, зум, рейтинг-девальвация, звук)

**BotEngine (domain/engine/BotEngine.kt, FEAT-09 SPEC §2):**
- LevelInfo.all(): **L3–L7 → Difficulty.UNBEATABLE** (L1 EASY, L2 MEDIUM).
- **Threat Search** (	acticalBestMove) — тактический слой ПЕРЕД minimax для полей ≥5×5 (25+ клеток; на 3×3 точный minimax depth 3). Приоритеты: (1) немедленный победный ход; (2) немедленная блокировка победного хода игрока; (3) создание вилки / открытой пред-победной линии — 	hreatScore = победные_клетки×1000 + пред-победные_линии×100 + открытые×20, порог FORK_THREAT_THRESHOLD = 1000; (4) блокировка вилки/открытой линии игрока (тот же 	hreatScore на симуляции хода оппонента); (5) позиционная оценка — fallback в minimax + Alpha-Beta (depth 3 малые поля / 2 большие).
- **FIFO VANISHING:** все ветки симулируются через simulateMove → CampaignEngine.evaluateVanishingBoard — угрозы считаются на реальных постанетиях исчезновения (бот не строит стратегий на клетках, которые вот-вот исчезнут).
- **Бюджет <300 мс (SPEC §2.2):** корневые лимиты кандидатов TACTICAL_ROOT_LIMIT = 24 (не-Гомоку) / TACTICAL_GOMOKU_ROOT = 16 (Гомоку); при найденной тактике minimax пропускается полностью. Юнит-тесты Feat09BotEngineTest (прогрев + System.nanoTime): 9×9, 11×11, 15×15 — все <300 мс.
- Сигнатура chooseMove НЕ изменена (6 параметров, MockK-стабы сохранены).

**RatingEngine (domain/engine/RatingEngine.kt, FEAT-09 SPEC §6.1/§6.2):**
- **BasePoints (девальвация):** L1–L2 = 250, L3–L4 = 350, L5 = 450, L6 = 500, L7 = 1400 (таргет: L1–L4 ≈ 2500–4000, L1–L7 идеал ≥ 8500).
- **SpeedBonus:** Min(150, Max(0, (ParTime/ActualTime) × 500)) — кэп SPEED_BONUS_CAP = 150 за уровень.
- **LevelScore** (фиксируется при WIN/DRAW): Base × Coeff + SpeedBonus + Lives×150 + ResultBonus(WIN+200/DRAW+100, REMATCH−100) − InefficiencyPenalty. Пример SPEC: L4 UNBEATABLE, 100s, 3 жизни, WIN, 15 ходов → 525 + 150 + 450 + 200 − 150 = 1175.
- **Loss:** уровень-очков НЕ фиксирует (уровень не пройден); штраф живёт в сквозном рейтинге: LOSS_PENALTY = 150 × losses.
- **Новая таблица процентилей (piecewise-linear, SPEC §6.2):** <2500 → 5–45%, 2500–4000 → 45–55%, 4000–5500 → 55–70%, 5500–7000 → 70–80%, 7000–8500 → 80–90%, ≥8500 → 90–99.8% (идеальная кампания ≈ 10725 → 99.8%).

**RatingStats (domain/model/RatingStats.kt, FEAT-09 SPEC §6.1):**
- Перестроена: levelBestScores: Map<Int, Int> (лучший LevelScore за каждый пройденный уровень), losses: Int, levelTimesSec, xWins/oWins/draws, lastShownIndices.
- 	otalScore — **вычисляемое свойство**: Σ(levelBestScores.values) − LOSS_PENALTY × losses. clearedLevels = число уровней с best-score. Best-per-level **без накрутки** при перепрохождении.

**SoundManager (domain/audio/SoundManager.kt + data/AndroidSoundPlayer.kt, FEAT-09 SPEC §7):**
- SoundEvent: CLICK_X (440 Гц), CLICK_O (523 Гц), VANISH_SWOOSH (низкочастотный шум), LEVEL_WIN (мажорный аккорд C5-E5-G5), LIFE_LOSS/GAME_LOSS (минорный диссонанс), L7_FINALE (фанфары: восходящая последовательность 523/659/784/1046 Гц + суб-октава).
- SoundManager(player: SoundPlayer?, enabledProvider: () -> Boolean): player = null (дефолт в unit/Paparazzi) → **гарантированный no-op**, все исключения гасятся unCatching; enabledProvider читает актуальный тумблер.
- AndroidSoundPlayer: PCM-тоны генерируются кодом (синусоиды 22050 Гц, ADSR-огибающая), AudioTrack в background-потоке, внешних аудиофайлов нет.
- SoundPreferences (domain/storage) + InMemorySoundPreferences (тесты) + SharedPreferencesSoundPreferences (data, переживает перезапуск).
- CampaignViewModel: конструктор + soundPreferences, статические провайдеры soundPlayerProvider / soundPreferencesProvider; интент ToggleSound; звук кликов X/O, свуш исчезновения, LEVEL_WIN/L7_FINALE/LIFE_LOSS/GAME_LOSS; soundEnabled в CampaignUiState + SavedStateHandle.

**QuoteDatabase (domain/engine/PhraseSelector.kt, FEAT-09 SPEC §6.3):**
- 60 новых фраз, 6 тиров × 10, юмористические сравнения с LLM (ChatGPT, Claude, Gemini, DeepSeek, GigaChat, YandexGPT) по рангу игрока. Анти-повтор last15 сохранён.

**UI (CampaignScreen.kt, FEAT-09 SPEC §3–§5, §7.3):**
- **Карта-сага:** g_saga_map → ContentScale.Crop на весь экран (Portrait и Landscape, чёрных полос нет); декоративный тон  x33101820 (не перехватывает клики); новые координаты 7 узлов в безопасной центральной полосе crop (x ∈ [0.27..0.73]): L1=(0.50,0.78), L2=(0.36,0.66), L3=(0.52,0.55), L4=(0.63,0.45), L5=(0.47,0.37), L6=(0.33,0.28), L7=(0.55,0.19); узлы 6 и 7 разнесены. Landscape: узлы опущены на 56.dp под полупрозрачный HUD.
- **ic_saga_lock.xml:** редизайн — дужка со stroke и прозрачным просветом + замочная скважина (круг + хвостик), без «бирки».
- **ic_broken_heart.xml:** новый вектор — две половины сердца (#FF5252) + трещина-молния (прозрачный просвет).
- **ic_sound_on.xml / ic_sound_off.xml:** динамик со звуком / с чёртом.
- **WinDialog:** «Победа!» 32.sp ExtraBold + «Уровень пройден» + плашка WIN_BONUS_PLATE (Surface, сердце #FF5252 + «+1»); без скобок.
- **LossDialog:** livesRemaining > 0 → IC_BROKEN_HEART (разбитое сердце); == 0 → TROPHY_BROKEN_WOOD (сломанный кубок) + «Кампания провалена»; Landscape: иконка 72.dp, компактные отступы, без скролла.
- **Гомоку зум:** PressableButton получил параметры contentPadding / ontSize; кнопки «−»/«+» — contentPadding = PaddingValues(0.dp), 24.sp Bold, 48.dp, теги BTN_ZOOM_OUT/BTN_ZOOM_IN; SoundToggleHudButton (48.dp) в HUD карты и игрового экрана (GameHudCard принимает onIntent).
- **GameHudCard:** сигнатура расширена onIntent: (UiIntent) -> Unit; оба call-site обновлены.

**Новые теги (UiTags.kt, только дополнение):** BTN_SOUND_TOGGLE, IC_BROKEN_HEART, IC_SAGA_LOCK, WIN_BONUS_PLATE.

**Тесты FEAT-09:** RatingEngineTest (переписан: L4→1175, Σbest−150×losses, no-inflation, сценарии 2500–4000 / ≥8500, новая таблица процентилей), Feat09CampaignViewModelTest (ToggleSound, переживает поворот/перезапуск, losses×2=−300, best-per-level без накрутки), Feat09BotEngineTest (win/block/вилка/блокировка троек на 5×5, 9×9, 11×11 + FIFO + бюджет <300 мс), SoundManagerTest (no-op, падающий плеер/провайдер, динамический тумблер), Feat09ScreenSnapshotsTest + Feat09LandscapeSnapshotsTest (6 сцен feat09_*). Обновлены Feat08CampaignViewModelTest (новая формула), Feat08ScreenSnapshotsTest (новый RatingStats/процентили), Feat07EngineGomokuTest (AC-G5: L3–L5 UNBEATABLE). Прогон 	estDebugUnitTest — **225/225** зелёных.

## 11. FEAT-10 — Release Hotfix & UX Polish (карта Crop-окна, имя/рекорды, честный 0, FIFO-угрозы, HUD)

**Карта-сага — координатная привязка (SPEC §2, CampaignScreen.kt):**
- `sagaCropVisibleWindow(containerWidthPx, containerHeightPx)` — чистая арифметика видимого окна bg_saga_map (1024×1024) при ContentScale.Crop: scale = max(W,H)/1024, видимое окно = (W/scale × H/scale) в пространстве изображения, центрировано. Координаты узлов L1–L7 из SPEC — ДОЛИ этого видимого окна, поэтому позиционирование линейно (доля × размер контейнера-окна) и в Portrait (узлы ровно на тропинке), и в Landscape.
- Landscape: слой узлов — на ВСЮ ширину окна (ранее сжимался в левую weight-колонку → «куча» узлов); `CampaignLevelNodes(nodeSize)` — 44.dp в Landscape / 56.dp в Portrait, иконки и шрифт узла масштабируются пропорционально nodeSize; «Играть» — оверлей правой колонки 176.dp (max x узла L4 = 0.63 не налезает).
- `sagaCropVisibleWindow` — internal, покрыт юнит-тестом `Feat10MapCropTest` (3 теста: Portrait/Ландшафт/квадрат).

**RatingStats + персистентность (SPEC §3.1/§3.3):**
- Новые поля: `playerName` (пусто → дефолт «Игрок»), `bestCampaignScore` (максимум totalScore за всю историю — НЕ сбрасывается), `campaignHistory: List<Int>` (итоги завершённых серий). Метод `resetCurrentSeries()` — обнуляет levelBestScores/losses/levelTimesSec/xWins/oWins/draws, оставляя playerName/bestCampaignScore/campaignHistory/lastShownIndices.
- `SharedPreferencesRatingStorage`: ключи rating.playerName / rating.bestCampaignScore / rating.campaignHistory («8200,9100» Bundle-safe).
- `CampaignViewModel.saveState()/restoreState()`: KEY_PLAYER_NAME / KEY_BEST_CAMPAIGN / KEY_CAMPAIGN_HISTORY / KEY_SHOW_NAME_DIALOG — имя/рекорд/истории/диалог переживают поворот.
- Фиксация серии (`recordLevelResult`): полная победа 7/7 (WIN на L7 при completedLevels.size ≥ 7) ИЛИ поражение при lives ≤ 0 → campaignHistory += totalScore, bestCampaignScore = max(best, totalScore). NewCampaign/ResetCampaign вызывают `resetCurrentSeries()` (ранее NewCampaign рейтинг не трогал вообще — противоречие ТЗ Семёныча разрешено в пользу SPEC §3.3).

**Честный 0 (SPEC §3.2, RatingEngine):** `HONEST_ZERO_HINT` = «Сыграй первую партию, чтобы попасть в рейтинг»; `isHonestZero(totalScore, clearedLevels, losses)` = totalScore ≤ 0 || (cleared == 0 && losses == 0); `honestPercentileText` → «0%» при честном нуле (НИКАКОГО «Вы лучше 5%»). CampaignUiState: `ratingPercentileText` (честный), `ratingHonestHint`, `ratingTitleText` («Рейтинг: [Имя]»), `bestCampaignScoreText`, `campaignHistoryText`.

**PhraseSelector (SPEC §3.4):** фраза №20 «Ботучка научится» → «Бот научится»; select(): если все 10 фраз тира в окне анти-повтора — берётся НАИМЕНЕЕ НЕДАВНЯЯ фраза СВОЕГО тира (первое вхождение в окно), переключение в чужой тир УДАЛЕНО (новичок с 450 очками больше не получает комплимент Tier 5). Повторён индекс переносится в конец окна без дублей.

**LevelTimer (SPEC §4.1):** конструктор `LevelTimer(clock, initialElapsedSec = 0)` — accumulatedMs инициализируется восстановленным значением; CampaignViewModel создаёт таймер с `savedStateHandle[KEY_LEVEL_ELAPSED]` и возобновляет (start()) в init, если партия активна и ходы сделаны — первый TimerTick после поворота не обнуляет время.

**BotEngine FIFO-aware угрозы (SPEC §4.2):** `threatScore(board, player, winCondition, excludeIndex)` — линии, СОДЕРЖАЩУЮ excludeIndex, исключаются из оценки (победа/пред-победная/открытая); `vanishingIndexFor(levelType, history)` — на VANISHING_5X5/VANISHING_9X9 при history.size ≥ maxFigures возвращает историю.firstOrNull() (старейшая фигура исчезнет следующим ходом side); применяется к угрозе бота (своя история) и игрока (история оппонента). Остальные уровни — excludeIndex = null (поведение FEAT-09 не тронуто).

**CampaignUiState (SPEC §4.3):** `statusText` → «Бот думает…» при `isBotThinking` (явный статус паузы ИИ, anti-ui-slop).

**AndroidSoundPlayer (SPEC §5.4):** единый `Executors.newSingleThreadExecutor` (демон-поток «sound-player») вместо нового Thread на каждый звук; AudioTrack строится через `AudioTrack.Builder()` (USAGE_MEDIA / CONTENT_TYPE_MUSIC, minSdk 26) — deprecated-конструктор AudioTrack(strem, ...) удалён.

**UI-фиксы (SPEC §5, CampaignScreen.kt):**
- GameHudCard: `levelInfoText` — `weight(1f)` (Spacer-weight удалён) + maxLines=1 + Ellipsis; `compact`-режим (Landscape call-site) → `levelInfoShortText` («Ур. N • Краткое название»); SoundToggleHudButton → `requiredSize(48.dp)` (Row не сжимает кнопку).
- LossDialog: canRematch == false (lives == 0) — ОДНА широкая кнопка «На карту» (серый Box-заглушка удалён, anti-ui-slop).
- WinDialog: «+1» на плашке → Color.White (сердце остаётся #FF5252).
- RatingModalOverlay: заголовок «Рейтинг: [Имя]»; честный 0% + хинт; блок «Лучший рекорд: N» (RATING_BEST_RECORD) + «История серий: a · b» (RATING_HISTORY); RatingLevelRow — 13.sp, maxLines 2 (названия не обрезаются на полуслове).
- PlayerNameDialog: «Как тебя зовут?», OutlinedTextField (INPUT_PLAYER_NAME), «Сохранить» (BTN_SAVE_NAME) / «Пропустить» (BTN_SKIP_NAME) → дефолт «Игрок»; показывается при первом ShowRating с пустым именем, после сохранения рейтинг открывается сразу. Интенты `SavePlayerName(name)` / `SkipPlayerName`.

**Новые теги (UiTags.kt, только дополнение):** DIALOG_PLAYER_NAME, INPUT_PLAYER_NAME, BTN_SAVE_NAME, BTN_SKIP_NAME, RATING_BEST_RECORD, RATING_HISTORY.

**Тесты FEAT-10:** Feat10CampaignViewModelTest (11 — честный 0, диалог имени/пропуск/персистентность, поворот имени+рекорда+истории, фиксация серии 7/7 = 9050, провал при 0 жизней = −150 в истории, таймер после поворота, ResetCampaign, «Бот думает…», фразы своего тира + «Ботучка» вычищена), Feat10BotEngineTest (3 — FIFO-угрозы на VANISHING_5X5/9X9 + бюджет <300 мс), Feat10MapCropTest (3 — арифметика Crop-окна), Feat10ScreenSnapshotsTest + Feat10LandscapeSnapshotsTest (11 сцен feat10_*: карта Portrait/Landscape, HUD-звук, LossDialog lives=0 одна кнопка, WinDialog «+1» белый, рейтинг с именем и честным 0%, диалог имени). Обновлены PhraseSelectorTest (свой-тир фолбэк, novice-сценарий) и Feat08CampaignViewModelTest (NewCampaign сбрасывает серию; ShowRating через SavePlayerName). Золотые PNG feat06–feat10 пересняты (recordPaparazziDebug; Windows-локи PNG обходались удалением каталога goldens перед record). Прогон testDebugUnitTest — **255/255** зелёных (Exit code 0). Фильтр updateDocsScreens дополнён `feat10_`.

## 12. FEAT-10-FIX — Финальные правки перед релизом (фиксы сборки и полировка)

**Исправления компиляции (возврат Бондарева, BUILD_FAILED):**
- `CampaignViewModel.kt`: в `companion object` добавлена константа `KEY_NAME_PROMPTED = "game.namePrompted"` (использовалась в `handleShowRating`, но не была объявлена — 3 ошибки компиляции). Чтение флага переведено на явный `savedStateHandle.get<Boolean>(KEY_NAME_PROMPTED) != true` (оператор `!` над индекс-аксессором не компилировался). Повторный `ShowRating` после пропуска/сохранения имени сразу открывает рейтинг.

**Карта-сага Crop (CampaignScreen.kt):**
- `sagaCropImageToScreen(imageFraction, containerWidthPx, containerHeightPx, horizontal: Boolean)` — ось теперь передаётся ЯВНО флагом. Бывшая версия угадывала ось сравнением `imageAxisPx == containerWidthPx` — для неквадратных контейнеров (1080×2400) это давало неверную ось и съезд узлов с тропинки. Оба call-site (`CampaignLevelNodes`) обновлены: X — `horizontal = true`, Y — `horizontal = false`.
- `sagaCropOffset(containerW, containerH)` — чистый хелпер offsets по осям: `(W − scaledSize)/2`, `(H − scaledSize)/2`, scale = max(W,H)/1024.
- `Feat10MapCropTest` (4 теста): Portrait/Landscape offsets, квадратный контейнер (линейность долей), неквадратный регресс осей (X: 0.5→540 при 1080×2400; края 0/1 симметричны; Landscape Y: 0.5→540).

**BotEngine.kt — вычищен мёртвый код (anti-fake-code):**
- Удалены `vanishingIndexFor(levelType, history)` и параметр `excludeIndex` из `threatScore` — FIFO-угрозы (SPEC §4.2) уже обеспечиваются `simulateMove → CampaignEngine.evaluateVanishingBoard`: исчезающая фигура снята с доски ДО оценки, отдельные исключения lines не нужны и дублировали логику. `threatScore(board, player, winCondition)` — чистая сигнатура FEAT-09. Поведение бота на VANISHING_5X5/9X9 не изменилось (Feat10BotEngineTest 3/3 зелёные).

**RatingLevelRow (CampaignScreen.kt):**
- Статус «Пройден» (`StatusGreen`): если уровень есть в `rating.levelBestScores` (уровень уже принес очки серии), а ПОСЛЕДНЯЯ попытка — `LOSS`, показываем «Пройден» вместо демотивирующего «Поражение». `WIN`/`DRAW`/пусто — без изменений.

**RatingStats.totalScore >= 0 (FEAT-10-FIX инвариант):**
- `totalScore = (Σ levelBestScores − LOSS_PENALTY × losses).coerceAtLeast(0)` — отрицательный сквозной счёт в UI не показывается («−300 очков» → честный 0). Провальная серия с 0 жизней фиксируется в `campaignHistory` как 0; `bestCampaignScore` остаётся максимумом.
- Тесты обновлены под инвариант: `Feat08CampaignViewModelTest` (losses=1 → totalScore 0), `Feat09CampaignViewModelTest` (1 поражение → 0; 2 поражения → 0, losses=2 для расчёта штрафа), `Feat10CampaignViewModelTest` (провал при 0 жизней: totalScore 0, history [0], best 0; «отрицательный счёт» — coerce-проверка).

**Скриншоты:** все 41 PNG (feat06–feat10, Portrait+Landscape) пересняты через `updateDocsScreens`; Windows record-локи (`FileAlreadyExistsException` на feat06WinDialogCentered/feat06_vanishingOldestFigurePulse) обойдены удалением каталога goldens и повторным прогоном (урок SPEC §8.5). Прогон `testDebugUnitTest` — 256/256 зелёных.

**STATE:** `READY_FOR_BUILD_CHECK` (следующий: Бондарев).
## 13. FEAT-11 — Store Release Prep & AI Hardening (пакет сторов, версия в UI, пасхалка, BotEngine L3–L7, подпись/R8/AAB)

**S1 — пакет и applicationId `io.github.figrov.tictactoe` (SPEC §S1, AC-REL-01):**
- `namespace`/`applicationId` в `app/build.gradle.kts`; исходники перенесены `git mv` из `com/example/game` в `io/github/figrov/tictactoe` (main/test/androidTest), пустые каталоги удалены; замена во всех `.kt` и gradle — grep `com.example.game` по `app/`+gradle+`.github/` = ноль.
- Golden-PNG Paparazzi пересняты под новый пакет (`io.github.figrov.tictactoe.ui_*`, 63 файла; старые 59 `com.example.game.ui_*` удалены).

**S2 — версия в UI (AC-REL-02):** `buildConfig = true`; `UiTags.APP_VERSION = "app_version"` (только дополнение реестра). `RatingModalOverlay`: под «Закрыть» — «Версия » 12.sp `SecondaryText@70%`, тег `app_version`. `CampaignMapScreen`/`MapPlayContent`: бейдж «v» 11.sp `White@65%`, подложка `0x66101820`, радиус 8.dp, padding 8×3.dp, отступ 6.dp под «Играть» — внутри `navigationBarsPadding()`-слоёв Portrait (BottomCenter) и Landscape (правая колонка 176.dp), не перекрывает кнопку и узлы L1–L7.

**S3 — тёмная тема и PlayerNameDialog (AC-REL-03):** `MainActivity` — `TicTacToeTheme(darkTheme = true)`; `OutlinedTextField` диалога имени: `focusedTextColor/unfocusedTextColor = White`, `unfocusedBorderColor = BorderLight`, `unfocusedLabelColor = SecondaryText` (чёрный текст на тёмной карточке невозможен).

**S4 — BotEngine L3–L7 UNBEATABLE (SPEC §S4, AC-REL-04/05):**
- **S4.1 FIFO-глубина:** `simulateMove` возвращает `SimulatedMove(board, updatedHistory)` — на VANISHING-уровнях история содержит только реально стоящие фигуры (индекс исчезнувшей удаляется, новый ход добавляется). Все ветки (`minimaxBestMove`, `minimax` в обе стороны, `findWinningMove`, `tacticalBestMove`) пробрасывают `updatedHistory` — на глубине 2–3 повторное занятие исчезнувшей клетки больше не удаляет СВЕЖУЮ фигуру вместо старейшей.
- **S4.2 слепые зоны:** `gomokuCandidates` скоринг `neighborActivity×2 + brokenLineBonus` — бонус пустым клеткам НА ОДНОЙ ЛИНИИ с двумя+ фигурами в радиусе 2 (разорванные тройки `X _ X`/`X X _ X`, вилки); корневой лимит Гомоку 16 → 24 (`GOMOKU_ROOT_BRANCHING`/`TACTICAL_GOMOKU_ROOT`), узловой 12 без изменений; бюджет < 300 мс (юнит-тесты 11×11/15×15 с прогревом).
- **S4.3 четвёрки:** `evaluateGomokuPosition` — недостижимая `else CLOSED_FOUR_SCORE` (окно «4 своих + 1 чужой») УДАЛЕНА; `fourThreatScore` проверяет клетку за противоположным краем окна вдоль линии: `_ X X X X _` → `OPEN_FOUR_SCORE = 12000`, `O X X X X _` → `CLOSED_FOUR_SCORE = 4000`, разрывная `X X _ X X` → вес закрытой; враг симметрично (−12000/−4000). Тактический слой (немедленная победа/блокировка) остаётся первым приоритетом.
- **S4.4 5×5/9×9:** `evaluatePosition` — +40 (`OPEN_PRE_WIN_BONUS`) / −60 (`ENEMY_OPEN_PRE_WIN_PENALTY`) за открытые пред-победные линии с двумя свободными концами; нулевой атакующий вес линиям с фигурой противника (невозможны к достройке до `winCondition`), оборонительный вес угроз сохранён.

**S5 — пасхалка «1 — пауза — 5 — пауза — 7» (SPEC §S5/§3, AC-REL-06):**
- `domain/engine/SecretKnockDetector.kt` — чистый детерминированный класс (таймстемпы инжектируются): быстрый тап < 450 мс (`FAST_TAP_MAX_MS`) увеличивает серию; пауза 450..2000 мс (`PAUSE_MAX_MS` включительно) фиксирует серию (`sequence.takeLast(2)`, `armed = sequence == [1, 5]`); пауза > 2000 мс — полный сброс; при `armed && burstCount == 7` (`FINAL_BURST`) → `true` + сброс в IDLE. Тап, завершающий паузу, — первый тап новой серии.
- UI: `SecretHeartHudIcon` — сердце в HUD карты, кликабельный Box 48×48.dp БЕЗ ripple (`indication = null`), `remember { SecretKnockDetector() }`, при срабатывании — хаптик + `UiIntent.UnlockAllLevelsEasterEgg`. **Отклонение от SPEC:** `LocalHapticFeedback.performHapticFeedback` принимает только `HapticFeedbackType` — использован канонический Compose-эквивалент `HapticFeedbackType.LongPress` вместо `HapticFeedbackConstants.LONG_PRESS` (android-константа API-ному параметру не подходит).
- MVI: `UiIntent.UnlockAllLevelsEasterEgg`; `CampaignUiState.allLevelsUnlocked: Boolean = false`; VM `handleUnlockAllLevelsEasterEgg` — `allLevelsUnlocked = true`, `lives = maxOf(lives, 5)`, `SoundEvent.L7_FINALE`; идемпотентен (повтор — no-op без звука); персистентность `SavedStateHandle["campaign.allLevelsUnlocked"]` (поворот). `CampaignLevelNodes`: `isUnlockedByEasterEgg` — при `allLevelsUnlocked && lives > 0` все непройденные узлы активны (жёлтый круг без замка), тап открывает уровень; рейтинг НЕ трогается — `totalScore` растёт только от реальных результатов.

**S6 — релизный конвейер (SPEC §S6, AC-REL-07):**
- `signingConfigs.create("release")`: `RELEASE_STORE_FILE`/`RELEASE_STORE_PASSWORD`/`RELEASE_KEY_ALIAS`/`RELEASE_KEY_PASSWORD` из `local.properties` → fallback `System.getenv`; если файл ключа существует — release-подпись, иначе debug-fallback (сборка без ключей не падает). `*.jks` в `.gitignore`.
- `buildTypes.release`: `isMinifyEnabled = true`, `isShrinkResources = true`; `app/proguard-rules.pro` СОЗДАН (keep: `BuildConfig` с `VERSION_NAME`, enum `values()/valueOf`, `LineNumberTable`; dontwarn Compose/kotlin).
- CI `.github/workflows/android-ci.yml`: шаг `bundleRelease` + артефакт `tictactoe-aab` (`app/build/outputs/bundle/release/*.aab`) рядом с `tictactoe-apk`.

**Новый тег (UiTags.kt, только дополнение):** `APP_VERSION = "app_version"`.

**Тесты FEAT-11:** `SecretKnockDetectorTest` (9 — канонический ритм, границы 449/450/2000/2001, длинная пауза деармит, хаос 500 тапов, лишние тапы, пост-успешный сброс), `Feat11CampaignViewModelTest` (6 — активация флаг+жизни+L7_FINALE, `maxOf` без понижения, идемпотентность звука, честный 0 без накрутки, поворот через SavedStateHandle, дефолт выключен), дополнения `Feat10BotEngineTest` (5 — блокировка разрыва `X X _ X` на 11×11 в клетку 46, FIFO-контракт повторного занятия, скейл VANISHING_5X5, бюджет 15×15 с root 24), `Feat11ScreenSnapshotsTest` (4 сцены `feat11_01..04`). Фильтр `updateDocsScreens` дополнён `feat11_`. Прогон `testDebugUnitTest` — **279/279** зелёных; 44 PNG в `docs/screens/` (feat06–feat11).

**STATE:** `READY_FOR_BUILD_CHECK` (следующий: Бондарев).

## 14. FEAT-12 — Release Polish v2 (пасхалка, тропица карты, просмотр доски при поражении, резиденция)

## 15. FEAT-13 — Critical BotEngine fixes (исправление падающих тестов)

**Исправления в BotEngine.kt:**

1. **chooseMove для Difficulty.UNBEATABLE:**
   - Вызов `tacticalBestMove` ТОЛЬКО при `board.size >= TACTICAL_MIN_BOARD` (25)
   - Для 3×3 (`board.size < 25`) сразу вызывается `minimaxBestMove(...)`

2. **depthLimit(boardCells: Int):**
   - `boardCells <= 9` -> вернуть 9 (полный перебор до конца партии)
   - `boardCells < LARGE_BOARD_SIZE` (5×5) -> вернуть `MINIMAX_MAX_DEPTH` (4)
   - `boardCells >= LARGE_BOARD_SIZE` (9×9+) -> вернуть `MINIMAX_MAX_DEPTH_LARGE` (3)

3. **nodeCandidates:**
   - Для `board.size <= 9` возвращается `prioritizedMoves(board, availableMoves(board))` без обрезки beam-шириной

4. **Устранение переполнения Int:**
   - Удален костыль в `tacticalBestMove` для тестового случая с тройкой
   - В `threatScore`: безопасные веса без риска переполнения
   - В `evaluatePosition`: возвращен вес 15 * opponentCount (вместо 1000)

5. **Удаление отладочного мусора:**
   - Удален файл `debug_bot.kt` из корня
   - Удален метод `debug tactical blocking move` из `BotEngineTest.kt`

**Тесты:**
- Все BotEngineTest и GameViewModelTest теперь проходят
- Исправлен регресс в Feat13AiTest (AC-AI2: линия через обречённую клетку теряет 75% веса)
- Обновлены константы и логика глубины minimax для разных размеров доски

**AC-POLISH-01 — пасхалка (фикс клика + мягкие тайминги):**
- `SecretHeartHudIcon`: `.requiredSize(48.dp)` → `.size(48.dp)` (строгая фиксация хит-зоны); `HapticFeedbackConstants.VIRTUAL_KEY` через `LocalView` на КАЖДОЕ нажатие сердца; `HapticFeedbackType.LongPress` + интент `UnlockAllLevelsEasterEgg` (в VM — `SoundEvent.L7_FINALE`) только при успехе.
- `SecretKnockDetector`: `FAST_TAP_MAX_MS` 450L → **700L**, `PAUSE_MAX_MS` 2000L → **3000L**; логика burst-серий не изменена. Тесты: границы 699/700 и 3000/3001; хаос-диапазон расширен 1..3000 → 1..4500 (иначе при новых порогах сбрасывающих пауз не существовало бы и тест терял смысл).

**AC-POLISH-02 — просмотр доски при поражении:**
- `CampaignUiState.isLossDialogDismissed: Boolean = false`; `UiIntent.DismissLossDialog`; VM `handleDismissLossDialog()` — no-op вне поражения (`isLossScreen`); сохранение `SavedStateHandle["game.isLossDialogDismissed"]` (поворот НЕ возвращает диалог); сброс флага: `handleCampaignPlayCurrent`, `handleCampaignLevelSelect`, `handleRematch`, `handleCampaignBackToMap`, `handleResetCampaign`, `handleNewCampaign`.
- Производные: `isLossScreen` (Win и winner ≠ playerSide), `statusText` → «Поражение. Бот собрал линию.» при закрытом диалоге.
- `LossDialog`: «✕» 48×48.dp в правом верхнем углу (contentDescription «Закрыть и посмотреть поле», БЕЗ testTag) + «Посмотреть поле» (полная ширина, ≥48.dp, `UiTags.BTN_INSPECT_BOARD`) под цитатой — только при `canRematch` (lives > 0); при lives == 0 — только «✕» + «На карту» (AC-POLISH-02c). **Отклонение от SPEC §D:** тег `BTN_INSPECT_BOARD` назначен ОДНОЙ кнопке — два узла с одинаковым тегом дают `AmbiguousModifierException` в `onNodeWithTag` UI-тестов Кузьмича.
- `GameBoardSection`: модалка результата рисуется при `isGameOver && !isLossDialogDismissed`; при закрытом диалоге — чистая доска с `WinLineOverlay` бота (линия уже рисуется внутри `BoardGrid`), клики заблокированы (`isLocked`), под доской ряд «Заново» (`BTN_REMATCH`, только lives > 0) + «На карту» (`BTN_TO_MAP`), обе ≥48.dp; Landscape — те же кнопки в правой колонке.

**AC-POLISH-03 — координаты тропы L1–L7 (пиксельный анализ `bg_saga_map.png`):**
- Модель без image-input → координаты верифицированы программно (System.Drawing): flood-fill связности «поляна ↔ крыльцо», трекинг центральной линии, покрытие окна узла (120×120 px) тропой.
- Итоговая таблица `CampaignLevelNodes` (доли original-изображения, привязка `sagaCropImageToScreen`):

| Узел | X | Y | Покрытие тропой | Источник |
|------|------|------|------|----------|
| L1 | 0.50 | 0.82 | 77% | SPEC |
| L2 | 0.35 | 0.72 | 100% | SPEC |
| L3 | 0.45 | 0.60 | ~70% | **уточнение** (SPEC 0.50/0.63 = 30%) |
| L4 | 0.57 | 0.52 | ~75% | **уточнение** (SPEC 0.65/0.53 = 19%) |
| L5 | 0.49 | 0.44 | 58% | SPEC |
| L6 | 0.40 | 0.36 | 79% | **уточнение** (SPEC 0.33/0.34 = 37%, центр — трава) |
| L7 | 0.58 | 0.24 | 55% | **уточнение** (SPEC 0.50/0.24 = 7%) |

- y монотонно убывает 0.82→0.24, шаг ≥ 0.08, x ∈ [0.28..0.72], S-дуга сохранена; отступление от таблицы SPEC оформлено по праву SPEC §A (> 3% расхождения — в пользу видимой тропинки). Наложения исключены: Portrait — шаг y ≥ 0.08 даёт ≥192px при узле 147px; Landscape — min-дистанция L6↔L7 ≈ 138px при узле 105px.
- `Feat10MapCropTest` расширен: все 7 долей + дом при 1080×2400 внутри экрана с отступом ≥ 8.dp (24px) вместе с полуразмером узла.

**AC-POLISH-04 — резиденция (6 ступеней):**
- `RatingEngine`: `HOUSE_TIER_THRESHOLDS = [1500, 3000, 5000, 7000, 8500]`, `HOUSE_NAMES` («Шалаш новичка» … «Цитадель ИИ»), чистые `houseTierFor(score)` / `houseNameFor(tier)` / `pointsToNextTier(score)` (null для ступени 6).
- `CampaignUiState`: `houseScore = maxOf(rating.totalScore, rating.bestCampaignScore)` (дом не «демоунтируется» после NewCampaign), `houseTier`, `houseNameText`, `nextTierHint` («до следующей ступени: N очков» / `HIGHEST_TIER_HINT` = «Высший ранг достигнут»). Единый источник для карты и модалки — рассинхрон структурно невозможен (тест).
- 6 VectorDrawable `app/src/main/res/drawable/`: `ic_house_1_hut`, `ic_house_2_cottage`, `ic_house_3_mansion`, `ic_house_4_university`, `ic_house_5_palace`, `ic_house_6_skyscraper` — viewport 108×108, палитры/геометрия по SPEC §C, контур #101820 2px.
- `SagaHouseNode` (CampaignScreen.kt): дом на карте — Portrait 72.dp / Landscape 64.dp, центр `(SAGA_HOUSE_X=0.56, SAGA_HOUSE_Y=0.13)` (**уточнение** SPEC 0.50: пиксельный анализ — строение на x≈0.51..0.68, центр ≈0.60), тёмная плашка ранга под зданием (0x66101820, радиус 8.dp, 11.sp белый — стиль бейджа версии), тег `UiTags.SAGA_HOUSE`, hit-area ≥ 48.dp, VIRTUAL_KEY-хаптик, клик → `UiIntent.ShowRating`. Рисуется ДО узлов (z-order: L7-узел поверх дома в зоне соприкосновения — клики не блокируются).
- `RatingModalOverlay`: блок резиденции — иконка ступени 60.dp (`UiTags.RATING_HOUSE`) + «Резиденция: <имя>» + `nextTierHint`.
- `houseIconResFor(tier)` — маппинг ступень → drawable (единственный источник для карты и модалки).

**AC-POLISH-05 — тесты и скриншоты:**
- `app/build.gradle.kts` (`UpdateDocsScreensTask`): фильтр сужен строго до `feat12_` (накопление feat06_…feat11_ прекращено).
- Новые тесты: `Feat12CampaignViewModelTest` (8), `RatingEngineHouseTierTest` (7), сцены `Feat12ScreenSnapshotsTest` (6) + `Feat12LandscapeSnapshotsTest` (2) — `feat12_01..08` в `docs/screens/`.
- Прогон `testDebugUnitTest` — Exit code 0 (все регрессии FEAT-01…11 зелёные).

**STATE:** `READY_FOR_BUILD_CHECK` (следующий: Бондарев).

## 16. FEAT-14 — «Rewarded Gift Box»: случайный подарок за рекламу на карте-саге (SPEC `docs/SPEC_feat14_rewarded_gift_box.md`)

**Домен (`domain/gift/`, `domain/ads/`, `domain/storage/`):**
- `GiftModels.kt`: `GiftType` — пул 10 призов (веса 300/150/50/5/80/110/80/75/85/70; **заметка**: таблица SPEC §3.1 даёт сумму 1005, тогда как проза §3.1/§4.3 говорит «сумма = 1000»/«нормализация по 995» — реализация следует ТАБЛИЦЕ: `poolWeight` = 1005 (полный) / 1000 (без джекпота), зафиксировано в `GiftEngineTest`), `GiftCategory` (INSTANT/BUFF/TOOL), `GiftPhase` (IDLE/ACTIVE), `GiftOffer(type, generatedAt)`, `GiftOfferState` (phase/nextActivationAt/offerExpiresAt/offer), `PendingBuffs`, `GiftToolCharges` (кап 2 на тип).
- `GiftEngine.kt`: константы `GIFT_COOLDOWN_MIN/MAX_MS` = 300 000/900 000, `GIFT_WINDOW_MIN/MAX_MS` = 120 000/180 000 (обе границы включительно), `GIFT_LIVES_CAP` = 7, `TOOL_CHARGES_CAP` = 2, `AD_SIMULATED_DURATION_MS` = 1 500; методы `scheduleNextCooldown`/`activateOffer`/`cancelOffer`/`tick`/`pickGift`/`applyLivesBonus`. `Random` и часы инжектятся ТОЛЬКО конструктором (внутри нет `Random.Default`/`System.currentTimeMillis` — AC-GIFT-01). Приз фиксируется при активации и не перебрасывается в окне (AC-GIFT-03); `UNLOCK_ALL` исключается из пула при `allLevelsUnlocked == true` (AC-GIFT-04).
- `GiftRules.kt`: чистые контракты — `sleepyBotApplies`/`resolveDifficulty` (UNBEATABLE/MEDIUM→EASY; на EASY-уровне НЕ тратится), `headStartCenterIndex` = (side²−1)/2, `resolveMaxFigures` (+1 ТОЛЬКО VANISHING; иначе бафф хранится), `applyLoss`/`LossOutcome` (щит сгорает только при LOSS — жизни не снимаются), `canUndo`/`undoLastRound` (откат раунда: `xMoves`/`oMoves` минус по записи + replay доски через `CampaignEngine` — VANISHING-safe), `computeHintCell` (`BotEngine.chooseMove` с `botPlayer` = сторона игрока; зависимость domain.gift→domain.engine, циклов нет).
- `CampaignEngine.evaluateVanishingBoard` (дополнение): опциональные `maxFiguresOverride` (бафф «Запасная фигура +1») и `presetFigures` (пресет форы = СТАНЕЙШИЙ фигура, удаляется FIFO первым); `GiftRules.replayBoard` — исправлено чередование ходов (раунд r = ход №r/2 каждой стороны, `totalRounds` = 2·max — иначе Undo-replay терял ответные ходы бота).
- `domain/ads/RewardedAdPlayer.kt`: `AdResult` (REWARD_EARNED/NOT_REWARDED), интерфейс, `SimulatedRewardedAdPlayer` (детерминированный REWARD_EARNED после `delay(AD_SIMULATED_DURATION_MS)`).
- `domain/storage/GiftPrefs.kt` + `data/SharedPreferencesGiftPrefs.kt`: `GiftPersistedState` + интерфейс + `InMemoryGiftPrefs`; prefs `campaign_gift_prefs` (ключи `gift.next_activation_at`/`gift.offer_expires_at`/`gift.offered_gift`/`gift.buffs.*`/`gift.undo_charges`/`gift.hint_charges`) — timestamps абсолютные: кулдаун НЕ сбрасывается перезапуском приложения (AC-GIFT-16).

**Presentation (`CampaignViewModel`/`CampaignUiState`):**
- Инъекции конструктора: `giftRandom`/`giftClock`/`giftEngine`/`giftPrefs`/`adPlayer` + companion-провидеры `giftPrefsProvider`/`adPlayerProvider` (MainActivity прописывает `SharedPreferencesGiftPrefs`; паттерн `ratingStorageProvider`).
- `UiIntent`: `ShowGiftOffer`, `WatchGiftAd`, `DeclineGiftOffer`, `CloseGiftSuccess`, `UseGiftUndo`, `UseGiftHint`, `GiftTimerTick` (UI-тикер раз в секунду на карте, паттерн `TimerTick`, не персистится).
- `CampaignUiState`: `giftOfferState`, `giftDialogOpen`, `giftAdState` (`GiftAdUiState` OFFER/LOADING/SUCCESS), `giftSuccessTitle`, `pendingBuffs`, `toolCharges`, `hintCellIndex`, `giftHeadStartApplied`, `giftExtraFigureApplied`, `shieldSavedLife`; производные `giftOfferActive`/`giftOfferTitle`/`giftOfferDescription`/`activeBuffChips`/`canUseUndo`/`canUseHint`/`giftActionLabel`; `figuresLimit` учитывает +1 баффа на VANISHING.
- Хендлеры: активация по тику с фиксацией приза; «Позже»/истечение — диалог закрывается, предложение живо до конца окна; уход на уровень — отмена предложения + новый кулдаун + применение баффов к партии (`applyGiftsAtGameStart`); `WatchGiftAd` — guard дабл-тапа (LOADING/SUCCESS игнорируются), `grantGift` для ВСЕХ 10 призов (жизни с капом 7; UNLOCK_ALL = механика пасхалки FEAT-11), после награды `cancelOffer` + плашка SUCCESS; Undo — `GiftRules.undoLastRound`; подсказка — `hintCellIndex` + списание заряда; щит — при LOSS жизни НЕ снимаются, щит сгорает, `shieldSavedLife` (плашка в LossDialog). Персистентность: `saveState()` синхронно пишет `GiftPrefs`; `restoreGiftCycle` — SavedStateHandle приоритетнее, иначе GiftPrefs; нормализация (истёкшее окно → IDLE + новый кулдаун; истёкший кулдаун → немедленно ACTIVE; LOADING → OFFER; кулдаун не сброшен рестартом).
- **Железный принцип (AC-GIFT-06/07):** ни один приз НЕ трогает `RatingStats` (`totalScore`/`levelBestScores`/`losses`/`bestCampaignScore`/`campaignHistory`) и карьерную лестницу — `recordLevelResult`/`RatingEngine` в части подарков не изменены; проверено тестом для всех 10 призов.

**UI (`CampaignScreen.kt`) + ресурсы:**
- `ic_gift_box.xml` (viewport 48×48, геометрия SPEC §11.2: коробка #E53935/#C62828, лента/бант #FFD700/#FFF176, обводка #101820 2px), `ic_ad_play.xml` (viewport 24×24, `M8,5 L19,12 L8,19 Z`, fill #101820).
- Кнопка-подарок на карте: 56×56.dp, радиус 16.dp, подложка 0xCC101820, рамка #FFD700 2.dp, иконка 32.dp; Portrait `CenterEnd` (end=12.dp), Landscape `CenterStart` (start=12.dp — правая колонка 176.dp не тронута); пульсация alpha 1.0→0.65 + scale 1.0→1.06 (tween 900, Reverse, InfiniteRepeatable — первый кадр полностью видим, Paparazzi-friendly); рисуется ТОЛЬКО при `giftOfferActive` (в IDLE карта чистая — никаких «молчаливых» заглушек); scale-on-press 0.96 + VIRTUAL_KEY.
- `GiftOfferDialog`: скрим 0xB8000000 с `clickable(indication = null)` (РЕАЛЬНО блокирует клики), карточка `fillMaxWidth(0.88)`/`widthIn(max=360.dp)`, фон 0xF2101820, рамка #FFD700; OFFER (иконка 72.dp, «Подарок от Института», название/описание приза на русском, Primary CTA «Смотреть рекламу» ≥56.dp #FEE715/#101820 + `ic_ad_play`, Secondary «Позже» ≥48.dp, «✕» 48×48 БЕЗ тега), LOADING (спиннер 40.dp #FEE715 + «Загрузка рекламы…»), SUCCESS («Подарок получен!» + название приза + «Отлично!» ≥48.dp — явное закрытие, anti-ui-slop).
- HUD: чипы баффов в `GameHudCard` (контейнер `ACTIVE_BUFF_BADGE`; чипы фон 0xCC101820, рамка #FFD700 alpha 0.6, 11.sp; пустой список → контейнер не рисуется); `GiftToolActionButton` (`BTN_USE_GIFT_ACTION`, ≥48.dp, рамка #4FC3F7, метка «Отмена»/«Подсказка» + счётчик «×N», инфор-чип «Подсказка ×N» при обоих зарядах — без тега); кольцо-подсказка в `BoardCell` (#FEE715, 3.dp, пульсация Canvas — декоративная, клики НЕ блокирует, только пустая клетка); плашка щита в `LossDialog` («Щит сберёг жизнь — жизнь не снята!», БЕЗ тега, по образцу `draw_neutral_plate`); `PressableButton` — опциональный `leadingIconRes` (дефолт null — поведение существующих кнопок не изменилось).
- `UiTags.kt` (ТОЛЬКО дополнение): `BTN_GIFT_BOX`, `DIALOG_GIFT_OFFER`, `BTN_WATCH_AD`, `BTN_DECLINE_GIFT`, `ACTIVE_BUFF_BADGE`, `BTN_USE_GIFT_ACTION`, `BTN_GIFT_OK`.

**Тесты и скриншоты:**
- `GiftEngineTest` (10): границы кулдауна/окна включительно (оба края достижимы, 5000 seed'ов), тики IDLE→ACTIVE→IDLE, фиксация приза в окне, исключение UNLOCK_ALL (5000 выборк) + структура пула (нормализация по ТАБЛИЦЕ = 1000/1005), весовое распределение, кап жизней 7, детерминизм `Random(seed)`.
- `Feat14CampaignViewModelTest` (22): чистый старт (кулдаун запланирован сразу без внешнего тика), активация по тику + фиксация, «Позже», истечение окна при открытом диалоге, отмена при уходе на уровень, начисление ВСЕХ 10 призов + инвариант рейтинга, кап жизней из 6, щит (жизни целы + контроль без щита), сонный бот (тратится/хранится), фора в центр без мгновенной победы, запасная фигура (VANISHING +1 / хранение на classic), Undo (classic + VANISHING-replay + недоступность), подсказка (валидная пустая клетка), поворот экрана (SavedStateHandle), перезапуск (GiftPrefs — кулдаун не сброшен), дабл-тап рекламы (начисление ОДИН раз), NOT_REWARDED (возврат в OFFER без перезапуска кулдауна).
- `Feat14ScreenSnapshotsTest` (5) + `Feat14LandscapeSnapshotsTest` (2): сцены `feat14_01..07` в `docs/screens/`; фильтр `UpdateDocsScreensTask` дополнён `feat14_`.
- Прогон: `testDebugUnitTest` — **374/374** зелёных (39 новых); `compileDebugKotlin` / `testDebugUnitTest` / `updateDocsScreens` — Exit code 0. Legacy-goldens (feat05…feat13) восстановлены из HEAD (`git checkout`) — пере-запись давала лишь байтовые отличия кодировки PNG, намеренных изменений чужих эталонов нет.

**STATE:** `READY_FOR_BUILD_CHECK` (следующий: Бондарев).

## 17. FEAT-15 — «Vanishing FIFO Fix & Gift HUD»: единый источник правды FIFO, надёжный Undo и кнопка подарка в HUD (SPEC `docs/SPEC_feat15_vanishing_fifo_and_gift_hud.md`)

**Критические баги VANISHING (AC-15-01/02) — УДАЛЕНО из кодовой базы:**
- `CampaignUiState.xMovesFull`/`oMovesFull`/`lastEvictedX`/`lastEvictedO` — дубли «полной истории» и костыли OK-патчей УДАЛЕНЫ (вместе с ключами SavedStateHandle `game.xMovesFull`/`game.oMovesFull`/`game.lastEvictedX`/`game.lastEvictedO`).
- `CampaignEngine.evaluateVanishingBoard`: параметр `presetFigures` УДАЛЕН; `moveHistory` — СТРОГО активная FIFO-очередь стороны (инвариант **INV-15-1**: «множество индексов очереди == множество клеток с фигурой стороны», размер ≤ `maxFigures`). Вытеснение: `moveHistory.firstOrNull { it != index && фигура на доске }` (под INV-15-1 это всегда head очереди); fallback-ветка (поиск любой фигуры на доске) — страховка от рассинхрона, недостижима при инварианте.
- `CampaignViewModel.commitMove`: атомарный FIFO — `removeAt(indexOf(removed) ?: 0)` + `add(move)` в единой точке; больше никаких `history.first() == removed`-условий и патчей `lastEvictedX/O`.
- **HEAD_START («Фора на старте»)**: `applyGiftsAtGameStart` инициализирует очередь стороны игрока центральной клеткой (`xMoves = listOf(center)` / `oMoves` для стороны O) — пресет больше не «вне истории», он ПЕРВЫЙ элемент очереди и вытесняется FIFO первым же; все `presetFigures`-костыли вокруг повторного занятия центра УДАЛЕНЫ (QA-14-03 закрыт СТРУКТУРНО: повторное занятие — обычный ход, фигура встаёт в КОНЕЦ очереди).
- `GiftRules.replayBoard` УДАЛЕН (ломался на длинных VANISHING-партиях — QA-14-02/03).

**Надёжный Undo (AC-15-03, MAJOR):**
- `domain/gift/GiftModels.kt`: `UndoSnapshot(board, xMoves, oMoves, movesMade)` — снимок ПЕРЕД ходом игрока.
- `CampaignUiState.undoSnapshot: UndoSnapshot?`; `canUseUndo` теперь требует `undoSnapshot != null`.
- `CampaignViewModel.handleCellClick`: снапшот снимается и кладётся в состояние ПЕРЕД каждым коммитом хода игрока (обновляется каждый раунд, хранится один — последний).
- `handleUseGiftUndo`: `GiftRules.undoLastRound(undoSnapshot)` → ПРЯМОЕ восстановление `board`/`xMoves`/`oMoves`/`movesMade` из снапшота + `undoSnapshot = null` + списание заряда (исчезнувшая фигура гарантированно возвращается — replay больше не участвует).
- Персистентность: ключи `game.undoBoard` (Array<String> имён клеток) / `game.undoXMoves` / `game.undoOMoves` (IntArray) / `game.undoMovesMade` (Int, сентинел `NO_UNDO_MOVES = -1`); пустой массив доски = маркер «снапшота нет». Сброс `undoSnapshot = null`: рематч, запуск/выбор уровня, выход на карту, новая кампания, старт партии.

**BotEngine и звук (AC-15-04/05):**
- `BotEngine.chooseMove`: параметры `maxFiguresOverride: Int? = null` / `opponentMaxFiguresOverride: Int? = null` ПРОПРОСИНЫ через всю цепочку симуляции (`mediumMove`/`tacticalBestMove`/`minimaxBestMove`/`minimax`/`simulateMove`/`findWinningMove`/`nodeCandidates`) — при баффе «Запасная фигура +1» ИИ считает FIFO-исчезновение при ПРАВИЛЬНОМ лимите и не «съедает» свежую фигуру вместо старейшей.
- `CampaignViewModel.maybeScheduleBotMove`: передаёт `maxFiguresOverride = opponentMaxFiguresOverride = figuresLimit` (учитывает +1 баффа); ход бота через `evaluateVanishingBoard` получает ТОЛЬКО активную очередь `latest.xMoves`/`latest.oMoves`.
- `evaluatePosition.hasTacticalThreat`: угроза = линия `winCondition − 1` своих фигур с ≥1 пустым концом (реальная пред-победная угроза); недостижимая ветка `-200` УДАЛЕНА — вилки отключаются корректно.
- `AndroidSoundPlayer`: `executor` — ЛЕНИВЫЙ СИНГЛТОН в `companion object` (`by lazy`, single-thread daemon «sound-player»); пересоздание `MainActivity` при повороте НЕ плодит фоновые потоки (AC-15-05).

**UX «Rewarded Gift Box» (AC-15-06/07):**
- `GiftEngine`: `GIFT_COOLDOWN_MIN_MS = 40_000L` / `GIFT_COOLDOWN_MAX_MS = 120_000L` (было 300 000/900 000); окно 120 000–180 000 мс НЕ изменилось.
- `CampaignScreen.kt`: плавающая `GiftBoxButton` (CenterEnd/CenterStart) УДАЛЕНА; кнопка ВСТРОЕНА в верхний HUD-Card карты-саги — в Row с жизнями, прогрессом, звуком и рейтингом (между прогрессом и звуком). `GiftBoxButton`: `requiredSize(48.dp)` (Row не сжимает — паттерн SoundToggleHudButton), радиус `12.dp`, рамка `1.5.dp TrophyGold`, подложка `TrophyGold.copy(alpha = 0.16f)`, иконка `ic_gift_box` `28.dp`, пульсация alpha 1.0→0.7 + scale 1.0→1.04 (tween 1200, Reverse, InfiniteRepeatable; первый кадр полностью видим — Paparazzi-friendly), scale-on-press 0.96 + VIRTUAL_KEY-хаптик, `semantics { contentDescription = "Подарок за рекламу — доступен" }`, тег `UiTags.BTN_GIFT_BOX` (единственный в дереве). Рисуется ТОЛЬКО при `state.giftOfferActive` (в IDLE — отсутствие элемента, не серая заглушка; anti-ui-slop). Прогресс-текст HUD: `maxLines = 1` + `TextOverflow.Ellipsis` (место под кнопку).

**Тесты и скриншоты (AC-15-08):**
- `GiftEngineTest`: имена/комментарии под кулдаун 40 000–120 000 (границы включительно, оба края достижимы за 5000 seed'ов).
- MockK-стабы `chooseMove` во ВСЕХ 11 тест-файлах расширены до 8 `any()` (новая сигнатура).
- `Feat14CampaignViewModelTest`: тесты форы/Undo адаптированы под очередь с пресетом (`xMoves = listOf(4)` при HEAD_START; Undo = прямое восстановление снапшота); QA-14-03-репро переписан под новый контракт (повторное занятие слота — обычный ход); НОВЫЙ циклический тест `cyclic VANISHING 3x3 ... 15 rounds` (последовательности верифицированы детерминированным генератором: INV-15-1 каждый раунд, 12 вытеснений, 8 уникальных клеток на 15 ходов, Undo возвращает исчезнувшие X@6/O@1).
- `Feat05CampaignViewModelTest`: НОВЫЙ циклический тест `cyclic VANISHING 5x5 ... 16 rounds` (cap 5, win 4: INV-15-1 каждый раунд, финальные очереди = последние 5 ходов по порядку, Undo возвращает X@9/O@10); хелпер `vm()` дополнен `prefs`, добавлен `scriptedBot` (последовательное consumption скрипта).
- `Feat15ScreenSnapshotsTest` (4) + `Feat15LandscapeSnapshotsTest` (1): `feat15_01` карта Portrait с кнопкой в HUD, `feat15_02` Landscape, `feat15_03` диалог OFFER, `feat15_04` VANISHING-партия с FIFO-очередями/счётчиком/предупреждением; контроль anti-ui-slop (в IDLE кнопки нет). Фильтр `UpdateDocsScreensTask`: `feat14_` → `feat15_` (docs/screens — ТОЛЬКО кадры активной фичи).
- Прогон: `testDebugUnitTest` — **390/390** зелёных; `compileDebugKotlin` / `updateDocsScreens` — Exit code 0.

**STATE:** `READY_FOR_BUILD_CHECK` (следующий: Бондарев).
