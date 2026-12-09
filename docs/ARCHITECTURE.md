# Архитектура проекта (Single Source of Truth)

## 1. Стек
- Kotlin 2.0.21, Jetpack Compose (Material 3), Clean Architecture + MVI (`StateFlow`).
- Min SDK 26 / Target SDK 34 / Compile SDK 34.
- Тесты: JUnit 5, MockK, Turbine, `StandardTestDispatcher` (для JVM), Compose UI Test (`createComposeRule`, `testTag`), Paparazzi snapshots.

## 2. Структура пакетов (`com.example.game`)
- `domain/model/` — чистые модели игры: `Player`, `CellState`, `GameMode`, `Difficulty`, `GameStatus`, `GameState`.
- `domain/engine/` — чистая игровая логика: `WinLines`, `GameRules`, `BotEngine`.
- `presentation/` — MVI: `GameUiState`, `UiIntent`, `GameViewModel`.
- `ui/` — Compose UI: `UiTags`, `TicTacToeScreen` (+ выбор режима/сложности/стороны, scoreboard, доска, WinLine overlay, game-over actions).
- `ui/theme/` — тема Material 3.
- `res/drawable/` + `res/mipmap-anydpi-v26/` — adaptive launcher icon (`ic_launcher`, `ic_launcher_round`).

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
| `BotEngine` | domain/engine | Выбор хода ИИ; принимает `Random`. `chooseMove(board, difficulty, botPlayer=Player.O)` — бот играет за O или X. Easy=random, Medium=win/block/random, Unbeatable=minimax (depth-aware). |
| `GameUiState` | presentation | UI-состояние: board, status, gameMode, difficulty, isBoardLocked, `playerSide`, `xWins`, `oWins`, `draws`; derived `botPlayer`, `isBotThinking`, `showModeSelection`, `showDifficultySelection`, `showSideSelection`, `isGameActive`, `isGameOver`, `statusText`, `difficultyText`, `winningLine`. |
| `UiIntent` | presentation | `SelectMode`, `SelectDifficulty`, `SelectSide`, `CellClicked(index)`, `NewGame`, `Rematch`, `BackToMenu`, `BackToModeSelection`. |
| `GameViewModel` | presentation | MVI-редьюсер на `StateFlow`; сохраняет состояние в `SavedStateHandle` синхронно в `onIntent()`. PvE: бот ходит за `botPlayer=playerSide.opponent()`, при выборе стороны O или рематче за O делает первый ход за X; `isBoardLocked=true` на время `delay(botDelayMs)`. `resumePendingBotMoveIfNeeded()` восстанавливает отложенный ход после process death. `Rematch` сохраняет mode/difficulty/side/score, `BackToMenu` сбрасывает счёт. |
| `UiTags` | ui | Константы `testTag` для Compose UI и тестов. |
| `TicTacToeScreen` | ui | Экран: выбор режима -> выбор сложности/стороны (PvE) -> игровое поле 3x3, scoreboard, статус/«Бот думает…», «Сыграть ещё»/«В меню»/«Новая игра». WinLine overlay рисуется только при победе и не перехватывает клики. |

## 4. MVI контракт

### UiState (`GameUiState`)
- `board: List<CellState>` — 9 клеток, индексы 0..8.
- `status: GameStatus` — Idle / Playing / Win / Draw.
- `gameMode: GameMode?` — null до выбора.
- `difficulty: Difficulty?` — только для PvE.
- `isBoardLocked: Boolean` — блокировка кликов во время хода бота.
- `playerSide: Player` — сторона человека в PvE (`X` по умолчанию).
- `xWins/oWins/draws: Int` — счёт серии, сохраняется в `SavedStateHandle`.

### UiIntent
- `SelectMode(mode)` — выбор PvP/PvE; PvP сразу стартует, PvE открывает выбор сложности.
- `SelectDifficulty(difficulty)` — открывает выбор стороны в PvE.
- `SelectSide(side)` — старт PvE; при `O` бот сразу делает первый ход за `X`.
- `CellClicked(index)` — ход человека; игнорируется при lock/неактивной игре/не своём ходе/занятой клетке.
- `Rematch` — перезапуск партии с сохранением mode/difficulty/side/score; при стороне O бот снова ходит первым.
- `BackToMenu` — возврат в выбор режима со сбросом счёта.
- `NewGame` / `BackToModeSelection` — возврат в выбор режима (навигация назад из setup).

