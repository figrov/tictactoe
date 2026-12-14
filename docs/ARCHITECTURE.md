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
- `CampaignEngine.kt` — логика кампании и уровней с FIFO механикой для VANISHING уровней, поддержка boardSize 3/5/9.
- `CampaignViewModel.kt` — управление состоянием кампании с историей ходов (`xMoves`, `oMoves`), сохранением через `SavedStateHandle`.
- `CampaignUiState.kt` — состояние UI с полями HUD, ботом, экранами, `vanishingOldestFigureIndex` для пульсации AC-04.
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой, адаптивная сетка 3×3/5×5/9×9, фон сага-карты + оверлей `0xA6101820`.
- `GameRules.kt` — обобщённые правила: `evaluate(board, winCondition, currentPlayer)` для любого размера доски.
- `WinLines.kt` — генератор `generateWinLines(boardSize, winCondition)`: горизонтали/вертикали/диагонали любой длины.
- `BotEngine.kt` — ИИ-оппонент: minimax с alpha-beta (глубина ≤3), эвристика оценки позиций (линии 2–4 символов), Dispatchers.Default.
- `WinDialog/LossDialog/DrawDialog.kt` — модальные диалоги в оверлее с затемнением `0xB8000000`.
- `BoardGrid/BoardCell/WinLineOverlay` — адаптивная сетка под `boardSize` (3×3 → 48.sp/4.dp/12dp; 5×5 → 28.sp/6.dp/8dp; 9×9 → 16.sp/2.dp/4dp).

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
- `btn_to_map` — кнопка "На карту"
- `btn_rematch` — кнопка "Заново"
- `game_board` — игровое поле
- `status_text` — текст состояния игры
- `cell_0` .. `cell_80` — ячейки поля (индекс: 0-8 для 3×3, 0-24 для 5×5, 0-80 для 9×9)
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

</content>