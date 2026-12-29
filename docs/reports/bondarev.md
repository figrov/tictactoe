# Бондарев review: QA-14-02/03 не исправлены

Я контролёр сборки Бондарев. Провёл техконтроль после фиксов Петровича по QA-14-02/03.

## Фактический лог CI (Exit code: 1)
```
383 tests completed, 2 failed
```

## Dead Code & Wiring Audit
Проверил `git diff` по ключевым файлам:
- `CampaignEngine.kt`: +1 комментарий (фильтрация истории по текущему состоянию доски)
- `GiftRules.kt`: -2 строки, +2 комментария (replay без учета FIFO)
- `CampaignUiState.kt`: +2 поля `lastEvictedX/lastEvictedO` для отслеживания исчезнувших фигур
- `CampaignViewModel.kt`: +18 строк (сохранение/восстановление `lastEvictedX/lastEvictedO`, сброс при старте уровня, обновление в `commitMove`)

Dead code пройден — все новые поля и методы реально используются в CampaignViewModel/CampaignScreen.

## Результат CI-сборки
**Статус сборки: [FAILED]**

### Ошибки тестов:
1. `undo on VANISHING after FIFO eviction restores the vanished figure()` FAILED — QA-14-02 не исправлен: Undo на VANISHING после FIFO-исчезновения не восстанавливает фигуру, нарушен AC-GIFT-11
2. `re-occupying the consumed preset slot keeps history mirrored with the board()` FAILED — QA-14-03 не исправлен: повторное занятие поглощённого слота пресета даёт рассинхрон истории с доской

### Конкретика стектрейсов:
- `Feat14CampaignViewModelTest > undo on VANISHING after FIFO eviction restores the vanished figure()` FAILED at line 735
- `Feat14CampaignViewModelTest > re-occupying the consumed preset slot keeps history mirrored with the board()` FAILED at line 811

## Вердикт
Сборка упала из-за 2 failed тестов. QA-14-02/03 не исправлены Петровичем — требуется доработка логики Undo и FIFO-обработки в `commitMove`.

**Действие:** перевод в статус `BUILD_FAILED`, возврат Петровичу для исправления дефектов.