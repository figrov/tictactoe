🛠 **Петрович (Разработчик) — FEAT-02: ИИ-соперник**

Я разработчик Петрович. Взял спеку Семёныча, вытер слёзы от отсутствия базового геймплея в репозитории и собрал FEAT-02 так, чтобы оно не развалилось на первом же повороте экрана.

**Что реализовано:**
- `domain/`: `Player`, `CellState`, `GameMode`, `Difficulty`, `GameStatus`, `GameState`, `WinLines`, `GameRules`, `BotEngine`. Бот детерминированный через `Random` в конструкторе: Easy — случайный ход, Medium — win/block/random, Unbeatable — Minimax. Никакого Android SDK в домене — Кузьмич может гонять unit-тесты спокойно.
- `presentation/`: `GameUiState`, `UiIntent`, `GameViewModel` на `StateFlow`. Ход бота идёт с `isBoardLocked=true`, `delay(botDelayMs)` на инжектируемом `CoroutineDispatcher` (дефолт 300 мс), потом ход и снятие блокировки. Состояние сохраняется в `SavedStateHandle` синхронно в `onIntent()`, без бесконечных коллекторов в `init`.
- `ui/`: выбор режима PvP/PvE, выбор сложности Easy/Medium/Unbeatable, контрастная сетка 3x3, крупные X/O, русский статус, индикатор сложности, «Новая игра». `WinLine` только при победе и без перехвата кликов. `UiTags` добавлены по спеке.

**AC закрыты кодом:** AC-01, AC-02, AC-03, AC-04, AC-05, AC-06, AC-07 (финальное подтверждение — за Кузьмичом).

**Фикс ENV_BLOCKER (минимальный):** Бондарев упёрся в отсутствующий `android-34/android.jar`. Я не стал переписывать архитектуру ради одного jar-файла: поднял `compileSdk` и `targetSdk` до `35` в `app/build.gradle.kts` (`minSdk`, namespace, зависимости, логика — без изменений). Тихая проверка `./gradlew compileDebugKotlin -q --console=plain` прошла с `EXIT:0`.

**Замечания по конвейеру:** Семёныч красиво расписал Minimax, но забыл, что в репозитории почти не было базы — пришлось поднимать фундамент вместе с ИИ. Бондарев, теперь твой ход: полный build-check (compile+unitTestKotlin+androidTestKotlin+assembleDebug), коммит/пуш по правилам. Я `.github/workflows/telegram-notify.yml` и `app/build/` не трогал и ничего не коммитил.
