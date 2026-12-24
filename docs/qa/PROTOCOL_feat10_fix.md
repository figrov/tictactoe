# QA-протокол FEAT-10-FIX: Финальные правки перед релизом

**QA-инженер:** Кузьмич (`qa-engineer`)
**Дата:** 24.12.2026
**Ветка:** `feat/release-hotfix-polish`
**Вердикт:** ✅ **APPROVED** — READY_FOR_VISUAL_REVIEW (следующий: Семёныч / `game-analyst`)

**Область:** SPEC §8 (AC-FIX-01..AC-FIX-04). Новых интерактивных контролов патч не вводит (§8.7) — фокус QA: изолированный регресс затронутых сьютов, свежесть скриншотов, компиляция androidTest. Пакеты сьютов уточнены по файлам `app/src/test/`.

---

## 1. Изолированные прогоны (каждый сьют — своей командой, требование руководства)

| # | Команда | Сьют | Результат |
|---|---------|------|-----------|
| 1 | `./gradlew testDebugUnitTest --tests "com.example.game.ui.Feat10MapCropTest" --console=plain -q` | Feat10MapCropTest | **EXIT=0, 4/4** — offsets Portrait/Landscape, квадратный контейнер (линейность долей), регресс осей неквадратного контейнера (X: 0.5→540 при 1080×2400, края 0/1 симметричны) |
| 2 | `./gradlew testDebugUnitTest --tests "com.example.game.presentation.Feat10CampaignViewModelTest" --console=plain -q` | Feat10CampaignViewModelTest | **EXIT=0, 11/11** — честный 0% + хинт, диалог имени/пропуск/персистентность, поворот имени+рекорда+истории, серия 7/7 = 9050, провал −150 в историю, таймер после поворота, ResetCampaign, «Бот думает…», фразы своего тира |
| 3 | `./gradlew testDebugUnitTest --tests "com.example.game.presentation.Feat08CampaignViewModelTest" --console=plain -q` | Feat08CampaignViewModelTest | **EXIT=0, 9/9** — регресс FEAT-08 (новая формула, NewCampaign сбрасывает серию) |
| 4 | `./gradlew testDebugUnitTest --tests "com.example.game.presentation.Feat09CampaignViewModelTest" --console=plain -q` | Feat09CampaignViewModelTest | **EXIT=0, 6/6** — регресс FEAT-09 (ToggleSound, losses×2=−300, best-per-level) |
| 5 | `./gradlew testDebugUnitTest --tests "com.example.game.domain.engine.Feat10BotEngineTest" --console=plain -q` | Feat10BotEngineTest | **EXIT=0, 3/3**, время сьюта 0.482 c — бюджет <300 мс на ход соблюдён |
| 6 | `./gradlew testDebugUnitTest --tests "com.example.game.domain.PhraseSelectorTest" --console=plain -q` | PhraseSelectorTest (доп. регресс по AC-FIX-02) | **EXIT=0, 8/8** — тиры, анти-повтор, фолбэк своего тира |

**Итого: 41 тест, 0 failed / 0 errors / 0 skipped.**

## 2. Инцидент Windows-PNG-локов и разрешение (плейбук SPEC §8.5)

- **Прогон 1** `updateDocsScreens compileDebugAndroidTestKotlin`: 256 тестов, 1 failed — `FileAlreadyExistsException` при перезаписи goldena `feat07_02_portrait_9x9.png` (лок Windows, не дефект `src/main/`).
- **Прогон 2** (после удаления одного goldena и стопа демонов): лок сместился на другой golden — `feat09_06_rating_screen_llm_quote.png`. Выжигание точечно не сработало.
- **Разрешение по §8.5** («удалить каталог goldens и перезапустить прогон изолированно — урок инцидентов FEAT-10»): остановлены Gradle-демоны, добиты зомби-Kotlin/Gradle-процессы от сессий 19:28 (CPU=0 — причина зависания комбинированного прогона), удалён весь каталог `app/src/test/snapshots/images` (48 goldens под git-трекингом, восстановимы), комбинированная команда перезапущена с редиректом вывода в лог-файл.
- **Итог:** **EXIT=0**, пустой лог (успех с `-q`). Record-сессия перезаписала goldens **побайтово идентично**: задача копирования `updateDocsScreens` осталась UP-TO-DATE (хеш входного каталога не изменился) — рендер текущего кода == goldens == содержимое `docs/screens/`.

