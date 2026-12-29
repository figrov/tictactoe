# Бондарев: Техконтроль FEAT-14 (раунд 4) — BUILD_FAILED

**Статус сборки:** [FAILED]

**Фактический лог CI (Exit code: 1):**
```
383 tests completed, 1 failed

FAILURE: Build failed with an exception.

* What went wrong:
Execution failed for task ':app:testDebugUnitTest'.
> There were failing tests. See the report at: file:///D:/Projects/tictactoe/app/build/reports/tests/testDebugUnitTest/index.html

* Try:
> Run with --scan to get full insights.

BUILD FAILED in 4m 8s
```

**Критический баг QA-14-03:** тест `re-occupying the consumed preset slot keeps history mirrored with the board` FAILED

**Анализ дефекта:**
- Проблема в `CampaignViewModel.commitMove` (строки 851-868): условие `history.indexOf(removed)` не работает корректно
- При повторном занятии поглощённого слота пресета форы (X@4) движок даёт слоту приоритет FIFO
- Запись X@4 остаётся в истории: `xMoves=[5,7,4,0]` против доски `X={5,7,0}`
- Нарушен инвариант «запись истории ↔ фигура на доска» (AC-GIFT-11)

**Dead code аудит:** пройден — все изменения в `domain/engine/`, `domain/gift/`, `presentation/` реально вызываются

**Решение:** статус `BUILD_FAILED`, возврат Петровичу для исправления QA-14-03.