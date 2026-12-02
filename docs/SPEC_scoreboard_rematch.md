# Спецификация FEAT-03: Scoreboard, Quick Rematch, Side Selection, App Icon & PvE UX Polish

## 1. Цель и концепция
Цель фичи — превратить прототип в полноценную игру, улучшив UX (согласно бэклогу `UX-01..UX-04`, `UX-07..UX-09`) и внедрив элементы удержания через сессионный счёт и быстрый рематч. Также обновляется визуальная идентификация приложения через адаптивную иконку.

**Основные компоненты:**
- **Launcher Icon:** Адаптивная векторная иконка.
- **PvE UX:** Выбор стороны (X или O), индикатор «раздумий» бота, навигация «Назад».
- **Scoreboard:** Отображение счёта серии (X : O : Ничьи) в верхней части экрана.
- **Game Flow:** Разделение на «Сыграть ещё» (реванш без сброса счёта) и «В меню» (сброс счёта).

## 2. User Flow
1. **Запуск:** Пользователь видит новую иконку «Крестики-нолики».
2. **Выбор режима:**
   - **PvP:** Сразу переход к игре.
   - **PvE:** Выбор сложности $\to$ (Новое) Выбор стороны (X или O) $\to$ Игра.
   - *Доступно:* Кнопка «Назад» из выбора сложности/стороны в выбор режима.
3. **Процесс игры:**
   - При игре за `O` в PvE: Бот делает первый ход $\to$ Индикатор «Бот думает...» $\to$ Игрок ходит.
   - При `isBoardLocked == true`: Клетки неактивны, виден индикатор ожидания.
4. **Завершение партии:**
   - Поверх поля появляется Overlay с результатами.
   - **«Сыграть ещё»:** Перезапуск той же партии (тот же режим, сложность, сторона) $\to$ Счёт сессии сохраняется.
   - **«В меню»:** Возврат в выбор режима $\to$ Счёт сессии сбрасывается в 0.

## 3. Техническое проектирование

### 3.1. Domain & State (Logic)
- **`ScoreState` (в `GameViewModel`):** `winsX: Int`, `winsO: Int`, `draws: Int`. Должно сохраняться в `SavedStateHandle`.
- **`PvESide` (в `GameViewModel`):** `X` (игрок первый) или `O` (бот первый).
- **`GameStatus` (существующий):** Должен корректно обрабатывать `Playing` во время хода бота (индикатор).
- **`isBoardLocked`:** Блокирует ввод во время хода бота.

### 3.2. Presentation (UI/UX)
- **Scoreboard Component:** Горизонтальный ряд `score_x`, `score_o`, `score_draw` в верхней части. Использование шрифта `tnum` (tabular numbers) для стабильности верстки при изменении цифр.
- **Bot Thinking Indicator:** Текст или компактный `LinearProgressIndicator` под/вместо статуса при `isBoardLocked && mode == PVE`.
- **Buttons:** 
    - Все CTA: `heightIn(min = 48.dp)`.
    - Эффект нажатия: `scale(0.96f)` + `HapticFeedback.longPress()` или `textHandle`.
    - Скругления: Концентрические (inner/outer radius) для соответствия `compose-game-feel`.
- **Accessibility (TalkBack):**
    - Клетки: `contentDescription = "Ряд ${row}, колонка ${col}, ${cellState}"`.
    - Кнопки: Чёткие `contentDescription`.
    - Статус: `liveRegion = Politeness.Assertive`.

### 3.3. Adaptive Icon Spec
- **Background:** `#101820` (Dark Navy).
- **Foreground:** 
    - `X`: `#FEE715` (Yellow).
    - `O`: `#4FC3F7` (Sky Blue).
    - Размещение: В безопасной зоне `66x66dp`.
- **Localization:** `strings.xml` -> `app_name` = "Крестики-нолики".

## 4. Контракт TestTags

