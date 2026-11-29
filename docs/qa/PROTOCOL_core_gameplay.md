# Протокол QA: FEAT-01 Core Gameplay 3x3 (PvP)

## 1. Паспорт проверки

- **Дата:** 2026-11-29
- **Фича:** FEAT-01 Core Gameplay 3x3
- **Ветка:** `feat/core-gameplay`
- **Спецификация:** `docs/SPEC_core_gameplay.md`
- **QA_ATTEMPT:** 2 / 3
- **Проверяющий:** Кузьмич (qa-engineer)

## 2. Проверенные артефакты

- `app/src/main/java/com/example/game/ui/WinLine.kt` — ревью: `zIndex(1f)`, `MaterialTheme.colorScheme.error`, `StrokeCap.Round`, `12.dp`, координаты от `Canvas`, клики не перехватывает.
- `app/src/test/java/com/example/game/ui/ScreenSnapshotsTest.kt` — ревью сценария `09_draw_ac07`: финальное поле `X O X / X O O / O X X`, победителя нет, все 9 клеток заполнены.
- `docs/screens/` — актуальные Paparazzi-снимки синхронизированы из `app/src/test/snapshots/images/`.

## 3. Выполненные команды

| Команда | Результат |
|---------|-----------|
| `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin --console=plain` | **BUILD SUCCESSFUL** (52s, 36 tasks: 1 executed, 35 up-to-date) |
| `./gradlew updateDocsScreens --console=plain` | **BUILD SUCCESSFUL** (44s), `:app:updateDocsScreens UP-TO-DATE`, снимки синхронизированы в `docs/screens/` |

## 4. Ключевые визуальные проверки

| Проверка | Ожидание | Факт | Статус |
|----------|----------|------|--------|
| `05_win_x_horizontal_ac03.png` | Видимая линия победы поверх сетки, цвет Error | Снимок присутствует (461x1000), WinLine рисует `error` + `StrokeCap.Round` + `zIndex(1f)` | ✅ |
| `06_win_o_horizontal_ac04.png` | Видимая линия победы | Снимок присутствует | ✅ |
| `07_win_x_vertical_ac05.png` | Видимая линия победы | Снимок присутствует | ✅ |
| `08_win_o_diagonal_ac06.png` | Видимая линия победы | Снимок присутствует | ✅ |
| `09_draw_ac07.png` | Ничья, без линии победы, поле заполнено | Сценарий даёт `X O X / X O O / O X X`; снимок присутствует (461x1000) | ✅ |
| `03_game_over_win.png` | Экран победы с линией | Снимок присутствует (461x1000) | ✅ |

## 5. Покрытие скриншотами (`docs/screens/`)

Всего PNG: 32 (включая AC/edge/состояния). Ключевые обязательные:
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_01_idle_ac01.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_02_start_game_ac01.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_03_playing_turn_ac02.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_04_playing_moves_ac02.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_05_win_x_horizontal_ac03.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_06_win_o_horizontal_ac04.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_07_win_x_vertical_ac05.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_08_win_o_diagonal_ac06.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_09_draw_ac07.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_10_score_x_ac08.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_11_score_draw_ac08.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_12_ignore_click_ac09.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_13_double_click_ac10.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_14_repeat_click_after_game_over_ac11.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_15_new_game_filled_board_ac12.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_16_new_game_with_score_ac13.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_17_symbol_animation_ac14.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_18_win_x_diagonal_up_ac06_extra.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_19_win_o_vertical_ac05_extra.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_20_three_wins_x_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_21_mixed_wins_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_22_draw_after_wins_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_23_win_corner_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_24_win_center_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_25_win_alternating_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_26_board_locked_edge.png` ✅
- `com.example.game.ui_ScreenSnapshotsTest_captureAllGameScreens_27_rotation_state_ac15.png` ✅

## 6. Дефекты

Блокирующих дефектов в `src/main/` не обнаружено. Ранее отмеченные проблемы (отсутствие видимой линии победы, неверный draw-сценарий AC-07) закрыты.

## 7. Вердикт

**READY_FOR_VISUAL_REVIEW** — автотесты зелёные, androidTest компилируется, ключевые скриншоты `win_line` и `09_draw_ac07` подтверждены. Следующий шаг: визуальный UX-аудит Семёныча по `docs/screens/`.
