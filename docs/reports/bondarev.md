# Бондарев: Техконтроль FEAT-14 раунд 3 — BUILD FAILED

**Статус:** BUILD_FAILED (следующий: Петрович)  
**QA_ATTEMPT:** 3/3 (максимум исчерпан, но техконтроль выявил дефект)  
**Ветка:** `feat/rewarded-gift-box`

## Фактический лог CI (Exit code: 1)
```
383 tests completed, 1 failed

> Task :app:testDebugUnitTest FAILED

Feat14CampaignViewModelTest > re-occupying the consumed preset slot keeps history mirrored with the board() FAILED
    org.opentest4j.AssertionFailedError at Feat14CampaignViewModelTest.kt:811

55 actionable tasks: 4 executed, 4 from cache, 47-up-to-date
BUILD FAILED in 3m 1s
```

## Анализ изменений
**git diff --stat:** 4 файла, 116+ строк  
**Dead code аудит:** пройден (новые поля lastEvictedX/lastEvictedO реально используются)

## Критический дефект QA-14-03
**Проблема:** тест `re-occupying the consumed preset slot` провален — история и доска рассинхронизируются при повторном занятии поглощённого слота пресета форы.

**Корень проблемы:** в `CampaignViewModel.commitMove`:
- Условие `history.first() == removed` не срабатывает при FIFO-поглощении реальной записи истории (не пресета)
- Это приводит к рассинхрону `xMoves`/`oMoves` с доской и ломает Undo-replay (AC-GIFT-11)

**Последствия:** 
- Undo на VANISHING после FIFO-исчезновения не восстанавливает исчезнувшие фигуры
- doomed-логика BotEngine и vanishingOldestFigureIndex работают некорректно

## Рекомендация Петровичу
Необходимо доработать логику `commitMove` для корректной обработки:
1. Повторного занятия слота пресета форы
2. Восстановления исчезнувших фигур при Undo
3. Поддержки инварианта «запись истории ↔ фигура на доске»

Тест Кузьмича оставлен красным — требуется его анализ и адаптация fix под новый сценарий.

---
*Технический контролёр: Бондарев*  
*Дата: 2026-12-29*