# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/ai-opponent`
- **Текущая фича:** FEAT-02 (ИИ-соперник, 3 уровня сложности)
- **Спецификация:** `docs/SPEC_ai_opponent.md`
- **Протокол QA:** `docs/qa/PROTOCOL_ai_opponent.md`
- **Текущий статус:** READY_FOR_QA
- **Следующий агент:** **Кузьмич** (`qa-engineer`) — повторный QA FEAT-02 после фикса DEF-01/DEF-02
- **Счетчик попыток QA (QA_ATTEMPT):** 1 / 3

## Что сделано

1. **Бондарев (2026-11-29):** build-check FEAT-02 — `compileDebugKotlin compileDebugUnitTestKotlin compileDebugAndroidTestKotlin assembleDebug` **BUILD SUCCESSFUL / EXIT:0**; APK собран; статус переведён в `READY_FOR_QA`.
2. **Кузьмич (2026-11-30, QA):** оформлен `docs/qa/PROTOCOL_ai_opponent.md`. Подтверждённого зелёного прогона `testDebugUnitTest` в сессии не было, XML/HTML отчётов выполнения отсутствовали. Зафиксированы DEF-01 [MAJOR] restore-deadlock при process death во время хода бота (`PVE + Playing(Player.O)`) и DEF-02 [MAJOR] отсутствие подтверждённого прогона/недостаточное Compose UI-покрытие FEAT-02.
3. **Петрович (2026-11-30, fix):** закрыл DEF-01/DEF-02 по коду и локальным доказательствам. `GameViewModel` перепланирует ход бота при restore/process death (`resumePendingBotMoveIfNeeded()` в `init`, нормализация lock/save). Добавлены 2 unit-теста restore/deadlock в `GameViewModelTest` и расширен `TicTacToeScreenTest` под AC-01/02/06/07 flow. `docs/ARCHITECTURE.md` синхронизирован до SDK 35. `compileDebugKotlin -q` и `:app:testDebugUnitTest -q` прогнаны; XML/HTML артефакты есть для `BotEngineTest`, `ExampleUnitTest`, `GameViewModelTest`, `ScreenSnapshotsTest`. Instrumented Compose UI не запускались (нет эмулятора).
4. **Бондарев (2026-11-30, build-check):** точечный аудит фикса DEF-01/DEF-02 подтвердил `resumePendingBotMoveIfNeeded()`/restore-нормализацию, новые restore unit-тесты, расширенный `TicTacToeScreenTest` и sync SDK 35 в ARCHITECTURE. Полный build-check `compileDebugKotlin compileDebugUnitTestKotlin compileDebugAndroidTestKotlin assembleDebug -q --console=plain` — **BUILD SUCCESSFUL / EXIT:0**. APK: `app/build/outputs/apk/debug/tictactoe-1.0-debug.apk` (9,511,688 байт). Мусор/код не коммитил.

## Действия

1. **Кузьмич** — повторный QA FEAT-02 по `docs/SPEC_ai_opponent.md` и `docs/qa/PROTOCOL_ai_opponent.md`: проверить фиксы DEF-01/DEF-02, подтвердить unit-артефакты, при наличии устройства/эмулятора прогнать instrumented Compose UI; оформить вердикт.

---
**Дата обновления:** 2026-11-30  
**Автор:** Бондарев (build-controller)  
**Статус:** READY_FOR_QA  
**Следующий агент:** Кузьмич (qa-engineer)