| Тег | Значение | Описание |
| :--- | :--- | :--- |
| `score_x` | `score_x` | Текст счётчика побед X. |
| `score_o` | `score_o` | Текст счётчика побед O. |
| `score_draw` | `score_draw` | Текст счётчика ничьих. |
| `bot_thinking_indicator` | `bot_thinking_indicator` | Индикатор ожидания бота. |
| `btn_rematch` | `btn_rematch` | Кнопка «Сыграть ещё». |
| `btn_menu` | `btn_menu` | Кнопка «В меню». |
| `btn_back` | `btn_back` | Кнопка «Назад». |
| `pve_side_x` | `pve_side_x` | Выбор стороны X. |
| `pve_side_o` | `pve_side_o` | Выбор стороны O. |

*(Существующие теги `board`, `cell_0..8`, `status_text`, `btn_new_game` и др. остаются)*

## 5. Критерии приёмки (Acceptance Criteria)

### AC-01: Launcher Icon & Localization
**Given** приложение установлено на устройство с `minSdk 26`  
**When** пользователь видит иконку в лаунчере  
**Then** иконка адаптивная, на тёмном фоне `#101820`, содержит жёлтый X и голубой O, название приложения — «Крестики-нолики».

### AC-02: PvE Side Selection & Bot Turn
**Given** игрок выбрал режим PvE и сторону `O`  
**When** игра начинается  
**Then** бот автоматически делает первый ход за `X`, поле блокируется (`isBoardLocked = true`), игрок ждёт завершения хода бота.

### AC-03: Bot Thinking Indicator
**Given** идет ход бота (PvE, `isBoardLocked = true`)  
**When** экран отображает статус игры  
**Then** виден индикатор «Бот думает…» (UX-01).

### AC-04: Navigation & Back Button
**Given** игрок находится на экране выбора сложности или стороны  
**When** нажата кнопка «Назад»  
**Then** происходит переход на экран выбора режима без сброса текущих настроек (UX-02).

### AC-05: Scoreboard Persistence
**Given** идет серия игр  
**When** происходит победа/ничья или поворот экрана/process death  
**Then** счёт `X : O : Draw` отображается корректно и сохраняется (UX-07).

### AC-06: Rematch vs Menu Flow
**Given** партия завершена  
**When** нажата «Сыграть ещё»  
**Then** игра перезапускается в том же режиме/стороне, счёт сохраняется (UX-08).  
**When** нажата «В меню»  
**Then** пользователь возвращается в начало, счёт сессии обнуляется (UX-09).

### AC-07: Ergonomics & Accessibility
**Given** пользователь с TalkBack или в условиях плохой видимости  
**When** взаимодействует с UI  
**Then** кнопки имеют высоту $\ge$ 48dp, есть тактильный отклик, а ячейки озвучиваются семантически (UX-03, UX-04).

## 6. План реализации (Sub-tasks)
1. [ ] **Icon:** Создать `ic_launcher_background.xml`, `ic_launcher_foreground.xml` и адаптивные XML. Обновить `AndroidManifest.xml`.
2. [ ] **Domain:** Обновить `GameState` и `GameUiState` (добавить `score`, `pveSide`, `isBotThinking`).
3. [ ] **ViewModel:** Реализовать логику сохранения счёта в `SavedStateHandle`, обработку `Rematch` и `ExitToMenu` интентов.
4. [ ] **UI - Scoreboard:** Создать компонент счётчика.
5. [ ] **UI - PvE Flow:** Добавить экраны выбора сложности и стороны. Реализовать навигацию «Назад».
6. [ ] **UI - Polish:** Добавить `bot_thinking_indicator`, настроить `heightIn(48.dp)`, анимации нажатия и TalkBack.
7. [ ] **Tests:** Написать Unit-тесты для `ViewModel` (счёт, реванш, выбор стороны) и Compose UI-тесты для новых `testTag`.
