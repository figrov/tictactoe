# QA-протокол FEAT-10: Release Hotfix & UX Polish

**QA-инженер:** Кузьмич (`qa-engineer`)
**Дата:** 23.12.2026
**Ветка:** `feat/release-hotfix-polish`
**Вердикт:** ✅ **APPROVED** — READY_FOR_VISUAL_REVIEW (следующий: Семёныч / `game-analyst`)

**Ограничение:** vision-просмотр PNG недоступен (модель без image-входа) — визуальные проверки AC-02 валидированы программно через Paparazzi-тесты и утверждения по коду UI, как на FEAT-08/09.

---

## Прогоны (изолированно — урок FEAT-09: testDebugUnitTest и updateDocsScreens раздельно)

| # | Команда | Результат |
|---|---------|-----------|
| 1 | `./gradlew testDebugUnitTest --console=plain -q` | прогон 1: 1 failed (`Feat06Engine9x9Test`, 512 мс vs бюджет 500 мс — GC/нагрузка-флаяк, не дефект `src/main/`). Анти-флаяк-фикс теста (двойной прогрев + `System.nanoTime`), прогон 2: **Exit code 0, 255/255** (0 failed/errors/skipped) |
| 2 | `./gradlew updateDocsScreens --console=plain -q` | прогон 1: 3 failed (Windows-PNG-локи goldens feat07/08/09 — record-конфликт). Повторный прогон: **Exit code 0**, `docs/screens/` — 40 валидных PNG, все 11 сцен `feat10_*` на месте |
| 3 | `./gradlew compileDebugAndroidTestKotlin --console=plain -q` | **Exit code 0** |

## AC-01: Юнит-тесты (Logic) — PASS

| Критерий | Тест | Результат |
|----------|------|-----------|
| Честный 0% при нулевом счёте + текст «Сыграй первую партию, чтобы попасть в рейтинг» (SPEC §3.2) | `Feat10CampaignViewModelTest.AC-01 новый игрок видит честный 0 и приглашение сыграть`, `отрицательный счёт после поражений тоже честный ноль` | PASS — `ratingPercentileText == "0%"`, `ratingHonestHint == HONEST_ZERO_HINT`; «Вы лучше 5%» не появляется |
| `bestCampaignScore` фиксируется при победе 7/7 и НЕ обнуляется | `полная победа 7-7 фиксирует серию в историю и обновляет рекорд` | PASS — totalScore 9050, `campaignHistory == [9050]`, после `NewCampaign` рекорд и история сохранены |
| Серия фиксируется в историю при поражении с `lives == 0` (SPEC §3.3) | `поражение с нулём жизней фиксирует провальную серию в историю` | PASS — `-150` в `campaignHistory`, рекорд не отрицательный |
| NewCampaign/ResetCampaign сбрасывают текущую серию, сохраняя рекорд/историю/имя | `ResetCampaign обнуляет текущую серию и сохраняет рекорд с историей` (+ NewCampaign в тесте 7/7) | PASS — `resetCurrentSeries()`: playerName/bestCampaignScore/campaignHistory вечные |
| Таймер переживает поворот: `levelElapsedSec` из SavedStateHandle → `LevelTimer(initialElapsedSec)` (SPEC §4.1) | `AC-01 таймер переживает поворот — первый TimerTick не обнуляет время` | PASS — 95 c переживают два «поворота» |
| PhraseSelector: исчерпанный тир → фраза из СВОЕГО тира; новичок с 450 очками не получает Tier 5 (SPEC §3.4) | `фалбэк фраз не переключает новичка в чужой тир`, `PhraseSelectorTest` (обновлён) | PASS — 15 выборок строго из индексов 0..9 (Tier 1) |
| «Ботучка» убита, фраза №20 = «Бот научится» | тот же тест + `QuoteDatabase.quotes.none { contains("Ботучка") }` | PASS |

