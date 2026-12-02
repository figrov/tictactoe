# QA Протокол: FEAT-03 — Scoreboard, Quick Rematch, Side Selection, App Icon & PvE UX Polish

## 1. Паспорт проверки

| Поле | Значение |
| :--- | :--- |
| **Дата проверки** | 2026-12-02 19:19 +03:00 |
| **Фича / ТЗ** | FEAT-03, `docs/SPEC_scoreboard_rematch.md` |
| **Ветка** | `feat/scoreboard-rematch` |
| **Состояние конвейера** | `docs/STATE.md`: READY_FOR_QA, `QA_ATTEMPT 0/3` |
| **Build-check (Бондарев)** | `compileDebugKotlin compileDebugUnitTestKotlin compileDebugAndroidTestKotlin assembleDebug -q --console=plain` — EXIT 0 |
| **QA прогон** | `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin --console=plain -q` — EXIT 0 (повторный подтверждающий прогон также EXIT 0) |
| **Среда** | Windows 11, JDK/Gradle из проекта; instrumented запуск не выполнялся (эмулятор/устройство не подключены) |

## 2. Сводка

| Этап | Total | Passed | Failed | Blocked |
| :--- | ---: | ---: | ---: | ---: |
| Unit tests (XML) | 33 | 33 | 0 | 0 |
| Android test compile | 1 | 1 | 0 | 0 |
| AC/UX проверки FEAT-03 | 7 | 6 | 0 | 1 (частично) |
| Скриншоты (имена/размеры) | 14 | 14 | 0 | 0 |

## 3. Результаты тестов (XML)

| Suite | Tests | Failures | Errors | Skipped | Time, s |
| :--- | ---: | ---: | ---: | ---: | ---: |
| `com.example.game.domain.engine.BotEngineTest` | 13 | 0 | 0 | 0 | 0.263 |
| `com.example.game.ExampleUnitTest` | 1 | 0 | 0 | 0 | 0.027 |
| `com.example.game.presentation.GameViewModelTest` | 16 | 0 | 0 | 0 | 0.215 |
| `com.example.game.ui.ScreenSnapshotsTest` | 3 | 0 | 0 | 0 | 15.823 |
| **Итого** | **33** | **0** | **0** | **0** | **16.328** |

Доказательства: `app/build/test-results/testDebugUnitTest/*.xml`.

## 4. Проверка Acceptance Criteria

| AC | Проверка | Доказательство | Статус |
| :--- | :--- | :--- | :--- |
| AC-01 Icon & Localization | Адаптивная иконка, фон `#101820`, X `#FEE715`, O `#4FC3F7`, safe zone 66dp, `app_name=Крестики-нолики`, manifest ссылается на mipmap/round/label | `drawable/ic_launcher_background.xml` (295 B), `drawable/ic_launcher_foreground.xml` (849 B), `mipmap-anydpi-v26/ic_launcher*.xml` (348 B), `values/strings.xml`, `AndroidManifest.xml` | PASS (static) |
| AC-02 PvE Side Selection & Bot Turn | Выбор стороны O -> бот ходит первым за X, `isBoardLocked=true`, после хода игрока O | `GameViewModel.handleSelectSide()` + `maybeScheduleBotMove()`; `BotEngine` принимает `botPlayer`; тесты `selecting side O makes bot play as X and move first`, `process death while bot is first move as X...`; snapshot `09/10` | PASS |
| AC-03 Bot Thinking Indicator | При `isBotThinking` виден индикатор «Бот думает…» | `GameUiState.isBotThinking`; `TicTacToeScreen.kt` показывает `LinearProgressIndicator` с `UiTags.BOT_THINKING_INDICATOR` и статус «Бот думает…»; snapshot `08`, `09` | PASS |
| AC-04 Navigation & Back | «Назад» из сложности/стороны ведёт в выбор режима без сброса счёта | `UiIntent.BackToModeSelection`, `handleBackToModeSelection()` сбрасывает setup, сохраняет score; `BackButton` на экранах сложности/стороны; UiTag `btn_back` | PASS (code/unit) |
| AC-05 Scoreboard Persistence | Счёт X:O:Draw отображается, `tnum`, сохраняется при рематче/restore/process death | `GameUiState.xWins/oWins/draws`, `Scoreboard` с `tnum`; `SavedStateHandle` ключи `game.scoreX/O/Draw`, `game.playerSide`; тесты `rematch keeps score...`, `back to menu resets score...`, `saved state restores score and player side`, `process death while bot is first move as X...`; snapshots `11/12/13` | PASS |
| AC-06 Rematch vs Menu Flow | «Сыграть ещё» сохраняет режим/сложность/сторону/счёт; «В меню» сбрасывает счёт | `handleRematch()`, `handleBackToMenu()`; UiTags `btn_rematch`, `btn_menu`; тесты rematch/back-to-menu; snapshots `11/12/13` | PASS |
| AC-07 Ergonomics & Accessibility | Кнопки >=48dp, haptic, scale 0.96f, TalkBack ячейки, LiveRegion | Все CTA `heightIn(min=48.dp)`, press scale 0.96f, `HapticFeedbackConstants.VIRTUAL_KEY`; ячейки `contentDescription="Ряд…, колонка…, …"`; `status_text` имеет `liveRegion`, но `LiveRegionMode.Polite` вместо требуемого `Assertive` | **PASS with MINOR** |

