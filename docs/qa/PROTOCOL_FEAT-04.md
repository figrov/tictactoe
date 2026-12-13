# Протокол QA: FEAT-04 Раунд 3 (AC-01..AC-07)

## Дата проведения: 2026-12-13
## QA-инженер: Кузьмич

## Объект тестирования: FEAT-04 Раунд 3 — исправление дефекта "вечный ход O", отмена корутины бота, UI-стилизация

## Команда проверки:
`./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain`
- **testDebugUnitTest:** 66 тестов, 1 failure, 0 errors — exit 1
- **updateDocsScreens:** скриншоты не обновлены (сборка упала)
- **compileDebugAndroidTestKotlin:** exit 0

## Реестр тестов (66 тестов):
| Класс | Тестов | Описание |
|-------|--------|----------|
| BotEngineTest | 13 | ИИ-оппонент, минимакс, блокировка |
| CampaignEngineTest | 8 | Логика кампании, FIFO, жизни |
| CampaignViewModelTest | 17 | НОВЫЕ: AC-01..AC-07, сценарии 1-4 |
| GameViewModelTest | 16 | Базовый геймплей (регрессия) |
| RegressionSnapshotsTest | 3 | FEAT-03 регрессия |
| ScreenSnapshotsTest | 7 | FEAT-04 R3 скриншоты (не обновлены) |
| ExampleUnitTest | 1 | Базовый пример |

## Статус сборки:
**Exit code: 1** - СБОРКА УПАЛА
**BUILD FAILED in 28s**

## Дефекты:
### Критический дефект AC-01:
- **Тест:** `AC-01 figures never exceed 3 on vanishing level during full exchange()` FAILED
- **Ошибка:** expected: `<8>` but was: `<6>`
- **Место:** CampaignViewModelTest.kt:404
- **Описание:** Тест ожидает 8 ходов игрока X, но реально выполнено только 6
- **Причина:** Логика исчезновения фигур работает некорректно - фигуры удаляются раньше ожидаемого
- **Влияние:** Нарушен геймплей уровня "Исчезающие фигуры 3x3"

### Проверка остальных AC:
- **AC-02 (Rematch):** ✅ Тест пройден - история очищается, бот не ходит
- **AC-03 (Back to Map):** ✅ Тест пройден - корутина бота отменяется
- **AC-04 (UI фон):** Не проверен - сборка не завершилась
- **AC-05 (UI диалоги):** Не проверен - сборка не завершилась  
- **AC-06 (UI 0 жизней):** Не проверен - сборка не завершилась
- **AC-07 (Scalability):** Не проверен - сборка не завершилась

## Анализ кода:
### CampaignEngine.evaluateVanishingBoard (строки 91-98):
```kotlin
val validHistory = moveHistory.filter { it in board.indices && board[it] == CellState.fromPlayer(player) }
val vanishingIndex = validHistory.firstOrNull() ?: playerFigures.first().index
```
**Проблема:** Если `validHistory` пуст, используется `playerFigures.first().index`, что может привести к удалению не той фигуры

### CampaignViewModel:
- Добавлен `botJob` для отмены корутины ✅
- Вызовы `cancel()` в `handleRematch()`, `handleCampaignBackToMap()` ✅
- Логика `applyScore` использует `status.winner == next.playerSide` ✅

## Требования к исправлениям:
1. **Срочно:** Исправить логику FIFO в `CampaignEngine.evaluateVanishingBoard`
   - Улучшить валидацию истории ходов
   - Гарантировать, что удаляется только валидная фигура текущего игрока
2. **Регрессионное тестирование:** После исправления перезапустить все 66 тестов
3. **UI-компоненты:** После успешной сборки проверить AC-04, AC-05, AC-06, AC-07

## Итог:
🔴 **REJECTED** - Критический дефект AC-01 нарушает геймплей. Требуется срочный фикс логики исчезновения фигур. QA_ATTEMPT: 1/3

---
**ПОВТОРНАЯ ПРОВЕРКА (Раунд 2):**
- Дата: 2026-12-13
- Статус: СБОРКА УПАЛА (Exit code: 1)
- Проблема: AC-01 figures never exceed 3 - тест ожидает 8 ходов, но выполнено только 6
- Причина: Ошибка в CampaignEngine.evaluateVanishingBoard - при пустом validHistory используется playerFigures.first().index, что приводит к некорректному удалению фигур
- Требуется: Исправить логику FIFO с гарантией удаления только валидных фигур текущего игрока