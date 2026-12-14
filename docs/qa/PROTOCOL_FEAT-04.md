# Протокол QA: FEAT-04 Раунд 3.1 (Stability & Bot Coroutine Cancellation)

## Дата проведения: 14.12.2026
## QA-инженер: Кузьмич (qa-engineer)
## Ветка: `feat/saga-map-7-levels`
## Объект тестирования: FEAT-04 (Раунд 3.1) — стабилизация тестов и отмена корутины бота при выборе уровня

## Команда проверки (фактический запуск):
`./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q`

- **testDebugUnitTest:** 66/66 зелёных (0 failures, 0 errors) — из XML-отчётов `app/build/test-results/testDebugUnitTest/`
- **updateDocsScreens:** `docs/screens/` очищена, 7 PNG feat04 переписаны (Paparazzi, DeviceConfig.PIXEL_5), сигнатуры PNG валидны
- **compileDebugAndroidTestKotlin:** OK (теги берутся из `UiTags.kt`)
- **Exit code: 0**

> Примечание: в отчёте Бондарева фигурировало «73/73 тестов». Фактическая сьют-метрика из XML-отчётов прогона — **66 тестов**. Расхождение не влияет на вердикт, но учтено в отчёте.

## Реестр тестов (66 тестов, 11 сьютов):
| Класс | Тестов | Описание |
|-------|--------|----------|
| BotEngineTest | 13 | ИИ: minimax/medium/random, fallback, исчерпывающие партии |
| CampaignViewModelTest | 18 | AC-01..AC-03, сценарии 1-4 + **НОВЫЙ R3-1 (level select cancel)** |
| GameViewModelTest | 16 | Базовый геймплей (регрессия) |
| CampaignEngineTest | 4 | evaluateVanishingBoard, FIFO, validHistory |
| RegressionSnapshotsTest | 3 | FEAT-03 регрессия (в docs/screens/ не копируется) |
| ScreenSnapshotsTest | 7 | FEAT-04 ключевые экраны (копируются в docs/screens/) |
| CampaignEngineDebugTest / CampaignEngineSimpleTest | 1+1 | Дебаг-сьюты движка |
| DebugVanishingTest | 1 | Сквозная сессия VANISHING_3X3, 8 ходов X, победа верхней линией |
| SimpleDebugTest / ExampleUnitTest | 1+1 | Дебаг / пример |

### Новый регрессионный тест R3.1:
`CampaignViewModelTest`: `R3-1 level select cancels pending bot coroutine - no leaked move on new board`
Сценарий: X ходит → корутина бота запущена с задержкой 1000ms (доска заперта) → игрок выбирает уровень 2 → `advanceUntilIdle()`.
Ассерты: новая доска пуста, фигур O = 0, `xMoves/oMoves` пусты, `isBoardLocked == false`, статус `Playing(X)`, `selectedLevel.number == 2`.
Покрывает ядро R3.1: `botJob?.cancel()` в `handleCampaignLevelSelect` (CampaignViewModel.kt:208).

## Матрица AC (SPEC_FEAT-04_R3.md):
| AC | Критерий | Статус |
|----|----------|--------|
| AC-01 | VANISHING_3X3: фигур игрока ≤ 3 | ✅ unit (ViewModel) + DebugVanishingTest (8 ходов, FIFO, победа X верхней линией) |
| AC-02 | Rematch: полная очистка `xMoves/oMoves`, бот молчит | ✅ unit (ViewModel, delay 1000ms) |
| AC-03 | Back to Map: корутина бота отменена, бот не ходит | ✅ unit (ViewModel) |
| R3.1 | Выбор уровня: отмена корутины бота, новый уровень чистый | ✅ НОВЫЙ unit-тест + код-ревью (cancel на строках 128/172/208/349) |
| AC-04 | Фон — карта-сага + оверлей `0xA6101820` | ✅ состояние зафиксировано в тестах, скриншот `feat04_01`/`feat04_02` готов к визуальному аудиту |
| AC-05 | Диалоги Win/Loss/Draw — модальные оверлеи, затемнение `0xB8000000` | ✅ состояния зафиксированы в тестах, скриншоты `feat04_02/04/05` |
| AC-06 | 0 жизней: плашка «Жизни закончились!» + `ResetCampaign` | ✅ `feat04_zeroLivesRematchBlocked` (canRematch=false) + скриншот `feat04_06` |
| AC-07 | boardSize → адаптивные шрифты/отступы | ✅ регрессионно: BoardGrid принимает `boardSize` (матрица 3×3/5×5/9×9), компиляция зелёная |

## Скриншоты в `docs/screens/` (7 PNG, обновлены 14.12.2026):
1. `..._feat04_01_saga_map_initial.png` — карта-сага, начальное состояние
2. `..._feat04_02_level1_win_dialog.png` — WinDialog поверх поля (оверлей + фон-карта)
3. `..._feat04_03_saga_map_after_level1.png` — карта после победы (галочка L1, L2 активен)
4. `..._feat04_04_level2_loss_dialog.png` — LossDialog, бейдж «-1 ❤️»
5. `..._feat04_05_draw_dialog.png` — DrawDialog
6. `..._feat04_06_zero_lives.png` — «Жизни закончились!», 0 жизней
7. `..._feat04_07_hud_hearts_count.png` — HUD: число без дубля emoji

## Итог:
🟢 **APPROVED** — все тесты зелёные (66/66), Exit code 0, скриншоты ключевых экранов обновлены.
Перевод `docs/STATE.md`: **`READY_FOR_VISUAL_REVIEW`** (следующий агент: Семёныч, визуальный UX-аудит).
