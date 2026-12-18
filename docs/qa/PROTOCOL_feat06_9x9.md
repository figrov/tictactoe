# Протокол QA — FEAT-06: Уровни 5–6 (9×9: 5 в ряд; исчезающие фигуры, лимит 5)

- **Агент:** `qa-engineer` (Кузьмич)
- **Ветка:** `feat/saga-map-7-levels`
- **Дата:** 18.12.2026
- **ТЗ:** `docs/SPEC_feat06_9x9.md` (раздел «Критерии приёмки»), `docs/ARCHITECTURE.md` (секция 7)
- **CI Бондарева (входное состояние):** `Exit code: 0`, 99/99 тестов, `READY_FOR_QA`

## 1. Окружение и прогон

Команда: `./gradlew recordPaparazziDebug --console=plain -q` → `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain` — **BUILD SUCCESSFUL**.

Статистика: **121 всего / 0 упало / 0 ошибок / 0 пропущено** (99 регрессионных + 22 новых).

Новые тестовые классы:
- `app/src/test/java/com/example/game/domain/Feat06Engine9x9Test.kt` (12 тестов)
- `app/src/test/java/com/example/game/presentation/Feat06CampaignViewModelTest.kt` (4 теста)
- `app/src/test/java/com/example/game/ui/Feat06ScreenSnapshotsTest.kt` (6 Paparazzi-сцен)

Фильтр задачи `updateDocsScreens` в `app/build.gradle.kts` переведён с `feat05_` на `feat06_`; `docs/screens/` содержит строго 6 PNG текущей фичи.

## 2. Результаты по критериям приёмки

| AC | Критерий | Метод проверки | Результат |
|----|----------|----------------|-----------|
| **AC-01** | Уровень 5 (9×9) определяет победу 5 в ряд: горизонталь, вертикаль, обе диагонали | `GameRules.evaluate(board, winCondition=5)` + `WinLines.cachedWinLines(81,5)` (140 линий, кэш `assertSame`); негативный кейс «4 в ряд + разбросанная 5-я» → `Playing`; победа через MVI-флоу (`CampaignViewModel`, уровень 5, линия 0–4, уровень засчитан) | **PASS** |
| **AC-02** | Уровень 6 (VANISHING_9X9): FIFO-удаление на 6-м ходу, лимит 5 фигур | `CampaignEngine.evaluateVanishingBoard`: 6-й ход → `removedFigureIndex` = старейшая, новая фигура поставлена, счётчик X=5/O=5; на 5-м ходе удаления нет; fallback при пустой истории; тот же сценарий через MVI (`xMoves`/`oMoves` сдвигаются, бот O тоже упирается в лимит) | **PASS** |
| **AC-03** | На 5-м ходу игрока старейшая фигура пульсирует | `CampaignUiState.vanishingOldestFigureIndex` = `xMoves.first()` при ровно 5 фигурах + ход игрока; `null` при меньшем количестве; Paparazzi-кадр `feat06_03_vanishing_pulse` | **PASS** |
| **AC-04** | ИИ на 9×9 выполняет ход < 500 мс | `BotEngine.chooseMove` (UNBEATABLE) на заполненной части доски (10 фигур вокруг центра), один замер `System.currentTimeMillis` после прогрева кэша: **LARGE_9X9 ≈ 0.69 с суммарно (2 вызова),VANISHING_9X9 ≈ 0.28 с**; оба замера измеренного вызова < 500 мс; без ретраев | **PASS** |
| **AC-05** | Восстановление 9×9 через `SavedStateHandle` без рассинхрона | Пересоздание `CampaignViewModel` из того же `SavedStateHandle` после 3 ходов на уровне 6: доска = **81 клетка**, позиции фигур идентичны, `xMoves`/`oMoves`, `selectedLevel` (boardSize 9, win 5, maxFigures 5), очередь хода сохранены; в handle 81 значение доски и `selectedLevel=6` | **PASS** |

## 3. Скриншоты (docs/screens/, 6 PNG, префикс `feat06_`)

1. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06_sagaMapLevels5And6Region_feat06_01_map.png` — карта-сага: узлы 1–4 пройдены, узел 5 активен (SPEC `feat06_01_map`).
2. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06_large9x9StartEmptyBoard_feat06_02_large_9x9_start.png` — пустое поле 9×9, уровень 5.
3. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06_vanishingOldestFigurePulse_feat06_03_vanishing_pulse.png` — 5 фигур игрока на уровне 6, пульсация старейшей (индекс 40).
4. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06_vanishingFifoAfterSixthMove_feat06_04_vanishing_fifo.png` — поле после 6-го хода: клетка 40 стёрта FIFO, новая в 60, лимит 5 у обоих.
5. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06WinDialogCentered_feat06_05_win_dialog.png` — центрированный диалог победы на 9×9 (AC-B1).
6. `com.example.game.ui_Feat06ScreenSnapshotsTest_feat06BotThinkingIndicator_feat06_06_ai_thinking.png` — индикатор раздумий бота (`bot_thinking_indicator`).

Замечание: автоматический визуальный осмотр PNG текущей моделью QA невозможен (нет image-инпута) — критический просмотр кадров делегирован этапу визуального аудита (`game-analyst` / Семёныч).

## 4. Регрессия и чистота

- Все 99 прежних тестов (FEAT-01..05, включая `ScreenSnapshotsTest` feat05 и `RegressionSnapshotsTest`) — зелёные, без правок.
- В `src/main/` нарушений не выявлено: AC-B1 (центрирование диалогов), AC-B2 (константы `UiTags`), AC-B3 (нет дубля `selectedLevel`, размер доски только из `selectedLevel.boardSize`), AC-B4 (кэш линий, кандидаты радиуса 2, глубина 2, реальная история оппонента) подтверждены кодом и тестами.
- Ошибки компиляции/тестов во время подготовки были в собственных QA-сценариях (индексы антидиагонали 9×9: верная линия 8–16–24–32–40; `Boolean` флаг `isGameOver`; занятая ботом клетка после FIFO) — исправлены в `src/test/`, код приложения не тронут, возврат Петровичу не требовался.

## 5. Вердикт

**0 багов в `src/main/`. Все AC-01..AC-05 — PASS. Статус: `READY_FOR_VISUAL_REVIEW`, следующий агент — `game-analyst` (Семёныч).**

---
18.12.2026 | `feat/saga-map-7-levels` | QA_ATTEMPT 0/3 | PROTOCOL: `docs/qa/PROTOCOL_feat06_9x9.md`
