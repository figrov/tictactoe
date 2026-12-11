# Протокол QA: FEAT-04 Раунд 2 (AC-12..AC-16)

## Дата проведения: 2026-12-11
## QA-инженер: Кузьмич

## Объект тестирования: CampaignScreen.kt, CampaignViewModel.kt, CampaignUiState.kt, BotEngine.kt

## Команда проверки:
`./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain`
- **testDebugUnitTest:** 62 теста, 0 failures, 0 errors — exit 0
- **updateDocsScreens:** 7 PNG скопированы в docs/screens/ (фильтр feat04_)
- **compileDebugAndroidTestKotlin:** exit 0

## Реестр тестов (62 теста):
| Класс | Тестов | Описание |
|-------|--------|----------|
| BotEngineTest | 13 | ИИ-оппонент, минимакс, блокировка |
| CampaignEngineTest | 8 | Логика кампании, FIFO, жизни |
| CampaignViewModelTest | 14 | НОВЫЕ: AC-12..AC-16, сценарии 1-4 |
| GameViewModelTest | 16 | Базовый геймплей (регрессия) |
| RegressionSnapshotsTest | 3 | FEAT-03 регрессия (не копируется в docs/screens/) |
| ScreenSnapshotsTest | 7 | FEAT-04 R2 скриншоты с assertions |
| ExampleUnitTest | 1 | Базовый пример |

## Скриншоты в docs/screens/ (7 PNG):
1. `feat04_01_saga_map_initial` — карта-сага: узел 1 жёлтый, узлы 2-7 замки
2. `feat04_02_level1_win_dialog` — WinDialog: одна кнопка «На карту» (нет «Следующий уровень»)
3. `feat04_03_saga_map_after_level1` — карта после победы: узел 1 синий+галочка, узел 2 жёлтый, 1/7
4. `feat04_04_level2_loss_dialog` — LossDialog: бейдж -1 ❤️, кнопка «Заново» доступна
5. `feat04_05_draw_dialog` — DrawDialog: «Ничья!»
6. `feat04_06_zero_lives` — 0 жизней: «Заново» заблокирована, только «На карту»
7. `feat04_07_hud_hearts_count` — HUD: одна иконка сердца и число (без дубля emoji)

## Проверка AC-12..AC-16:
### AC-12: HUD жизней без дублирования
- ✅ `heartsCount = campaignState.lives.toString()` — только число, без emoji
- ✅ `livesLostBadge = "-1 ❤️"` при проигрыше (Win с winner != playerSide)
- ✅ `livesLostBadge = null` при победе игрока и ничьей
- ✅ `spacedBy(16.dp)` + `Spacer(weight 1f)` — отступ между жизнями и заголовком
- ✅ `testTag hearts_count` на тексте с числом

### AC-13: Корректный диалог при победе бота
- ✅ `Win(winner == playerSide)` → WinDialog
- ✅ `Win(winner != playerSide)` → LossDialog
- ✅ `applyScore`: xWins инкрементируется только при winner == X, oWins — только при winner == O

### AC-14: Переход на следующий уровень только через карту
- ✅ WinDialog содержит только btn_to_map (нет btn_next_level)
- ✅ Узлы: isCompleted = completedLevels.contains(N), isCurrent = !completed && N == currentLevel && lives > 0
- ✅ Прогресс HUD: `${completedLevels.size}/7`

### AC-15: Бот учитывает исчезающие фигуры
- ✅ BotEngine.chooseMove принимает levelType и moveHistory
- ✅ simulateMove делегирует в CampaignEngine.evaluateVanishingBoard для VANISHING_*
- ✅ Минимакс ограничен MINIMAX_MAX_DEPTH = 9

### AC-16: Обновлённые тесты и скриншоты
- ✅ 14 новых тестов CampaignViewModelTest покрывают все сценарии
- ✅ 7 скриншотов в docs/screens/ (строго 5-7)
- ✅ Старые FEAT-03 тесты перенесены в RegressionSnapshotsTest

## Сценарии AC-16:
1. ✅ Победа на Уровне 1 → WinDialog → карта: узел 1 синий, узел 2 жёлтый, 1/7, жизни 4
2. ✅ Поражение от бота → LossDialog, жизни -1, бейдж -1 ❤️
3. ✅ Ничья → DrawDialog, жизни не меняются
4. ✅ 0 жизней → «Заново» заблокирована, только «На карту»

## Дефекты:
- Критические: не обнаружено
- Мажорные: не обнаружено
- Минорные замечания (не блокеры):
  - `applyScore` использует `status.winner == Player.X` для levelResult вместо `status.winner == playerSide`. В кампании playerSide всегда X, поэтому работает корректно, но не устойчиво к смене стороны.

## Итог:
🟢 **APPROVED** — 62/62 тестов зелёные, 7 скриншотов готовы для визуального аудита Семёныча.
