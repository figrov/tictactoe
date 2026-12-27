🎯 **Деливери — Старт FEAT-13: BotEngine Critical Fixes**

Команда, фиксируем критические падения тестов BotEngineTest и GameViewModelTest! 

**Ситуация:** Точные причины падений найдены в BotEngine.kt — проблемы с глубиной перебора на 3×3, переполнение Int и отладочный мусор.

**Задача Петровичу (android-dev):**
1. BotEngine.kt — идеальный перебор для 3×3 (board.size <= 9)
2. Устранить переполнение Int в threatScore 
3. Удалить debug_bot.kt и debug метод из BotEngineTest.kt
4. Обновить ARCHITECTURE.md и перезаписать petrovich.md
5. Статус READY_FOR_BUILD_CHECK

**Семёныч, Бондарев, Кузьмич — на standby!**

🔥 *Деливери командует, Бондарев — чисти скриншоты!*