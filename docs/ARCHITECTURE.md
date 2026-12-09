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
- `CampaignEngine.kt` — логика кампании и уровней с защитой при 0 жизней.
- `CampaignViewModel.kt` — управление состоянием кампании с историей ходов.
- `CampaignUiState.kt` — состояние UI с историей ходов (xMoves, oMoves).
- `CampaignScreen.kt` — экран карты-саги с фонами и иконками.
- `GameRules.kt` — базовые правила игры.
- `BotEngine.kt` — ИИ-оппонент.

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