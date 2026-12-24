# SPEC feat11_store_release — FEAT-11: Store Release Prep & AI Hardening

- **Ветка:** `feat/store-release-prep`
- **Автор:** Семёныч (аналитик / арт-директор)
- **Дата:** 2026-12-24
- **Статус:** утверждена для разработки (`READY_FOR_DEV`, следующий агент — Петрович / `android-dev`)

---

## 1. Цель и концепция фичи

FEAT-11 — финальный предрелизный спринт перед публикацией в Google Play и RuStore. Три блока работ:

- **Блок A — готовность к сторам (S1, S2, S6):** реальный пакет `io.github.figrov.tictactoe` вместо dev-пакета `com.example.game`; отображение версии приложения внутри UI; релизная подпись с безопасным fallback без ключей; R8-минификация; сборка AAB в CI.
- **Блок B — закаливание ИИ (S4):** хирургия BotEngine на уровнях L3–L7 (UNBEATABLE): дефект FIFO-истории в ветках minimax, слепые зоны отбора кандидатов (разорванные тройки и вилки), некорректный вес открытых/закрытых четвёрок, «невозможные» линии в оценке 5×5/9×9.
- **Блок C — UX-фиксы и пасхалка (S3, S5):** тёмная тема на всё приложение и читабельный `PlayerNameDialog`; ритмическая пасхалка «1 — пауза — 5 — пауза — 7» по сердечку в HUD карты, открывающая все уровни.

**Продуктовый принцип — честный рейтинг:** пасхалка открывает уровни, но НЕ добавляет ни одного очка в `rating.totalScore` (никаких фейковых очков, anti-ui-slop). Весь пользовательский текст — на русском языке. Ни одна новая фича сверх ТЗ заказчика не добавляется.

---

## 2. Под-таски S1–S7 (формализация ТЗ заказчика)

### S1. Смена пакета и applicationId (`com.example.game` → `io.github.figrov.tictactoe`)

Файлы: `app/build.gradle.kts`, все исходники `app/src/`.

1. `app/build.gradle.kts`: `namespace = "io.github.figrov.tictactoe"`, `applicationId = "io.github.figrov.tictactoe"`.
2. Перенос исходников через **git mv** (сохранение истории):
   - `app/src/main/java/com/example/game/` → `app/src/main/java/io/github/figrov/tictactoe/`;
   - `app/src/test/java/com/example/game/` → `app/src/test/java/io/github/figrov/tictactoe/`;
   - `app/src/androidTest/java/com/example/game/` → `app/src/androidTest/java/io/github/figrov/tictactoe/`.
   Пустые каталоги `com/example/game` удалить.
3. Во всех `.kt`-файлах и в `app/build.gradle.kts` заменить `com.example.game` на `io.github.figrov.tictactoe` (package-декларации, импорты, полные Qualified-имена вроде `com.example.game.R.drawable.*`).
4. Фильтр задачи `updateDocsScreens` в `app/build.gradle.kts` теперь принимает только `feat10_|feat11_` (детали в S7).
5. **Grep-проверка:** вхождений `com.example.game` в `app/`, `*.gradle.kts` и `.github/` не осталось (в `docs/` допускаются исторические упоминания, но раздел «Структура пакетов» в `ARCHITECTURE.md` обновляется в S7).

> **Важно (риск R2):** golden-PNG Paparazzi именованы с пакетом-префиксом (`com.example.game.ui_Feat*…png`, плоские файлы в `app/src/test/snapshots/images/`). После переименования пакета все существующие золотые скриншоты протухают — пересъёмка описана в S7.

### S2. Отображение версии приложения внутри интерфейса

Файлы: `app/build.gradle.kts`, `ui/UiTags.kt`, `ui/CampaignScreen.kt`.