## 3. Evidence полного прогона (record-режим, комбинированная команда)

- JUnit-XML: 35 сьютов — **256/256, failed=0, errors=0, skipped=0**.
- `compileDebugAndroidTestKotlin` — **EXIT=0**.
- Точечный аудит фиксов: `KEY_NAME_PROMPTED` объявлена (CampaignViewModel.kt:1148) и читается явно `savedStateHandle.get<Boolean>(KEY_NAME_PROMPTED) != true` (:647–648); «Ботучка» — **0 вхождений** в `src/main`; `sagaCropImageToScreen(..., horizontal: Boolean)` — ось явным флагом, мёртвый код BotEngine (`vanishingIndexFor`/`excludeIndex`) вычищен.

## 4. Скриншоты `docs/screens/` (свежие, материал для визуального ревью Семёныча)

40 PNG (feat06–feat10), zero-byte — 0; регрессионные скриншоты `RegressionSnapshotsTest` в `docs/screens/` не попадают (фильтр `feat06_..feat10_` в `app/build.gradle.kts` настроен). **11 сцен `feat10_*`** (пересняты в рамках FEAT-10-FIX, детерминизм подтверждён п.2):

1. `feat10_01_map_portrait_nodes_on_path` — карта Portrait, узлы на тропинке
2. `feat10_02_game_hud_sound_button` — HUD, кнопка звука 48.dp
3. `feat10_03_loss_zero_lives_single_button` — LossDialog lives=0, одна «На карту»
4. `feat10_04_win_dialog_white_plus_one` — WinDialog «+1» белый
5. `feat10_05_rating_name_honest_zero` — рейтинг «Рейтинг: [Имя]», честный 0% + хинт
6. `feat10_06_player_name_dialog` — диалог «Как тебя зовут?»
7. `feat10_07_map_landscape_nodes_spread` — карта Landscape, узлы 44.dp без «кучи»
8. `feat10_08_game_hud_landscape_compact` — компактный HUD Landscape
9. `feat10_09_loss_zero_lives_landscape` — LossDialog Landscape
10. `feat10_10_win_dialog_landscape` — WinDialog Landscape
11. `feat10_11_rating_landscape` — рейтинг Landscape

## 5. Геометрия и UI-стандарты (AC-FIX-03)

Новых интерактивных контролов патч не вводит (§8.7). Геометрические стандарты FEAT-10 (touch-зоны ≥48.dp: `requiredSize(48.dp)` кнопки звука; LossDialog lives=0 — одна широкая кнопка без серого Box; модалки центрированы `Alignment.Center` с блокирующим scrim; рейтинг 13.sp/2 строки без обрезки; системные отступы Portrait/Landscape) задокументированы в `docs/qa/PROTOCOL_feat10_hotfix_polish.md` (8/8 групп PASS) и закреплены сценами `feat10_02..feat10_11` в обеих ориентациях, а арифметика привязки узлов карты — `Feat10MapCropTest` (4 теста, включая неквадратный контейнер 1080×2400: X 0.5→540, симметрия краёв 0/1).

---

**Итог: 0 дефектов в `src/main/`, 41/41 изолированных тестов и 256/256 полного прогона зелёные, скриншоты свежие и детерминированные. QA_ATTEMPT не увеличен (0/3). Статус: `READY_FOR_VISUAL_REVIEW` (следующий: Семёныч).**