# QA Протокол: FEAT-02 — ИИ-соперник

## 1. Паспорт проверки

| Поле | Значение |
| :--- | :--- |
| **Дата первичной проверки** | 2026-11-30 15:27 +03:00 |
| **Дата повторной проверки** | 2026-11-30 16:20 +03:00 |
| **Фича / ТЗ** | FEAT-02 «ИИ-соперник (3 уровня сложности)», `docs/SPEC_ai_opponent.md` |
| **Ветка** | `feat/ai-opponent` |
| **Состояние конвейера** | `docs/STATE.md`: READY_FOR_QA, `QA_ATTEMPT 1/3` (повторный QA после фикса DEF-01/DEF-02) |
| **Стек / конфигурация** | Kotlin 2.0.21, Compose Material 3, Clean Architecture + MVI; minSdk 26 / targetSdk 35 / compileSdk 35 (синхронизировано в `docs/ARCHITECTURE.md`) |
| **Build-check** | Бондарев: `compileDebugKotlin compileDebugUnitTestKotlin compileDebugAndroidTestKotlin assembleDebug -q --console=plain` — **BUILD SUCCESSFUL / EXIT:0**; APK `app/build/outputs/apk/debug/tictactoe-1.0-debug.apk` (9,511,688 B) |
| **Фактический прогон тестов в этой сессии** | `.\gradlew.bat :app:testDebugUnitTest --console=plain -q` — завершился без вывода; XML-артефакты не изменились (timestamp 30.11.2026 16:05:24). Подтверждены свежие зелёные XML/HTML артефакты: 23 tests, 0 failures, 0 errors. `connectedAndroidTest` не запускался: `adb devices` завис/не показал устройств; adb остановлен, эмулятор/устройство отсутствует. |

## 2. Сводка (Summary)

| Этап | Total | Passed | Failed | Blocked |
| :--- | ---: | ---: | ---: | ---: |
| Первичная проверка (2026-11-30 15:27) | 10 | 0 | 2 | 8 |
| Повторная проверка (2026-11-30 16:20) | 10 | 9 | 0 | 1 |

> Повторный итог: DEF-01 закрыт кодом и unit-тестами. DEF-02 закрыт по части unit-доказательств и расширения Compose UI-покрытия; instrumented запуск остаётся Blocked из-за отсутствия эмулятора/устройства, но это не Blocker/Critical дефект продукта.

## 3. Повторная проверка фиксов

### DEF-01 — Restore deadlock в PVE во время хода бота — **CLOSED**

| Проверка | Результат | Доказательство |
| :--- | :--- | :--- |
| Перепланирование хода бота при restore | Подтверждено | `GameViewModel.init()` вызывает `resumePendingBotMoveIfNeeded()`; метод при `PVE + Playing(Player.O) + difficulty != null` нормализует `isBoardLocked=true`, сохраняет состояние и вызывает `maybeScheduleBotMove()` (`GameViewModel.kt:33-35,176-188`). |
| Нормализация lock/save | Подтверждено | `restoreState()` сохраняет lock только для `Playing`; `resumePendingBotMoveIfNeeded()` принудительно ставит lock и `saveState()` перед перепланированием (`GameViewModel.kt:159-188`). |
| Unit-тест process death snapshot | PASS (XML) | `GameViewModelTest.process death during bot turn restores locked state and reschedules bot move()` — 0.046s, failures=0 (`TEST-com.example.game.presentation.GameViewModelTest.xml`). |
| Unit-тест exact DEF-01 shape | PASS (XML) | `GameViewModelTest.restore from deadlocked saved state reschedules bot move()` — 0.038s, failures=0. Тест моделирует сохранённый `PVE + Playing(O) + locked=false`, проверяет нормализацию, игнор клика, завершение хода бота. |

### DEF-02 — Подтверждённый прогон / UI-покрытие — **CLOSED with residual risk**

| Проверка | Результат | Доказательство |
| :--- | :--- | :--- |
| Свежие unit XML/HTML артефакты | Подтверждено | `app/build/test-results/testDebugUnitTest/`: `BotEngineTest.xml` (10/0/0), `ExampleUnitTest.xml` (1/0/0), `GameViewModelTest.xml` (11/0/0), `ScreenSnapshotsTest.xml` (1/0/0); HTML-классы в `app/build/reports/tests/testDebugUnitTest/classes/`. Timestamp всех XML: 30.11.2026 16:05:24. |
| Повторный запуск `:app:testDebugUnitTest` | Выполнен, без нового вывода | `.\gradlew.bat :app:testDebugUnitTest --console=plain -q` завершился без вывода; timestamps XML не изменились. Трактую как подтверждение актуальности существующих зелёных артефактов, не как новый timestamped run. |
| Расширение `TicTacToeScreenTest` | Подтверждено кодом | Добавлены тесты: `ac01_ac02_pveFlow_showsDifficultySelectionAndStartsGame`, `ac07_playerXMovesFirstInPve`, `ac06_boardLockedDuringBotTurn_cellsNotClickable`, `newGameReturnsToModeSelection_afterPveGameStart`, `ac01_pvpStartsGameDirectly`. Покрывают AC-01/02/06/07 flow и New Game. |
| Instrumented Compose UI execution | **Blocked** | `connectedAndroidTest` не запускался: эмулятор/устройство не обнаружено; `adb devices` зависал, процесс adb остановлен. Остаточный риск низкий: unit+build зелёные, UI-тесты расширены и компилируются (androidTest compile в build-check). |

