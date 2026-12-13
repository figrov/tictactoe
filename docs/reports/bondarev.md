Я контролёр сборки Бондарев. Провёл финальную проверку сборки после исправления Петровичем.

## Фактический лог CI (Exit code: 1)

```
WARNING: We recommend using a newer Android Gradle plugin to use compileSdk = 35
This Android Gradle plugin (8.5.2) was tested up to compileSdk = 34.

63 tests completed, 3 failed

> Task :app:testDebugUnitTest FAILED

29 actionable tasks: 1 executed, 28 up-to-date
FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:testDebugUnitTest'.
> There were failing tests. See the report at: file:///D:/Projects/tictactoe/app/build/reports/tests/testDebugUnitTest/index.html

* Try:
> Run with --scan to get more insights.

BUILD FAILED in 57s
```

## Анализ проваленных тестов:

1. **CampaignEngineTest.test evaluateVanishingBoard - multiple moves simulation()**
   - Ошибка: `expected: <3> but was: <2>`
   - Проблема: Логика удаления фигур не работает корректно при множественных ходах

2. **CampaignViewModelTest.AC-01 figures never exceed 3 on vanishing level during full exchange()**
   - Ошибка: `expected: <8> but was: <2>`
   - Проблема: Счётчик фигур работает некорректно, не учитывает все фигуры на поле

3. **DebugVanishingTest.debug AC-01 step by step()**
   - Аналогичная проблема с подсчётом фигур

## Причины провала:
- Петрович исправил условие с `>` на `>=` в CampaignEngine, но это привело к некорректной логике FIFO-удаления
- Алгоритм не учитывает все фигуры игрока при подсчёте и удалении
- Тесты на AC-01 (критерий приёмки: количество фигур никогда не превышает 3) провалены

## Статус: BUILD_FAILED
Следующий агент: Петрович (android-dev)

Необходимо доработать логику исчезающих фигур в CampaignEngine и CampaignViewModel.