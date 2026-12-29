# Отчёт Бондарева — Технический контроль FEAT-14 (Раунд 5)

Я контролёр сборки Бондарев. Провёл повторный CI-прогон для фичи FEAT-14 после финальных исправлений Петровича.

## Контекст
- Активная ветка: `feat/rewarded-gift-box`
- Статус: BUILD_FAILED → READY_FOR_BUILD_CHECK
- QA_ATTEMPT: 0/3 (новый раунд после ESALATED_TO_USER)

## Аудит изменений
Проверил `git diff --name-only` — 4 изменённых файла:
- `app/src/main/java/io/github/figrov/tictactoe/domain/engine/CampaignEngine.kt`
- `app/src/main/java/io/github/figrov/tictactoe/domain/gift/GiftRules.kt`
- `app/src/main/java/io/github/figrov/tictactoe/presentation/CampaignUiState.kt`
- `app/src/main/java/io/github/figrov/tictactoe/presentation/CampaignViewModel.kt`

Dead code аудит пройден: все новые методы и параметры реально вызываются из CampaignViewModel/CampaignScreen.

## Фактический лог CI (Exit code: 1)
```
> Task :app:testDebugUnitTest

Feat14CampaignViewModelTest > re-occupying the consumed preset slot keeps history mirrored with the board() FAILED
    org.opentest4j.AssertionFailedError at Feat14CampaignViewModelTest.kt:811

383 tests completed, 1 failed

> Task :app:testDebugUnitTest FAILED

30 actionable tasks: 1 executed, 29 up-to-date
FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:testDebugUnitTest'.
> There were failing tests. See the report at: file:///D:/Projects/tictactoe/app/build/reports/tests/testDebugUnitTest/index.html

* Try:
> Run with --scan to get full insights.

BUILD FAILED in 1m 33s
```

## Анализ сбоя
Баг QA-14-03 всё ещё присутствует: тест `re-occupying the consumed preset slot keeps history mirrored with the board()` на строке 811 проваливается.

Проблема: при повторном занятии поглощённого слота пресета форы движок даёт слоту приоритет FIFO, условие фикса `removed == GiftRules.headStartCenterIndex(board.size) && current.giftHeadStartApplied` не срабатывает → запись исчезнувшей фигуры остаётся в истории, нарушая инвариант «запись истории ↔ фигура на доска».

## Решение
Сборка упала, упал тест, дефект в коде подтверждён. Статус устанавливаю `BUILD_FAILED`, возвращаю задачу Петровичу для окончательного фикса.

Следующий шаг: Петрович должен исправить логику обработки повторного занятия слота пресета в `CampaignViewModel.commitMove`.