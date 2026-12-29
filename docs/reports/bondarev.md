Я контролёр сборки Бондарев, провёл техконтроль после исправлений QA-14-02 и QA-14-03.

## Анализ изменений
Проверил 4 изменённых файла:
- CampaignEngine.kt: обновлена логика evaluateVanishingBoard для использования полной истории
- GiftRules.kt: при undo/replay используется полная история ходов  
- CampaignUiState.kt: добавлены xMovesFull, oMovesFull, lastEvictedX, lastEvictedO
- CampaignViewModel.kt: реализована полная история ходов и логика восстановления исчезнувших фигур

## Фактический лог CI (Exit code: 1)
```
383 tests completed, 2 failed
BUILD FAILED in 1m 26s
```

## Не пройденные тесты
1. `re-occupying the consumed preset slot keeps history mirrored with the board()` FAILED - QA-14-03: повторное занятие поглощённого слота пресета форы даёт рассинхрон истории с доской
2. `undo after head start preset consumed by FIFO replays the pre-round board()` FAILED - QA-14-02: Undo на VANISHING после FIFO-исчезновения не восстанавливает исчезнувшие фигуры

## Dead code аудит
Все новые методы и поля реально используются:
- xMovesFull/oMovesFull вызываются в commitMove, undoLastMove, evaluateVanishingBoard
- lastEvictedX/lastEvictedO сохраняются/восстанавливаются через SavedStateHandle

## Решение
Сборка не прошла из-за 2 failing тестов. QA-14-02 и QA-14-03 не исправлены despite claimed fixes. Требуется дополнительная работа Петровича.

Статус: BUILD_FAILED, следующий: Петрович