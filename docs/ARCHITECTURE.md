# Архитектура проекта (Single Source of Truth)

## 1. Стек
- Kotlin 2.0.21, Jetpack Compose (Material 3), Clean Architecture + MVI (`StateFlow`).
- Min SDK 26 / Target SDK 34 / Compile SDK 34.
- Тесты: JUnit 5, MockK, Turbine, `StandardTestDispatcher` (для JVM), Compose UI Test (`createComposeRule`, `testTag`).

## 2. Структура пакетов (`com.example.game`)
- `domain/model/` — чистые модели игры: `Player`, `CellState`, `GameMode`, `Difficulty`, `GameStatus`, `GameState`.
- `domain/engine/` — чистая игровая логика: `WinLines`, `GameRules`, `BotEngine`.
- `presentation/` — MVI: `GameUiState`, `UiIntent`, `GameViewModel`.
- `ui/` — Compose UI: `UiTags`, `TicTacToeScreen` (+ `TicTacToeContent`, компоненты выбора режима/сложности, доска, overlay победы).
- `ui/theme/` — тема Material 3.

## 3. Реестр ключевых классов

| Класс | Слой | Ответственность |
| :--- | :--- | :--- |
| `MainActivity` | app | Точка входа, `setContent { TicTacToeTheme { TicTacToeScreen() } }`. |
| `Player` | domain/model | Enum `X`, `O`; `opponent()`. |
| `CellState` | domain/model | Enum `EMPTY`, `X`, `O`; маппинг из/в `Player`. |
| `GameMode` | domain/model | Enum `PVP`, `PVE`. |
| `Difficulty` | domain/model | Enum `EASY`, `MEDIUM`, `UNBEATABLE`. |
| `GameStatus` | domain/model | Sealed: `Idle`, `Playing(currentPlayer)`, `Win(winner, winningLine)`, `Draw`. |
| `GameState` | domain/model | Доменное состояние: board(9), status, gameMode, difficulty, isBoardLocked; derived `isGameOver`, `winningLine`. |
| `WinLines` | domain/engine | 8 выигрышных линий 3x3. |
| `GameRules` | domain/engine | `evaluate(board)` и `applyMove(board, index, player)` — детерминированные правила. |
| `BotEngine` | domain/engine | Выбор хода ИИ; принимает `Random` в конструкторе. Easy=random, Medium=win/block/random, Unbeatable=minimax. |
| `GameUiState` | presentation | UI-состояние: board, status, gameMode, difficulty, isBoardLocked; derived `showModeSelection`, `showDifficultySelection`, `isGameActive`, `statusText`, `difficultyText`, `winningLine`. |
| `UiIntent` | presentation | `SelectMode`, `SelectDifficulty`, `CellClicked(index)`, `NewGame`. |
| `GameViewModel` | presentation | MVI-редьюсер на `StateFlow`; сохраняет состояние в `SavedStateHandle` синхронно в `onIntent()`. Ход бота: `isBoardLocked=true`, `delay(botDelayMs)` на инжектируемом `CoroutineDispatcher`, вычисление хода через `BotEngine`, применение хода, `isBoardLocked=false`. |
| `UiTags` | ui | Константы `testTag` для Compose UI и тестов. |
| `TicTacToeScreen` | ui | Экран: выбор режима -> выбор сложности (PvE) -> игровое поле 3x3, статус, индикатор сложности, «Новая игра». WinLine overlay рисуется только при победе и не перехватывает клики. |

## 4. MVI контракт

### UiState (`GameUiState`)
- `board: List<CellState>` — 9 клеток, индексы 0..8.
- `status: GameStatus` — Idle / Playing / Win / Draw.
- `gameMode: GameMode?` — null до выбора.
- `difficulty: Difficulty?` — только для PvE.
- `isBoardLocked: Boolean` — блокировка кликов во время хода бота.

### UiIntent
- `SelectMode(mode)` — выбор PvP/PvE; PvP сразу стартует, PvE открывает выбор сложности.
- `SelectDifficulty(difficulty)` — старт PvE, игрок X ходит первым.
- `CellClicked(index)` — ход игрока; игнорируется при lock/неактивной игре/не своём ходе/занятой клетке.
- `NewGame` — полный сброс в выбор режима.

### Побочные эффекты
- Отдельный `UiEffect/Channel` пока не используется; задержка бота реализована корутиной в `viewModelScope` на инжектируемом диспетчере.

## 5. Реестр семантических тегов (`Modifier.testTag`)

| Константа | Значение | Назначение |
| :--- | :--- | :--- |
| `UiTags.MODE_PVP` | `btn_mode_pvp` | Кнопка режима 2 игрока. |
| `UiTags.MODE_PVE` | `btn_mode_pve` | Кнопка режима против ИИ. |
| `UiTags.DIFF_EASY` | `btn_diff_easy` | Сложность «Лёгкий». |
| `UiTags.DIFF_MEDIUM` | `btn_diff_medium` | Сложность «Средний». |
| `UiTags.DIFF_UNBEATABLE` | `btn_diff_unbeatable` | Сложность «Непобедимый». |
| `UiTags.INDICATOR_DIFFICULTY` | `indicator_difficulty` | Индикатор выбранной сложности на игровом экране. |
| `UiTags.BOARD` | `game_board` | Контейнер поля 3x3. |
| `UiTags.CELL_PREFIX` | `cell_` | Префикс клетки, итоговый тег `cell_0`..`cell_8`. |
| `UiTags.STATUS_TEXT` | `status_text` | Текст статуса/хода/результата. |
| `UiTags.BTN_NEW_GAME` | `btn_new_game` | Кнопка «Новая игра». |
| `UiTags.MODE_SELECTION` | `mode_selection` | Контейнер выбора режима. |
| `UiTags.DIFFICULTY_SELECTION` | `difficulty_selection` | Контейнер выбора сложности. |

## 6. Тестируемость и DI-точки
- `BotEngine(random: Random = Random.Default)` — детерминированный рандом в тестах.
- `GameViewModel(savedStateHandle, botEngine, botDispatcher, botDelayMs)` — `StandardTestDispatcher` и `botDelayMs=0` для мгновенных автотестов.
- `GameRules` и `BotEngine` — публичные, чистые/детерминированные при фиксированном `Random`.
- `SavedStateHandle` сохраняет board/status/mode/difficulty/lock синхронно после `onIntent()`.