## 5. Дефекты

| ID | Severity | Status | Описание | Рекомендация |
| :--- | :--- | :--- | :--- | :--- |
| QA-F03-01 | MINOR | Open (не блокирует) | `TicTacToeScreen.kt:365` устанавливает `liveRegion = LiveRegionMode.Polite`, тогда как SPEC AC-07/3.2 требует `Politeness.Assertive` для немедленного озвучивания хода/победы. Зафиксировано ранее Бондаревым. | Петровичу заменить на `LiveRegionMode.Assertive` в рамках следующего UI-полиша; Кузьмич после фикса перепроверит TalkBack/liveRegion. |

Blocker/Critical/Major дефектов не выявлено. Отказа не требуется.

## 6. Скриншоты / артефакты

`docs/screens` (14 PNG, имена/размеры проверены bash, без чтения изображений):

| Файл | Bytes |
| :--- | ---: |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_01_idle.png` | 17839 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_02_playing_moves.png` | 30011 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_03_game_over_win.png` | 34925 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_04_game_over_draw.png` | 37860 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_05_new_game_reset.png` | 17839 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_06_pve_difficulty_selection.png` | 26661 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_06b_pve_side_selection.png` | 27446 |
| `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_07_pve_bot_move.png` | 32556 |
| `com.example.game.ui_ScreenSnapshotsTest_captureBoardLockedDuringBotThinking_08_board_locked_bot_thinking.png` | 32536 |
| `com.example.game.ui_ScreenSnapshotsTest_captureFeat03ScoreboardRematchAndSideSelection_09_pve_side_o_bot_thinking_first_move.png` | 31137 |
| `com.example.game.ui_ScreenSnapshotsTest_captureFeat03ScoreboardRematchAndSideSelection_10_pve_side_o_bot_made_first_x_move.png` | 31212 |
| `com.example.game.ui_ScreenSnapshotsTest_captureFeat03ScoreboardRematchAndSideSelection_11_game_over_scoreboard_rematch_menu.png` | 34925 |
| `com.example.game.ui_ScreenSnapshotsTest_captureFeat03ScoreboardRematchAndSideSelection_12_rematch_score_kept.png` | 26446 |
| `com.example.game.ui_ScreenSnapshotsTest_captureFeat03ScoreboardRematchAndSideSelection_13_back_to_menu_score_reset.png` | 17839 |

`app/src/test/snapshots/images` содержит те же 14 PNG (имена совпадают). `updateDocsScreens` не запускался повторно: актуальные скриншоты уже присутствуют.

## 7. Вердикт

**APPROVED (READY_FOR_VISUAL_REVIEW)**

Блокирующих багов в `src/main` не найдено. Unit-тесты зелёные (33/0/0/0), `compileDebugAndroidTestKotlin` зелёный. Единственный дефект — MINOR LiveRegion Polite вместо Assertive (AC-07) — не блокирует визуальный UX-аудит, но должен быть исправлен до финального релиза. Следующий шаг: Семёныч проводит визуальный аудит `docs/screens`.
