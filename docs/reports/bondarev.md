Я контролёр сборки Бондарев. Провел финальную проверку сборки после исправления FIFO логики Петровичем.

## Анализ изменений:
- Петрович исправил алгоритм удаления фигур в CampaignEngine.kt на FIFO-сортировку по индексу
- Добавлено поле `botJob` в CampaignViewModel.kt с явной отменой корутин
- Реализован полный сброс состояния при рематче и выходе на карту

## Фактический лог CI (Exit code: 1):
```
65 tests completed, 5 failed
> Task :app:testDebugUnitTest FAILED
```

## Упавшие тесты:
1. CampaignEngineTest > test evaluateVanishingBoard - multiple moves simulation() FAILED
2. CampaignEngineDebugTest > debug step by step() FAILED  
3. CampaignEngineSimpleTest > test simple vanishing scenario() FAILED
4. CampaignViewModelTest > AC-01 figures never exceed 3 on vanishing level during full exchange() FAILED
5. DebugVanishingTest > debug AC-01 step by step() FAILED

## Причина провала:
Новые тесты показывают, что исправленный FIFO-алгоритм работает некорректно. Тест ожидают, что после 8 ходов у каждого игрока будет по 8 записей в истории ходов, но алгоритм удаления фигур нарушает эту логику. 

## Решение:
Сборка провалена из-за логических ошибок в FIFO-алгоритме. Требуется дополнительная отладка алгоритма удаления фигур.

Статус: BUILD_FAILED (следующий: Петрович)