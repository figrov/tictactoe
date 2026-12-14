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
- `CampaignEngine.kt` — логика кампании и уровней с FIFO механикой для VANISHING уровней.
- `CampaignViewModel.kt` — управление состоянием кампании с историей ходов (`xMoves`, `oMoves`), сохранением через `SavedStateHandle`.
- `CampaignUiState.kt` — состояние UI с полями HUD, ботом, экранами.
- `CampaignScreen.kt` — экран карты-саги с S-образной кривой, HUD и модальными диалогами.
- `GameRules.kt` — базовые правила игры, оценка победы/ничьей.
- `BotEngine.kt` — ИИ-оппонент: minimax (UNBEATABLE), эвристика (MEDIUM), random (EASY); fallback на первый доступный ход; поддержка VANISHING через симуляцию.
- `WinDialog/LossDialog/DrawDialog.kt` — модальные диалоги в оверлее с затемнением `0xB8000000`.
- `BoardGrid/BoardCell/WinLineOverlay` — адаптивная сетка под `boardSize` (3×3, 5×5, 9×9).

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
- `cell_0` .. `cell_N` — ячейки поля (индекс)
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

## 6. MVI-состояния FEAT-04 + РАУНД 3
- `heartsCount: String` — только число (без emoji)
- `livesLostBadge: String?` — бейдж «-1 ❤️» ТОЛЬКО при `currentScreen == GameBoard && status is Win && winner != playerSide`
- `levelsProgress: String` — формат `${completedLevels.size}/7`
- `levelInfoText: String` — «Ур. N • Название» (`maxLines=1`, `Ellipsis`)

**РАУНД 3 изменения:**
- Диалоги в модальном `Box` оверлее с затемнением `0xB8000000` поверх всего экрана
- `BoardGrid/Cell/WinLineOverlay` — параметр `boardSize`. Матрица адаптивности: 3×3 → 48.sp/4.dp/12dp; 5×5 → 28.sp/6.dp/8dp; 9×9 → 16.sp/2.dp/4dp
- `BotEngine.chooseMove` fallback на первый ход при `null` из minimax/mediumMove
- Фон `GameBoardSection` — `Image(bg_saga_map, ContentScale.Crop)` + оверлей `0xA6101820`
- При `lives <= 0` плашка «Жизни закончились!» + кнопка `ResetCampaign`
- `CampaignEngine.evaluateVanishingBoard` — валидация `validHistory` для FIFO удаления

**Раунд 3.1 — стабилизация корутин и тестов:**
- `CampaignViewModel.handleCampaignLevelSelect` — перед запуском нового уровня вызывается `botJob?.cancel()`, чтобы фоновая корутина бота с предыдущего матча не могла «просочить» ход на пустую доску после сброса `xMoves/oMoves`.
- `CampaignEngineTest` (сценарий multiple moves) — исправлена последовательность: после 7-го хода X (`index=7`, удалил самую старую фигуру в 0) свободна только клетка 5 (`freeCell`). 8-й ход O теперь корректно записывается в `oMoveHistory.add(freeCell)` и проходит без `IllegalStateException`.
- `CampaignViewModelTest` (сценарии 1-4) — стабильность прогона обеспечена отменой `botJob` при выборе уровня; `advanceUntilIdle()` после `Rematch` не находит «затесавшуюся» корутину бота.
- `DebugVanishingTest` — проходит: 8 ходов X на `VANISHING_3X3` с FIFO, финальная победа X верхней линией, ограничение ≤3 фигур каждого игрока соблюдается.

</content>