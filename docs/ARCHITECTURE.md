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
- `CampaignUiState.kt` — состояние UI с историей ходов (xMoves, oMoves) и полями для HUD.
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой, HUD и диалогами завершения уровня.
- `GameRules.kt` — базовые правила игры.
- `BotEngine.kt` — ИИ-оппонент с учётом исчезающих фигур (VANISHING): `chooseMove` принимает `levelType` и `moveHistory`, симуляция хода делегируется в `CampaignEngine.evaluateVanishingBoard`; минимакс ограничен по глубине (`MINIMAX_MAX_DEPTH = 9`).
- `ic_saga_lock.xml` — тематическая иконка замка для карты-саги.
- `ic_saga_check.xml` — тематическая иконка галочки для карты-саги.
- `WinDialog.kt` — диалог победы с одной кнопкой "На карту" (`btn_to_map`). Кнопка "Следующий уровень" удалена в Раунде 2.
- `LossDialog.kt` — диалог поражения с кнопками "Заново" (если жизни > 0) / "На карту".
- `DrawDialog.kt` — диалог ничьей с кнопками "Заново" / "На карту".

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
- `btn_next_level` — кнопка "Следующий уровень"
- `btn_rematch` — кнопка "Заново"
- `game_board` — игровое поле
- `status_text` — текст состояния игры
- `btn_back` — кнопка возврата
- `x_moves` — история ходов игрока X
- `o_moves` — история ходов игрока O

## 5. S-образная кривая координат (FEAT-04)
- L1: (0.45, 0.82) — начальная точка
- L2: (0.33, 0.67) — первый изгиб влево
- L3: (0.49, 0.54) — центральная точка
- L4: (0.63, 0.42) — изгиб вправо
- L5: (0.48, 0.34) — центральная точка
- L6: (0.76, 0.29) — центр верхней правой дуги тропы
- L7: (0.68, 0.23) — площадка перед крыльцом домика, ниже HUD

## 6. Новые MVI-состояния для FEAT-04
- `heartsCount: String` — только число жизней (без emoji), рядом с векторной иконкой `R.drawable.heart`
- `livesLostBadge: String?` — бейдж потери жизни ("-1 ❤️"), отображается когда `status is Win && winner != playerSide`
- `levelsProgress: String` — прогресс прохождения в формате `${completedLevels.size}/7`
- `levelInfoText: String` — информация об уровне ("Уровень N • Название")
- `showDialogWin: Boolean` — отображение диалога победы
- `showDialogLoss: Boolean` — отображение диалога поражения
- `showDialogDraw: Boolean` — отображение диалога ничьей
- `canRematch: Boolean` — доступность кнопки "Заново" (при жизнях > 0)
- Логика узлов карты: `isCurrent = !completed && N == currentLevel && lives > 0`; `isCompleted = completedLevels.contains(N)`; переход на следующий уровень — только через карту.