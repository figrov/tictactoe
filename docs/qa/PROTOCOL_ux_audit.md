# Протокол UX-аудита: FEAT-02 ИИ-соперник (`UX_AUDIT`)

## 1. Паспорт проверки

| Поле | Значение |
| :--- | :--- |
| Дата | 2026-11-30 |
| Ветка | `feat/ai-opponent` |
| Аудит | `UX_AUDIT` (внеочередной) |
| Фича / контекст | FEAT-02 — ИИ-соперник, 3 уровня сложности |
| Исполнитель | Кузьмич (qa-engineer) |
| Команда генерации скриншотов | `.\gradlew.bat updateDocsScreens --console=plain` |
| Результат генерации | Успешно; задача копирует из `app/src/test/snapshots/images` в `docs/screens/` |

## 2. Проверенные скриншоты

| # | Файл | Состояние | Наличие |
| :---: | :--- | :--- | :---: |
| 01 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_01_idle.png` | Idle / выбор режима | ✅ |
| 02 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_02_playing_moves.png` | PvP, игра в процессе | ✅ |
| 03 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_03_game_over_win.png` | Победа, WinLine overlay | ✅ |
| 04 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_04_game_over_draw.png` | Ничья | ✅ |
| 05 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_05_new_game_reset.png` | Сброс / новая игра | ✅ |
| 06 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_06_pve_difficulty_selection.png` | PvE, выбор сложности | ✅ |
| 07 | `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_07_pve_bot_move.png` | PvE, после хода бота | ✅ |
| 08 | `com.example.game.ui_ScreenSnapshotsTest_captureBoardLockedDuringBotThinking_08_board_locked_bot_thinking.png` | PvE, доска заблокирована во время хода бота (`isBoardLocked==true`) | ✅ |

**Ограничение:** PNG проверены фактом наличия в `docs/screens/` и успешной генерацией; бинарные изображения в модель не читались. Визуальная оценка выполнена по коду (`TicTacToeScreen.kt`, `UiTags.kt`, `GameUiState.kt`, `GameViewModel.kt`) и по именам/условиям состояний теста. Инструментальные Compose UI тесты на устройстве/эмуляторе не запускались.

## 3. Технический UX-осмотр

| Область | Наблюдение | Оценка |
| :--- | :--- | :---: |
| Отступы/компоновка | Корневой `Column` с `padding(24.dp)`, `Spacer` 8/12/16/20/24dp; карточки с `padding(20.dp)`, кнопки `fillMaxWidth`. Сетка 3x3 через `aspectRatio(1f)`, ячейки с `padding(4.dp)`. | ✅ |
| Обрезка текстов | Статус `TextAlign.Center`, кнопки с текстовыми лейблами без жёсткого ограничения высоты; длинные локализованные строки не проверялись на малых экранах. | ⚠️ |
| Контрастность | Фон `#101820`. Акцент/заголовок `#FEE715`, O `#4FC3F7`, индикатор сложности `#B0BEC5`, WinLine `#FF5252`, граница `#90A4AE`, текст статуса белый. Основные пары читаемы; `#B0BEC5` на тёмном фоне — умеренный контраст для вторичного текста. | ⚠️ |
| WinLineOverlay | `Canvas` внутри `Box` доски, рисуется только при `winningLine != null`; кликабельных модификаторов нет, ввод не перехватывает. | ✅ |
| Блокировка при `isBoardLocked` | `BoardGrid.isLocked = state.isBoardLocked || !state.isGameActive || Win || Draw`; `BoardCell.enabled = !isLocked && cell == EMPTY`. `GameViewModel` ставит lock на ход бота, снимает после применения/ошибки. Snapshot 08 фиксирует `isBoardLocked==true`. | ✅ |
| Видимость locked-состояния | Явного индикатора «Бот думает…»/спиннера нет; статус остаётся `Ход: O` (`GameUiState.statusText`). Пользователь видит заблокированное поле, но не причину ожидания. | ⚠️ |
| Touch targets | Ячейки занимают 1/3 ширины доски при `aspectRatio(1f)` — крупные цели. Кнопки `fillMaxWidth`, Material defaults; явный `minHeight >= 48.dp` не задан. | ⚠️ |
| Статусные тексты | `Idle`: «Выберите режим игры»; `Playing`: «Ход: X/O»; `Win`: «Победил X/O!»; `Draw`: «Ничья!». Понятны и детерминированы. | ✅ |
| Доступность flow | `testTag` покрывает ключевые элементы (`UiTags`). Семантика/contentDescription для символов X/O, кнопок и состояния доски не задана; TalkBack получит ограниченный контекст. | ⚠️ |