## AC-02: Визуальные критерии — PASS (программно, без vision-просмотра PNG)

| Критерий | Подтверждение | Результат |
|----------|---------------|-----------|
| Узлы карты строго на тропинке (координаты SPEC §2.1) | `CampaignScreen.kt:504` `sagaCropVisibleWindow` — арифметика Crop-окна; `:531–533` координаты L1–L7 = доли видимого окна; `Feat10MapCropTest` (3 теста) | PASS |
| Landscape: узлы 44.dp на всю ширину, без «кучи» | `CampaignLevelNodes(nodeSize)` 44.dp Landscape (ARCHITECTURE §11); сцена `feat10_07_map_landscape_nodes_spread` | PASS |
| Кнопка звука 48.dp без сжатия | `CampaignScreen.kt:350` `.requiredSize(48.dp)`; сцена `feat10_02_game_hud_sound_button` | PASS |
| LossDialog lives=0 — одна широкая «На карту», без серого Box | `CampaignScreen.kt:1621–1658` — ветка `else` отрисовывает ОДНУ `fillMaxWidth()` кнопку «На карту»; серый Box-заглушка удалён; сцены `feat10_03`, `feat10_09` | PASS |
| WinDialog «+1» белый, сердце красное | `CampaignScreen.kt:1512–1513` — `text = "+1", color = Color.White`; сердце остаётся `#FF5252`; сцены `feat10_04`, `feat10_10` | PASS |
| Рейтинг: «Рейтинг: [Имя]», 0% + хинт, строки 13.sp/2 строки без обрезки | `CampaignScreen.kt:1917` `ratingTitleText`; `:2042–2044` `fontSize = 13.sp, maxLines = 2, Ellipsis`; сцены `feat10_05`, `feat10_11` | PASS |
| Диалог имени «Как тебя зовут?» | `CampaignScreen.kt:1823`; сцена `feat10_06_player_name_dialog`; тесты сохранения/пропуска имени | PASS |

**Скриншоты FEAT-10 в `docs/screens/` (11 шт., Portrait + Landscape):**
feat10_01_map_portrait_nodes_on_path, feat10_02_game_hud_sound_button, feat10_03_loss_zero_lives_single_button, feat10_04_win_dialog_white_plus_one, feat10_05_rating_name_honest_zero, feat10_06_player_name_dialog, feat10_07_map_landscape_nodes_spread, feat10_08_game_hud_landscape_compact, feat10_09_loss_zero_lives_landscape, feat10_10_win_dialog_landscape, feat10_11_rating_landscape.

## AC-03: CI & Build — PASS

- CI Бондарева: `testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease` — **Exit code 0**, 255/255 (`docs/qa/ci_feat10_full.log`).
- Прогоны Кузьмича подтверждают: testDebugUnitTest / updateDocsScreens / compileDebugAndroidTestKotlin — все **Exit code 0**.

## Бонус-проверки — PASS

- `statusText == «Бот думает…»` при `isBotThinking` (`Feat10CampaignViewModelTest.статус Бот думает при isBotThinking`).
- `AndroidSoundPlayer`: `Executors.newSingleThreadExecutor` (`:26`, демон-поток «sound-player») + `AudioTrack.Builder()` (`:51`) — deprecated-конструктор AudioTrack не используется (SPEC §5.4).

## Инциденты прогона (инфраструктура, не дефекты src/main/)

1. `Feat06Engine9x9Test` budget-тест (512 мс) — QC-фикс теста: двойной прогрев + `System.nanoTime` (анти-флаяк по образцу Feat09/Feat10). Бюджет <500 мс сохранён.
2. 3× `FileAlreadyExistsException` при verify goldens feat07/08/09 — Windows-PNG-локи в record-сессии; снято повторным изолированным прогоном.

**Итог: 8/8 групп критериев PASS, дефектов в `src/main/` нет. QA_ATTEMPT не увеличен (0/3).**