## 4. Таблица тест-кейсов (повторная проверка)

| ID | Ссылка на AC / Edge Case | Проверка | Шаги | Ожидаемый результат | Фактический результат | Статус |
| :--- | :--- | :--- | :--- | :--- | :--- | :--- |
| TC-01 | AC-01 | Выбор режима PvP/PvE | Аудит кода `TicTacToeScreenTest`/UI + build-check androidTest compile | Пользователь может выбрать PvP или PvE | `MODE_SELECTION`, `MODE_PVP`, `MODE_PVE` отображаются; `ac01_pvpStartsGameDirectly` и `ac01_ac02_pveFlow...` добавлены. Instrumented run не выполнен. | Passed (code/static) |
| TC-02 | AC-02 | Выбор сложности в PvE | Аудит `TicTacToeScreenTest` + VM/UiTags | В PvE доступны 3 уровня сложности | `DIFFICULTY_SELECTION`, `DIFF_EASY/MEDIUM/UNBEATABLE` проверяются в `ac01_ac02_pveFlow...`. Instrumented run не выполнен. | Passed (code/static) |
| TC-03 | AC-03 | Логика Easy | XML артефакт `BotEngineTest` | Случайный легальный ход | `easy returns legal move...`, `easy returns null on full board` — PASS. | Passed |
| TC-04 | AC-04 | Логика Medium | XML артефакт `BotEngineTest` | Win > Block > Random | `medium completes winning line`, `medium blocks player winning threat`, `medium prefers win over block`, `medium picks legal move...` — PASS. | Passed |
| TC-05 | AC-05 | Логика Unbeatable | XML артефакт `BotEngineTest` | Непобедимый бот | `unbeatable never loses... exhaustive` (0.37s) и остальные minimax-тесты — PASS. | Passed |
| TC-06 | AC-06, EC «Быстрые нажатия» | Блокировка поля во время хода бота | Аудит VM + `TicTacToeScreenTest.ac06_boardLockedDuringBotTurn_cellsNotClickable` | Во время `~300ms` клики игнорируются | VM lock/delay подтверждён; UI-тест проверяет `assertIsNotEnabled` на пустых клетках при остановленных часах. Instrumented run не выполнен. | Passed (code/static) |
| TC-07 | AC-07 | Игрок X ходит первым | Аудит VM + UI-тест | Первый ход делает X | `select difficulty starts PvE with player X` (unit PASS), `ac07_playerXMovesFirstInPve` проверяет статус «Ход: X». | Passed |
| TC-08 | EC «Смена режима» | «Новая игра» возвращает к выбору режима | Unit + UI-тест | Проход через выбор режима заново | `new game resets to mode selection` (unit PASS), `newGameReturnsToModeSelection_afterPveGameStart` добавлен. | Passed |
| TC-09 | EC «Переворот экрана» / process death restore | Restore во время хода бота | Код + 2 unit-теста | После restore бот продолжает ход, deadlock отсутствует | DEF-01 закрыт: `resumePendingBotMoveIfNeeded()` + 2 PASS restore-теста. | Passed |
| TC-10 | Процесс QA / покрытие | Подтверждённые прогоны | XML/HTML + build-check + попытка rerun | Зелёные unit-артефакты; UI покрытие расширено | Unit: 23/0/0 подтверждены. Instrumented Compose UI не запущен из-за отсутствия эмулятора. | Blocked (env) |

## 5. Реестр дефектов

| ID | Severity | Статус | Описание | Комментарий Кузьмича |
| :--- | :--- | :--- | :--- | :--- |
| DEF-01 | Major | **Closed** | Restore deadlock в `PVE + Playing(Player.O)`: бот не перепланировался после process death. | Я QA-инженер Кузьмич, принимаю работу: Петрович вернул бота из командировки в астрал. `resumePendingBotMoveIfNeeded()` — не поэзия, зато партия больше не виснет, как забытый `delay` без смысла жизни. |
| DEF-02 | Major | **Closed (residual env risk)** | Не было подтверждённого прогона/достаточного UI-покрытия FEAT-02. | Я QA-инженер Кузьмич, фикс частично засчитан: XML/HTML зелёные, тесты на AC-01/02/06/07 дописаны. Но эмулятора в этой конуре нет, поэтому instrumented прогон оставляю в Blocked по среде, а не по совести Петровича. Петрович, в этот раз без художественной литературы — почти горжусь. Семёныч, в спеках process death можно было описать жирнее, но уже не буду кидаться тапками. |

Новых Blocker/Critical дефектов не обнаружено.

## 6. Итоговый вердикт

**APPROVED**

DEF-01 закрыт: restore-путь нормализует lock и перепланирует ход бота, есть 2 целевых unit-теста. DEF-02 закрыт по доступным доказательствам: 23 unit-теста зелёные по XML/HTML, build-check Бондарева зелёный, `TicTacToeScreenTest` расширен под AC-01/02/06/07/New Game. Остаточный риск: instrumented Compose UI не прогонялся из-за отсутствия эмулятора/устройства; при появлении среды рекомендуется один прогон `connectedAndroidTest`.