## 4. Реестр замечаний

| ID | Severity | Приоритет | Где найдено | Описание | Рекомендация |
| :--- | :--- | :--- | :--- | :--- | :--- |
| UX-01 | Major | P2 | `TicTacToeContent`/`GameBoardSection`, snapshot 08, `GameUiState.statusText` | При `isBoardLocked=true` во время хода бота статус показывает `Ход: O`, но нет явного индикатора ожидания («Бот думает…», прогресс, анимация). Пользователь может воспринимать экран как зависший, особенно при увеличенной задержке/медленном устройстве. | Добавить явный индикатор ожидания при `isBoardLocked && status is Playing(O)`: текст `Бот думает…`, `LinearProgressIndicator` или subtle animation. Сохранить `testTag`/семантику для QA. |
| UX-02 | Minor | P3 | `ModeSelection` / `DifficultySelection` | Нет обратной навигации из экрана выбора сложности в выбор режима. Ошибочный выбор PvE ведёт только через `Новая игра` после старта или отсутствует явный шаг назад до старта. | Добавить кнопку «Назад»/«Сменить режим» на `DIFFICULTY_SELECTION`, возвращающую `gameMode=null, difficulty=null, status=Idle` через отдельный `UiIntent`. |
| UX-03 | Minor | P3 | `GameBoardSection`, кнопка `BTN_NEW_GAME` | `OutlinedButton` использует Material defaults без явного минимального touch target `48.dp`. На плотных/малых экранах или при кастомных настройках доступности цель может быть пограничной. | Задать `modifier = Modifier.testTag(...).heightIn(min = 48.dp)` или обернуть в `minimumInteractiveComponentSize()`; проверить отступы. |
| UX-04 | Minor | P3 | `BoardCell`, кнопки режимов/сложности | Нет `contentDescription`/семантики для TalkBack: ячейки озвучиваются как символ/пустота без координат, кнопки выбора сложности не имеют группового контекста. | Добавить `semantics { contentDescription = ... }` для ячеек (`ряд/колонка, X/O/пусто`), статуса и групп выбора режима/сложности. |
| UX-05 | Cosmetic | P4 | `GameBoardSection` | Индикатор сложности (`#B0BEC5`) — вторичный текст; на части устройств/при ярком солнце контраст может быть недостаточным. | Рассмотреть повышение контраста до `#CFD8DC`/`#ECEFF1` или увеличение веса/размера; сверить с WCAG для вторичного текста. |
| UX-06 | Cosmetic | P4 | UX flow, вне текущего кода фичи | Нет счёта/истории побед и нет персистентности последнего выбранного режима/сложности. Это не дефект FEAT-02, но UX-трение при повторных сессиях. | Зафиксировать как продуктовую идею для будущих фич: счёт сессии, запоминание последнего режима/сложности через DataStore/SavedState. |

## 5. Положительные проверки

| Проверка | Результат |
| :--- | :--- |
| WinLineOverlay не перехватывает клики | ✅ `Canvas` без clickable/indication; overlay только визуальный. |
| Блокировка доски при ходе бота | ✅ `isBoardLocked` пробрасывается в `isLocked`, snapshot 08 подтверждает состояние lock до `advanceUntilIdle()`. |
| Крупные touch targets ячеек | ✅ Ячейки `weight(1f).fillMaxSize()` в квадратной доске, удобны для тапа. |
| Понятные статусы игры | ✅ Явные тексты хода, победы и ничьей. |
| Сброс в выбор режима | ✅ `Новая игра` ведёт в `GameUiState()`/выбор режима, что соответствует AC/New Game flow. |

## 6. Итоговый вердикт

**Вердикт: `APPROVED_WITH_NOTES`**

Блокирующих и критических UX/функциональных дефектов по проверенным артефактам не выявлено. Ключевой риск UX — отсутствие явной обратной связи во время хода бота (UX-01): доска корректно заблокирована, но пользователь не получает текстового/визуального объяснения ожидания. Остальные замечания — Minor/Cosmetic и не блокируют релиз FEAT-02, но должны быть учтены Семёнычем в backlog/spec и Петровичем в следующих UI-итерациях.
