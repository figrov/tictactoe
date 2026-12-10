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
- `CampaignEngine.kt` — логика кампании и уровней с защитой при 0 жизней (исправлена FIFO механика без привязки к номерам уровней).
- `CampaignViewModel.kt` — управление состоянием кампании с историей ходов.
- `CampaignUiState.kt` — состояние UI с историей ходов (xMoves, oMoves).
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой и правильными иконками.
- `GameRules.kt` — базовые правила игры.
- `BotEngine.kt` — ИИ-оппонент.
- `ic_saga_lock.xml` — тематическая иконка замка для карты-саги.
- `ic_saga_check.xml` — тематическая иконка галочки для карты-саги.

## 4. Реестр семантических тегов (`Modifier.testTag`)
- `level_node_1` .. `level_node_7` — узлы карты уровней
- `hearts_count` — счетчик жизней
- `levels_progress` — прогресс прохождения
- `btn_play_current` — кнопка игры текущего уровня
- `campaign_screen` — экран кампании
- `game_board` — игровое поле
- `status_text` — текст состояния игры
- `btn_back` — кнопка возврата
- `x_moves` — история ходов игрока X
- `o_moves` — история ходов игрока O

## 5. S-образная кривая координат (FEAT-04)
- L1: (0.5, 0.85) — начальная точка
- L2: (0.3, 0.70) — первый изгиб влево
- L3: (0.5, 0.55) — центральная точка
- L4: (0.7, 0.40) — изгиб вправо
- L5: (0.5, 0.25) — центральная точка
- L6: (0.3, 0.10) — изгиб влево
- L7: (0.5, 0.05) — конечная точка