### Побочные эффекты
- Отдельный `UiEffect/Channel` не используется; задержка бота реализована корутиной в `viewModelScope` на инжектируемом диспетчере.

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
| `UiTags.SCORE_X` | `score_x` | Счётчик побед X. |
| `UiTags.SCORE_O` | `score_o` | Счётчик побед O. |
| `UiTags.SCORE_DRAW` | `score_draw` | Счётчик ничьих. |
| `UiTags.BOT_THINKING_INDICATOR` | `bot_thinking_indicator` | Индикатор ожидания хода бота. |
| `UiTags.BTN_REMATCH` | `btn_rematch` | Кнопка «Сыграть ещё». |
| `UiTags.BTN_MENU` | `btn_menu` | Кнопка «В меню». |
| `UiTags.BTN_BACK` | `btn_back` | Кнопка «Назад» в PvE setup. |
| `UiTags.PVE_SIDE_X` | `pve_side_x` | Выбор стороны X в PvE. |
| `UiTags.PVE_SIDE_O` | `pve_side_o` | Выбор стороны O в PvE. |
| `UiTags.SIDE_SELECTION` | `side_selection` | Контейнер выбора стороны PvE. |

## 6. Тестируемость и DI-точки
- `BotEngine(random: Random = Random.Default)` — детерминированный рандом в тестах; `botPlayer` параметр для игры за X/O.
- `GameViewModel(savedStateHandle, botEngine, botDispatcher, botDelayMs)` — `StandardTestDispatcher` и `botDelayMs=0` для мгновенных автотестов.
- `GameRules` и `BotEngine` — публичные, чистые/детерминированные при фиксированном `Random`.
- `SavedStateHandle` сохраняет board/status/mode/difficulty/lock/playerSide/score синхронно после `onIntent()`: `game.board`, `game.statusType`, `game.currentPlayer`, `game.winner`, `game.winLine`, `game.mode`, `game.difficulty`, `game.locked`, `game.playerSide`, `game.scoreX`, `game.scoreO`, `game.scoreDraw`.
- `resumePendingBotMoveIfNeeded()` перепланирует отложенный ход бота после process death, включая первый ход бота за X при стороне человека O.

## 7. Ресурсы иконки
- `drawable/ic_launcher_background.xml` — тёмный фон `#101820`.
- `drawable/ic_launcher_foreground.xml` — жёлтый `#FEE715` крестик и голубой `#4FC3F7` нолик в safe zone 66×66dp.
- `mipmap-anydpi-v26/ic_launcher.xml`, `mipmap-anydpi-v26/ic_launcher_round.xml` — adaptive icon.
- `AndroidManifest.xml`: `@mipmap/ic_launcher`, `@mipmap/ic_launcher_round`, `@string/app_name`.
- `strings.xml`: `app_name=Крестики-нолики`.

## 8. Визуальные ресурсы карты-саги
- `drawable-nodpi/bg_saga_map.png` — фон карты-саги (генерируется через Cloudflare Workers AI)
- `drawable/level_node_1.xml`..`level_node_7.xml` — векторные иконки уровней:
  - Уровень 1: Классика 3×3 (голубая сетка)
  - Уровень 2: Исчезающие 3×3 (сетка с исчезающей фигурой)
  - Уровень 3: Среднее поле 5×5 (зелёная сетка)
  - Уровень 4: Исчезающие 5×5 (сетка с исчезающей фигурой)
  - Уровень 5: Большое поле 9×9 (фиолетовая сетка)
  - Уровень 6: Исчезающие 9×9 (сетка с исчезающей фигурой)
  - Уровень 7: Бесконечное поле (Гомоку) (алмазная сетка)
- `drawable/heart.xml`, `drawable/lock.xml`, `drawable/check.xml`, `drawable/home.xml` — HUD элементы (сердце, замок, галочка, домик)
