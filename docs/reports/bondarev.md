# Bondarev CI Report — FEAT-05 «Уровни 3–4 (поле 5×5)»

Я контролёр сборки Бондарев. Прогон CI-проверки: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain`

## Фактический лог CI (Exit code: 1)

**80 tasks**, **66 тестов выполнено**, **9 FAILED**, `BUILD FAILED in 3m 20s`.

```
CampaignViewModelTest > AC-02 rematch on vanishing level resets moves and bot does not move() FAILED
    java.lang.IndexOutOfBoundsException: Index 4 out of bounds for length 3 at CampaignViewModel.kt:230
CampaignViewModelTest > scenario1 node 2 becomes current after level 1 win() FAILED
    org.opentest4j.AssertionFailedError at CampaignViewModelTest.kt:183
CampaignViewModelTest > scenario1 win dialog has no next level button and advances via map() FAILED
    java.lang.ClassCastException at CampaignViewModelTest.kt:154
CampaignViewModelTest > scenario1 win level 1 gives plus one life and advances to level 2() FAILED
    org.opentest4j.AssertionFailedError at CampaignViewModelTest.kt:122
CampaignViewModelTest > scenario2 bot win shows loss dialog and reduces life() FAILED
    java.lang.IndexOutOfBoundsException at CampaignViewModelTest.kt:212
CampaignViewModelTest > AC-03 bot job cancelled on campaign back to map() FAILED
    java.lang.IndexOutOfBoundsException at CampaignViewModelTest.kt:358
CampaignViewModelTest > scenario4 three consecutive losses reach zero lives() FAILED
    java.lang.IndexOutOfBoundsException at CampaignViewModelTest.kt:289
CampaignViewModelTest > R3-1 level select cancels pending bot coroutine - no leaked move on new board() FAILED
    java.lang.IndexOutOfBoundsException at CampaignViewModelTest.kt:385
DebugVanishingTest > debug AC-01 step by step() FAILED
    org.opentest4j.AssertionFailedError at DebugVanishingTest.kt:59
```

## Дефекты в коде Петровича

### Критично: UI/коде-баг индексации (строка 230)
`app/src/main/java/com/example/game/presentation/CampaignViewModel.kt:230`:
```kotlin
if (current.board[index] != CellState.EMPTY) {
```
**Ошибка:** Нет проверки `index < current.board.size`. При старте Уровня 1 (3×3, доска длиной 9) бот/тест кликает по индексу ≥ 9 → `IndexOutOfBoundsException: Index 4 out of bounds for length 3`.

**Исправить:** Добавить guard перед доступом к массиву:
```kotlin
if (index >= current.board.size || current.board[index] != CellState.EMPTY) return
```

### Второстепенно: дубликат логики и отсутствие логирования
Строки 230-237 повторяют проверку пустой клетки дважды. Требуется рефакторинг и удаление мёртвого кода.

## Архитектура / MVI / UX — OK
- `GameRules.evaluate(board, winCondition, currentPlayer)` работает корректно (гибкая сигнатура).
- `WinLines.generateWinLines(25, 4)` генерирует 40 линий для 5×5.
- `vanishingOldestFigureIndex` в `CampaignUiState` возвращает индекс старейшей фигуры для пульсации.
- `BoardCell` с `animateFloatAsState` для opacity-пульсации — не фризит UI, соответствует AC-04.
- Сохранены все `testTag` + добавлены `cell_0..cell_24`, русский текст в HUD/диалогах, системные отступы учтены.

## Verdict
**CI FAILED**. Требуется исправление `handleCellClick` и повторный прогон тестов.

---
Дата: 2026-12-15 | Ветка: `feat/saga-map-7-levels` | QA_ATTEMPT: 0/3