1. В блоке `buildFeatures` включить `buildConfig = true` (доступен `BuildConfig.VERSION_NAME`; формат `versionName = "1.0.$buildNum"` уже задан в `defaultConfig`).
2. В `UiTags.kt` (только дополнение реестра): `const val APP_VERSION = "app_version"`.
3. В `RatingModalOverlay` (`CampaignScreen.kt`) **под кнопкой «Закрыть»** (`UiTags.BTN_CLOSE_RATING`) — подпись:
   - текст `"Версия ${BuildConfig.VERSION_NAME}"` (русский, без технического мусора);
   - `fontSize = 12.sp`, цвет `SecondaryText.copy(alpha = 0.7f)` (#FFCFD8DC @ 70%);
   - `Modifier.testTag(UiTags.APP_VERSION)`, выравнивание по центру, отступ сверху 8.dp;
   - кнопка «Закрыть» остаётся ≥ 48.dp.
4. В `CampaignMapScreen` **в самом низу под кнопкой «Играть»** (внутри слоя с `navigationBarsPadding()`) — ненавязчивый полупрозрачный бейдж:
   - текст `"v${BuildConfig.VERSION_NAME}"`;
   - `fontSize = 11.sp`, цвет `Color.White.copy(alpha = 0.65f)`, подложка `Color(0x66101820)`, радиус 8.dp, padding 8×3.dp, отступ сверху 6.dp;
   - бейдж **не перекрывает** кнопку «Играть» (≥ 48.dp) и узлы уровней L1–L7 ни в Portrait (слой BottomCenter), ни в Landscape (правая колонка 176.dp);
   - системная панель (`navigationBars`) не накрывает бейдж.

### S3. Исправление визуального бага в PlayerNameDialog и тёмной темы

Файлы: `ui/CampaignScreen.kt`, `MainActivity.kt`.

1. `PlayerNameDialog` (тёмная карточка `Color(0xF21C2733)`): в `OutlinedTextFieldDefaults.colors(...)` добавить явные цвета для тёмной темы —
   - `focusedTextColor = Color.White`,
   - `unfocusedTextColor = Color.White`,
   - `unfocusedBorderColor = BorderLight` (#FF90A4AE),
   - `unfocusedLabelColor = SecondaryText` (#FFCFD8DC);
   - существующие `focusedBorderColor = AccentBlue`, `focusedLabelColor = AccentBlue`, `cursorColor = AccentBlue` сохранить.
   previously-баг: в светлой теме введённый текст был чёрным на тёмном фоне (неificated-состояние не задавало text color).
2. `MainActivity.kt`: `TicTacToeTheme(darkTheme = true)` — тёмная тема на всё приложение (все диалоги и карты уже спроектированы под тёмный фон).

### S4. Устранение алгоритмических дефектов в BotEngine.kt (L3–L7 UNBEATABLE)

Файл: `domain/engine/BotEngine.kt`. Четыре независимых фикса.

**S4.1. FIFO-история в ветках minimax (`simulateMove`).**
Симуляция хода должна возвращать не только новую доску, но и **обновлённую историю ходов** (`updatedHistory`) с учётом FIFO-исчезновения на VANISHING-уровнях. На глубине 2–3 в `botHistory`/`oppHistory` не должны оставаться индексы уже удалённых фигур: иначе при повторном занятии клетки FIFO удалял свежую фигуру вместо старейшей. Все ветки (minimax, threat-слой) пробрасывают `updatedHistory` на следующий уровень симуляции.

**S4.2. Слепые зоны в `gomokuCandidates` и `tacticalBestMove`.**
При отборе кандидатов учитывать не только соседей в радиусе 1 (Чебышёв), но и **пустые клетки в радиусе 2 по одной линии с двумя фигурами** — разорванные тройки `X _ X` / `X X _ X` и вилки. Корневой лимит кандидатов: **16 → 24** (узловой лимит minimax остаётся 12). Бюджет: **< 300 мс** на ход (юнит-тесты на 11×11 и 15×15 — судьи).

**S4.3. Открытые и закрытые четвёрки в `evaluateGomokuPosition`.**
- Убрать недостижимую ветку `else CLOSED_FOUR_SCORE` внутри 5-клеточного окна (ветка `else` покрывала `emptyCount == 0` — полное окно «4 своих + 1 чужой», это не угроза четвёрки).
- Для окон с четырьмя своими фигурами проверять **клетки по краям окна** (за пределами четвёрки вдоль линии):
  - настоящий открытая четвёрка `_ X X X X _` (оба конца свободны) → `OPEN_FOUR_SCORE = 12000`;
  - запертая с одного конца `O X X X X _` (один конец свободен) → `CLOSED_FOUR_SCORE = 4000`;
  - оба конца заняты → 0.
- Вражеская сторона — симметрично (−12000 / −4000) с сохранением инварианта FEAT-07: «блокировка вражеской четвёрки приоритетнее своей закрытой». Старые константы 10000/8000 заменены.
- Тактический слой (немедленная победа/блокировка) остаётся первым приоритетом — оценка весов вторична.

**S4.4. `evaluatePosition` для 5×5 (win=4) и 9×9 (win=5).**
- Бонус за **открытые пред-победные линии с двумя свободными концами**: свои +40, вражеские −60.
- **Нулевой атакующий вес** линиям/ранам, которые невозможно достроить до `winCondition` (раньше они завышали оценку и тратили ходы бота).

### S5. Ритмическая пасхалка «1 — пауза — 5 — пауза — 7» по сердечку в HUD карты

Файлы: `domain/engine/SecretKnockDetector.kt` (новый), `ui/CampaignScreen.kt`, `presentation/CampaignViewModel.kt`, `presentation/CampaignUiState.kt`.

1. **`SecretKnockDetector`** — чистый детерминированный класс в `domain/engine/` (без Android-зависимостей; машина состояний — §3.1):
   - принимает таймстемпы тапов (`onTap(timestampMs: Long): Boolean`);
   - быстрый тап < 450 мс — увеличивает серию (текущий burst);
   - пауза 450..2000 мс (включительно) — фиксирует серию в последовательность и начинает новую;
   - пауза > 2000 мс — сбрасывает прогресс;
   - при достижении последовательности `[1, 5]` + текущий тап 7 (burst из 7 быстрых тапов) возвращает `true` и сбрасывается.
2. **`CampaignMapScreen`:** на иконку сердца (`R.drawable.heart`) в верхнем HUD карты — кликабельный модификатор **БЕЗ визуального ripple** (`indication = null`, чтобы не выдавать кнопку), с `remember { SecretKnockDetector() }`; hit-area ≥ 48×48.dp; при срабатывании детектора — `HapticFeedbackConstants.LONG_PRESS` (через `LocalHapticFeedback`) + `onIntent(UiIntent.UnlockAllLevelsEasterEgg)`.
3. **MVI-расширение:**
   - `UiIntent.UnlockAllLevelsEasterEgg` (object) в sealed-классе `UiIntent`;
   - `CampaignUiState.allLevelsUnlocked: Boolean = false`;
   - сохранение флага в `SavedStateHandle` (ключ `campaign.allLevelsUnlocked`) — переживает поворот;
   - в `CampaignViewModel` при интенте: `allLevelsUnlocked = true`, жизни `maxOf(lives, 5)`, `soundManager.play(SoundEvent.L7_FINALE)`; повторный интент при уже открытых уровнях — no-op (идемпотентность, без спама звуком/хаптиком).
4. **`CampaignLevelNodes`:** если `state.allLevelsUnlocked == true` и `campaign.lives > 0` — все непройденные узлы 1..7 становятся активными (`isActive = true`, жёлтый круг без замка); выбранный уровень открывается по нажатию как обычно. **БЕЗ накрутки фейковых очков в рейтинг** — `RatingEngine`/`RatingStats` не трогаются, `totalScore` растёт только от реальных результатов.

### S6. Настройка релизной подписи (signingConfigs.release), R8 и AAB

Файлы: `app/build.gradle.kts`, `app/proguard-rules.pro` (создать), `.github/workflows/android-ci.yml`.

1. `signingConfigs.create("release")`: читать `RELEASE_STORE_FILE`, `RELEASE_STORE_PASSWORD`, `RELEASE_KEY_ALIAS`, `RELEASE_KEY_PASSWORD` из `local.properties` (сначала) или `System.getenv(...)` (fallback). Если файл ключа существует — применять `signingConfigs.getByName("release")`; иначе — **безопасный fallback на debug**: сборка не должна падать на машине/CI без ключа. Ключи и `local.properties` в Git не коммитятся (уже в `.gitignore`).
2. `buildTypes.release`: `isMinifyEnabled = true`, `isShrinkResources = true`.
3. **`app/proguard-rules.pro` физически отсутствует**, хотя `build.gradle.kts` на него ссылается — пока `isMinifyEnabled = false`, файл не потребляется. При включении R8 сборка упадёт. **Создать файл первым делом S6:** keep-правила для Compose/BuildConfig, без reflection-моделей (персистентность ручная — SharedPreferences).
4. `.github/workflows/android-ci.yml`: шаг сборки AAB (`bundleRelease`) и загрузка артефакта `app/build/outputs/bundle/release/*.aab` рядом с существующим `*.apk` (отдельный artifact, например `tictactoe-aab`).

### S7. Тесты, скриншоты и документация

1. **Юнит-тесты `SecretKnockDetectorTest`:** точная последовательность 1—пауза(450..2000)—5—пауза—7 → `true`; сброс при паузе > 2000 мс; игнор хаотичных тапов; границы 449/450/2000/2001 мс; отсутствие повторного срабатывания после успеха.
2. **`Feat11CampaignViewModelTest`:** активация пасхалки (флаг + жизни ≥ 5); сохранность `allLevelsUnlocked` при повороте (SavedStateHandle); отсутствие накрутки `rating.totalScore`; идемпотентность повторного интента.
3. **Дополнения в `Feat10BotEngineTest`:** блокировка разорванной открытой тройки `X X _ X` на Гомоку 11×11; корректная глубина FIFO-истории при повторном занятии исчезнувшей клетки на `VANISHING_5X5` (регресс S4.1); бюджет < 300 мс.
4. **`Feat11ScreenSnapshotsTest`** (4 сцены): `feat11_01_player_name_dialog`, `feat11_02_map_portrait_release`, `feat11_03_rating_with_version`, `feat11_04_map_all_levels_unlocked`.
5. Фильтр `updateDocsScreens` → `feat10_|feat11_`; переснять: `./gradlew updateDocsScreens --console=plain -q`.
6. **Перезапись golden-PNG после смены пакета (риск R2):** удалить все `com.example.game.ui_*.png` из `app/src/test/snapshots/images/`, переснять `recordPaparazziDebug` (урок FEAT-10-FIX: на Windows record-локи обходятся удалением каталога/файлов goldens перед записью).
7. **Документация:** обновить `docs/ARCHITECTURE.md` (раздел FEAT-11: новый пакет `io.github.figrov.tictactoe`, `SecretKnockDetector`, тег `app_version`, изменения BotEngine, подпись/R8/AAB); перевести `docs/STATE.md` в `READY_FOR_BUILD_CHECK` (следующий — Бондарев).

---

## 3. Конечный автомат и чистая логика для `domain/`

### 3.1 `SecretKnockDetector` (domain/engine/)

Чистый Kotlin-класс, без Android-импортов, без wall-clock внутри (таймстемпы инжектируются вызывающей стороной → полная детерминированность в тестах).

**Состояние:** `sequence: List<Int>` (фиксированные завершённые burst-серии, хранятся только последние 2), `armed: Boolean` (`sequence == [1, 5]`), `burstCount: Int`, `lastTapAt: Long?`.

**Константы:** `FAST_TAP_MAX_MS = 450` (строго меньше — быстрый тап), `PAUSE_MAX_MS = 2000` (включительно — пауза), `TARGET_SEQUENCE = [1, 5]`, `FINAL_BURST = 7`.

**Переходы `onTap(t)` (t — таймстемп в мс):**

| Состояние | Условие | Действие | Возврат |
| :--- | :--- | :--- | :--- |
| первый тап (`lastTapAt == null`) | — | `burstCount = 1`, `lastTapAt = t`, `armed = false` | `false` |
| любой | `gap = t − lastTapAt < 0` (откат часов, defensively) | полный сброс, `burstCount = 1` | `false` |
| BURST | `gap < 450` | `burstCount++`; если `armed && burstCount == 7` → полный сброс в IDLE | `true` при 7, иначе `false` |
| BURST | `450 ≤ gap ≤ 2000` | `sequence = (sequence + burstCount).takeLast(2)`; `armed = (sequence == [1,5])`; `burstCount = 1`; `lastTapAt = t` | `false` |
| BURST/ARMED | `gap > 2000` | сброс: `sequence = []`, `armed = false`, `burstCount = 1`, `lastTapAt = t` | `false` |

**Сценарий пасхалки:** тап(1) → пауза 450..2000 → тапы×5 (быстрые) → пауза → тапы×7 (быстрые; на 7-м тапе `armed && burstCount == 7` → `true`). Любое отклонение (лишняя серия, обрыв Sequence, пауза > 2000) — `false`, прогресс сбрасывается или деармится.

### 3.2 MVI-расширение кампании

- `UiIntent.UnlockAllLevelsEasterEgg` — новый object в sealed-классе.
- `CampaignUiState.allLevelsUnlocked: Boolean = false` — единственное хранилище флага (дублей не creating).
- Условие активности узла: `isActive(level) = (level == 1 || (level − 1) ∈ completedLevels) || (allLevelsUnlocked && lives > 0 && level ∉ completedLevels)`.
- Персистентность: `saveState()`/`restoreState()` дублируют флаг в `SavedStateHandle` (по аналогии с существующими ключами FEAT-08/10).

---

## 4. Макет, цвета, локализация, testTag (арт-дирекция)

### 4.1 Палитра (HEX, только существующие токены + два новых значения бейджа)

| Токен | HEX | Использование в FEAT-11 |
| :--- | :--- | :--- |
| `SecondaryText` | `#FFCFD8DC` | строка «Версия …» в рейтинге (@70%), unfocused-лейбл поля имени |
| `BorderLight` | `#FF90A4AE` | unfocused-рамка `OutlinedTextField` |
| White | `#FFFFFFFF` | текст поля имени (focus/unfocus) |
| Бейдж текста | White @ 65% (`#A6FFFFFF`) | «v1.0.N» на карте |
| Бейдж подложки | `#66101820` | полупрозрачная тёмная плашка бейджа |
| `CardDark` / карточка диалога | `#FF1C2733` / `#F21C2733` | карточка `PlayerNameDialog` (без изменений) |
| `AccentYellow` | `#FFFEE715` | жёлтый круг активных узлов (существующий токен пасхалки) |
| `AccentBlue` | `#FF4FC3F7` | focus-рамка/курсор поля имени (без изменений) |

### 4.2 Геометрия

- Строка «Версия …» в `RatingModalOverlay`: 12.sp, по центру, отступ сверху 8.dp под кнопкой «Закрыть» (кнопка ≥ 48.dp не меняется).
- Бейдж на карте: 11.sp, padding 8.dp × 3.dp, радиус 8.dp, отступ сверху 6.dp под «Играть»; внутри `navigationBarsPadding()`; Portrait — слой BottomCenter под кнопкой, Landscape — под контентом правой колонки 176.dp.
- Heart hit-area ≥ 48×48.dp, ripple отсутствует полностью (`indication = null`) — пасхалка не выдаёт себя кнопкой.
- Все существующие кнопки ≥ 48.dp — без изменений.

### 4.3 Локализация

Весь текст на русском: «Версия 1.0.N» (рейтинг), «v1.0.N» (бейдж карты). Версия берётся из `BuildConfig.VERSION_NAME` — никакого хардкода и технического мусора.

### 4.4 testTag (единый реестр `UiTags.kt`, только дополнение)

- `APP_VERSION = "app_version"` — строка версии в модалке рейтинга (обязательно по ТЗ) и бейдж версии на карте (экраны взаимоисключающие, коллизий нет).
- Существующие константы и значения НЕ переименовываются.

### 4.5 Ассеты

Новые векторные/растровые ассеты НЕ требуются: сердце (`R.drawable.heart`), замки и узлы уже существуют. `scripts/gen_art.ps1` в FEAT-11 не задействуется.

---

## 5. Граничные случаи

1. **Поворот экрана:** `allLevelsUnlocked` переживает поворот (SavedStateHandle); состояние `SecretKnockDetector` живёт в `remember` и при повороте сбрасывается — by design (пасхалку нужно войти заново), в тестах VM проверяется только персистентность флага.
2. **Дабл-клик / повторное срабатывание:** детектор сбрасывается после `true`; интент в VM идемпотентен (повтор при `allLevelsUnlocked == true` — no-op, без звука/хаптика).
3. **Heart не перехватывает клики** соседних кнопок HUD (рейтинг, звук): кликабельна только область сердца, без ripple и без оверлеев.
4. **Бейдж версии:** не перекрывает «Играть» и узлы L1–L7 в Portrait и Landscape; `navigationBars`/`statusBars` уважаются.
5. **BotEngine:** бюджет < 300 мс при корневом лимите 24; детерминизм (без Random); регресс FIFO-глубины на `VANISHING_5X5` при повторном занятии исчезнувшей клетки.
6. **Подпись без ключей:** локальная сборка и CI (без секретов)зелены на debug-fallback; ключи/`local.properties` в Git не попадают.
7. **R8:** `assembleRelease`/`bundleRelease` зелёные; `BuildConfig.VERSION_NAME` публичен и не минифицируется (дефолты AGP).
8. **Тёмная тема:** все экраны и диалоги читабельны (карточки проектировались под тёмный фон); светлой темы больше нет.
9. **Пустые/ошибочные состояния:** честный 0% рейтинга (FEAT-10) не меняется; пасхалка на рейтинг не влияет; при `lives == 0` пасхалка уровней не открывает (условие `lives > 0`).

---

## 6. Критерии приёмки (Given–When–Then)

- **AC-REL-01 (S1 — пакет).** *Given* репозиторий на ветке `feat/store-release-prep`; *When* Петрович выполнит S1 (git mv исходников main/test/androidTest, `namespace`/`applicationId = io.github.figrov.tictactoe`, замена во всех `.kt` и gradle, пустые `com/example/game` удалены); *Then* grep `com.example.game` по `app/`+gradle+`.github/` даёт ноль вхождений, `./gradlew compileDebugKotlin testDebugUnitTest` зелёные под новым пакетом.
- **AC-REL-02 (S2 — версия в UI).** *Given* `buildConfig = true` и `VERSION_NAME = "1.0.N"`; *When* открыта модалка рейтинга; *Then* под кнопкой «Закрыть» видна «Версия 1.0.N» (12.sp, SecondaryText@70%, тег `app_version`); *When* карта в Portrait и Landscape; *Then* под «Играть» бейдж «v1.0.N» (11.sp, White@65%, подложка `#66101820`), не перекрывающий кнопку и узлы.
- **AC-REL-03 (S3 — тёмная тема и диалог имени).** *Given* `TicTacToeTheme(darkTheme = true)`; *When* диалог имени открыт, поле в фокусе и без фокуса; *Then* текст белый в обоих состояниях, unfocused-рамка `#FF90A4AE`, лейбл `#FFCFD8DC` — чёрный текст на тёмной карточке невозможен.
- **AC-REL-04 (S4 — FIFO-глубина).** *Given* `VANISHING_5X5`, старейшая фигура исчезла, клетка повторно занята; *When* BotEngine симулирует 2–3 хода; *Then* в симуляции используется `updatedHistory` из `simulateMove`, FIFO удаляет реально старейшую фигуру (не свежую); юнит-тест зелёный, бюджет < 300 мс.
- **AC-REL-05 (S4 — Гомоку и оценка).** *Given* Гомоку 11×11 с разорванной тройкой игрока `X X _ X`; *When* ход бота; *Then* бот блокирует разрыв (кандидаты радиуса 2 по линии); *Given* открытая четвёрка `_XXXX_` / запертая `OXXXX_`; *Then* веса 12000 / 4000, ветка `else CLOSED_FOUR_SCORE` отсутствует; *Given* 5×5/9×9; *Then* открытая пред-победная линия +40/−60, невозможным линиям — нулевой атакующий вес; все тесты BotEngine < 300 мс.
- **AC-REL-06 (S5 — пасхалка).** *Given* карта кампании; *When* тапы по сердечку «1 — пауза(450..2000) — 5 — пауза — 7»; *Then* хаптик LONG_PRESS, `allLevelsUnlocked = true`, жизни ≥ 5, `L7_FINALE`, все непройденные узлы активны без замка, уровень открывается тапом; поворот сохраняет флаг; `rating.totalScore` не изменился; хаос и пауза > 2000 мс не срабатывают.
- **AC-REL-07 (S6 — релизный конвейер).** *Given* отсутствие `RELEASE_*`-ключей; *When* `assembleRelease`; *Then* сборка зелёная с debug-fallback; *Given* ключи и существующий keystore; *Then* применяется release-подпись; R8 включён (minify+shrink), `proguard-rules.pro` существует; CI собирает `bundleRelease` и грузит `*.aab` рядом с `*.apk`.
- **AC-REL-08 (S7 — тесты и доки).** *Given* реализация FEAT-11 завершена; *When* `testDebugUnitTest` + `updateDocsScreens`; *Then* все тесты зелёные (включая `SecretKnockDetectorTest`, `Feat11CampaignViewModelTest`, дополнения `Feat10BotEngineTest`), в `docs/screens/` PNG `feat10_*` и `feat11_01..04`, golden-_png пересняты под новый пакет, `ARCHITECTURE.md` содержит раздел FEAT-11, `STATE.md = READY_FOR_BUILD_CHECK`.

---

## 7. План реализации (порядок для Петровича)

1. **S1** — переименование пакета (git mv + замена + grep-ноль).гейт: `./gradlew compileDebugKotlin --console=plain -q`.
2. **S3** — тёмная тема + цвета `PlayerNameDialog`.
3. **S2** — `buildConfig = true`, `UiTags.APP_VERSION`, версия в рейтинге и бейдж на карте.
4. **S4** — BotEngine (S4.1–S4.4).гейт: `Feat09BotEngineTest`, `Feat10BotEngineTest`, бюджет < 300 мс.
5. **S5** — `SecretKnockDetector`, интент, узлы пасхалки.
6. **S6** — создать `proguard-rules.pro`, signing fallback, R8, CI AAB.гейт: `./gradlew assembleRelease bundleRelease --console=plain -q`.
7. **S7** — тесты, удаление старых golden `com.example.game.ui_*`, `recordPaparazziDebug`, `updateDocsScreens` (фильтр `feat10_|feat11_`), `ARCHITECTURE.md`, `STATE.md → READY_FOR_BUILD_CHECK`.

Все файлы — UTF-8 без BOM, LF. Коммиты — только по протоколу команды.

---

## 8. Риски

- **R1 (R8 + подпись):** `app/proguard-rules.pro` отсутствует, хотя gradle его ссылается — при `isMinifyEnabled = true` AGP упадёт на несуществующем файле. Создавать файл ДО включения R8. Signing-fallback обязан проверяться сборкой без ключей (CI).
- **R2 (Paparazzi + пакет):** golden-имена вшиты с пакетом (`com.example.game.ui_*`, 55+ файлов). После S1 все протухают — обязательное удаление и пересъёмка `recordPaparazziDebug`; помнить про Windows record-локи (FEAT-10-FIX §скриншоты).
- **R3 (бюджет BotEngine):** корневой лимит 16→24 + радиус 2 — риск выхода за 300 мс на 15×15; страж — юнит-тесты с `System.nanoTime` (прогрев + замер).
- **R4 (applicationId):** смена пакета = для сторов это новое приложение (старые dev-установки не обновятся) — приемлемо и намеренно для публикации.
- **R5 (скрытость пасхалки):** by design — heart без ripple, подсказок в UI нет; детектор детерминирован, ломает только точный ритм.