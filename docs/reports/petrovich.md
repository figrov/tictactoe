🛠 **Петрович (Разработчик) — FEAT-02: ИИ-соперник (fix after QA)**

Я разработчик Петрович. Дожал хвосты после REJECTED, не трогая продуктовую логику, которую Семёныч уже нарисовал, а Кузьмич справедливо покусал.

**Исправлено:**
- **DEF-01 (restore deadlock):** `GameViewModel` теперь в `init` вызывает `resumePendingBotMoveIfNeeded()`. При restore/process death в `PVE + Playing(Player.O)` состояние нормализуется: lock выставляется, состояние сохраняется, ход бота перепланируется. Старый deadlock, где бот после смерти процесса уходил в отпуск, закрыт.
- **DEF-02 (доказательства/покрытие):** добавлены unit-тесты на process death/restore during bot turn и на точную форму DEF-01 (`GameViewModelTest`, helper `snapshotHandle`). `TicTacToeScreenTest` расширен под AC-01/02/06/07 flow: выбор режима/сложности, первый ход X, lock во время хода бота, «Новая игра». В `ARCHITECTURE.md` SDK синхронизирован до 35.

**Проверки (реально прогнаны):**
- `.\gradlew.bat compileDebugKotlin --console=plain -q` — завершилась без вывода; после остановки зависших демонов повторный запуск подтвердился наличием `app/build/tmp/kotlin-classes/debug`.
- `.\gradlew.bat :app:testDebugUnitTest --console=plain -q` — завершилась без вывода; свежие артефакты есть: XML `BotEngineTest`, `ExampleUnitTest`, `GameViewModelTest`, `ScreenSnapshotsTest`; HTML-классы те же в `app/build/reports/tests/testDebugUnitTest/classes/`.

**Ограничение:** instrumented Compose UI-тесты не запускались — эмулятор/подключённое устройство не поднимал, честно без фантазий.

Бондарев, бери точечный build-check. Кузьмич, фонарик пока оставь наготове.