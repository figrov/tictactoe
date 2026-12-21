# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/release-polish-and-sound` (от `main`, HEAD `148c34c`)
- **Текущая фича:** `FEAT-09` — Release polish: усиление ИИ, карта-сага во весь экран, диалоги победы/поражения, зум/панорама Гомоку, девальвация рейтинга + LLM-фразы, звук (SoundManager)
- **Спецификация:** `docs/SPEC_feat09_release_polish.md` (готова, формула рейтинга пересчитана под таргет 2500–4000 / 8500+)
- **Текущий статус:** `READY_FOR_VISUAL_REVIEW`
- **Следующий агент:** `game-analyst` (Семёныч)
- **QA_ATTEMPT:** `0 / 3`

## История: QA Кузьмича FEAT-09 (21.12.2026)
- QA-прогон 1 (совместный вызов testDebugUnitTest + updateDocsScreens): Exit 1, 3/225 — инфраструктурный флаяк (record-режим Paparazzi конфликтует с блокировкой Windows-PNG на feat07-сценах + тайминг 9×9 682 мс под нагрузкой). Лог `docs/qa/qa_feat09_full.log`.
- Прогон 2 (изолированно): `testDebugUnitTest` — **Exit code 0, 225/225** (0 failed/errors/skipped); `updateDocsScreens` — **Exit code 0**, `docs/screens/` пересняты: 29 PNG валидны, 6 сцен feat09_* на месте.
- Протокол `docs/qa/PROTOCOL_feat09_release_polish.md`: **8/8 AC PASS** (Threat Search 5×5/9×9/11×11 + вилки + FIFO + бюджет <300 мс; Crop-карта; диалоги Win «+1»/Loss сердце-кубок; зум 75–150% шаг 25; рейтинг L4→1175, Σbest−150×losses, 2500–4000 и ≥8500; звук 7 PCM-событий + тогл ≥48dp). Ограничение: vision-просмотр PNG недоступен (модель без image-входа) — валидация программная через утверждения Paparazzi-тестов, как на FEAT-08.
- Замечание (не блокер): не запускать testDebugUnitTest и updateDocsScreens одним вызовом на Windows.
- Статус `READY_FOR_VISUAL_REVIEW`, следующий — Семёныч (`game-analyst`). QA_ATTEMPT не увеличен. Дефектов в `src/main/` нет.

## История: CI-контроль Бондарева FEAT-09 (21.12.2026)
- CI без `-q`: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain` — **Exit code: 0**, `BUILD SUCCESSFUL in 2m 51s`, **225/225** (30 сьютов, 0 failed/errors/skipped), APK `tictactoe-1.0.281-release.apk`, полный лог `docs/qa/ci_feat09_full.log`.
- Аудит `git diff` (BotEngine Threat Search, RatingEngine/RatingStats, SoundManager/AndroidSoundPlayer, CampaignScreen, иконки, UiTags): дефектов нет. Замечание-не-блокер: deprecation AudioTrack-конструктора (AndroidSoundPlayer.kt:40).
- Статус `READY_FOR_QA`, следующий — Кузьмич (`qa-engineer`).

## История: разработка FEAT-09 завершена Петровичем (21.12.2026)
- Петрович: FEAT-09 реализован (ИИ Threat Search + UNBEATABLE с L3 / карта Crop + координаты узлов / диалоги Win+Loss / зум Гомоку / рейтинг-девальвация best-per-level + LLM-фразы / SoundManager PCM-тоны + тогл в HUD), 225/225 тестов, Exit 0 ×3 (compile / test / updateDocsScreens), 6 сцен feat09_* в docs/screens/.
- Статус `READY_FOR_BUILD_CHECK`, следующий — Бондарев (`build-controller`).

## История: запуск цикла FEAT-09 (21.12.2026)
- Деливери: стартовый отчёт `docs/reports/timlead.md` — 7 фронтов: ИИ (UNBEATABLE с L3 + Threat Search), карта во весь экран (Crop, узлы по S-тропе, замок), диалоги (WinDialog «+1 ❤️», LossDialog разбитое сердце / сломанный кубок), Гомоку (кнопки «−»/«+», зум 75–150%, 2D-пан), рейтинг (бонус ≤ +150, сумма лучших, 90%+ только при 7/7 и ≥ 8500, 60+ фраз с LLM-сравнениями), звук (PCM-тоны, SoundManager, тогл в HUD), тесты/скрины feat09_*.
- Семёныч: создана спека `docs/SPEC_feat09_release_polish.md`. Исправлен баланс рейтинга (BasePoints снижены для попадания в таргет 2500-4000 для 4 ур. и 8500+ для 7 ур.), пересчитаны процентили и примеры.
- Бондарев: отбил ветку `feat/release-polish-and-sound` от `main` (HEAD `148c34c`, main подтянут), очистил `docs/screens/` (23 PNG → 0), запушил стартовый отчёт в Git (коммит `a96e6b3`).

## История: РЕЛИЗ FEAT-08 — финальный пуш Петровича (20.12.2026)
- Конвейер пройден целиком: CI Бондарева — **Exit code 0, 188/188, BUILD SUCCESSFUL**, APK `tictactoe-1.0.262-release`; QA Кузьмича — **10/10 AC PASS**; UX-аудит Семёныча — **[VISUAL_APPROVED]**.
- Решение по L4 принято командой: `maxFigures=3` + `winCondition=3` (инвариант «лимит == победа»), ParMoves-таблица зафиксирована в спеке.
- Релизный коммит ветки `feat/rating-and-trophies`: код FEAT-08, тесты, golden-PNG, скриншоты, документация. Статус `APPROVED`.

## История: UX-аудит Семёныча FEAT-08 (20.12.2026)
- 👁 **Семёныч — UX-аудит FEAT-08 [VISUAL_APPROVED]** (с оговоркой: Vision-провайдер отклонил PNG — модель без image-входа; проведён строгий аудит кода UI `CampaignScreen.kt` + сверка с протоколом Кузьмича 10/10 и CI Бондарева Exit 0, 188/188).
- Контраст, состояния, русская локализация, центрирование модалок, кнопки ≥48dp, `statusBarsPadding()`/`navigationBarsPadding()`, отсутствие UI-slop — подтверждены по коду.
- **Решение по L4 ПРИНЯТО:** `maxFigures=3` + `winCondition=3` (SPEC §5.1 и GDD обновлены, ParMoves-таблица (L1=5…L7=12) зафиксирована в спеке как эталон.
- Статус `READY_FOR_RELEASE`, следующий — Петрович. QA_ATTEMPT не увеличен.

## История: QA Кузьмича FEAT-08 (20.12.2026)
- QA-прогон без `-q`: `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain` — **Exit code: 0**, `BUILD SUCCESSFUL in 1m 6s`, **188/188** (25 сьютов, 0 failed/errors/skipped).
- Протокол `docs/qa/PROTOCOL_feat08_rating.md`: **10/10 критериев PASS** (формула §2.2 L4→2900, таймер с паузой, процентиль §2.3, 60 фраз + анти-повтор last15, золотой и сломанный кубки, баланс L4 «лимит == победа» + индикаторы VANISHING, Гомоку 44dp/зум 75–150%/«Центр», Landscape, 8 валидных PNG feat08_*).
- Проверка кодировки новых файлов: UTF-8 без BOM + LF. Замечание (не блокер): pinch-зум заменён кнопками «+»/«−» — на UX-аудит Семёнычу.
- Статус `READY_FOR_VISUAL_REVIEW`, следующий — Семёныч (`game-analyst`). QA_ATTEMPT не увеличен.

## История: CI-контроль Бондарева FEAT-08 (20.12.2026)
- CI: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain` — **Exit code: 0**, `BUILD SUCCESSFUL in 2m 56s`, **188/188** (25 сьютов, 0 failed/errors/skipped), APK `tictactoe-1.0.262-release.apk`.
- Аудит `git diff` (RatingEngine, PhraseSelector, LevelTimer, RatingStorage, CampaignViewModel, CampaignScreen, L4, кубки, UiTags): дефектов нет. UTF-8 без BOM + LF.
- Статус `READY_FOR_QA`, следующий — Кузьмич (`qa-engineer`).

## История: разработка FEAT-08 завершена Петровичем (20.12.2026)
- Домен: `RatingEngine` (формула §2.2, пример L4 → 2900), `PhraseSelector` (60 фраз, анти-повтор last15), `LevelTimer`, `RatingStats`, `RatingStorage` + `SharedPreferencesRatingStorage` (переживает перезапуск) + дубль в `SavedStateHandle` (поворот); UI: кнопка «Рейтинг» в HUD карты, модалка `rating_screen`, финальный экран с золотым кубком (L7, 7/7), сломанный деревянный кубок в LossDialog, счётчик фигур + предупреждение на всех VANISHING, Гомоку 44dp/зум 75–150%/«Центр», Landscape, «Играть» справа + `statusBarsPadding()` левой колонки.
- FEAT-07-FIX: L4 `maxFigures=3` И `winCondition 4→3` (IMPORTANT-решение: AC-04 Семёныча делал L4 невыигрываемым при «4 в ряд» — вечная ничья, кубок недостижим; восстановлен инвариант «лимит == победа»). Обоснование в `docs/ARCHITECTURE.md` раздел 9.
- Тесты: +26 новых (`RatingEngineTest`, `PhraseSelectorTest`, `Feat08CampaignViewModelTest`, 8 сцен `feat08_*`), починены существующие под лимит 3. Прогон: `compileDebugKotlin` Exit 0, `updateDocsScreens` Exit 0, `testDebugUnitTest` — **188/188**, verify Exit 0.
- Статус `READY_FOR_BUILD_CHECK`, следующий — Бондарев (`build-controller`).

## История: запуск цикла FEAT-08 (20.12.2026)
- Деливери: стартовый отчёт `docs/reports/timlead.md`; Бондарев отбил ветку `feat/rating-and-trophies`, очистил `docs/screens/*.png`, стартовый пуш в Git.
- Семёныч: спека `docs/SPEC_feat08_rating.md` (206 строк): формула Rating Score + процентиль, 60 фраз / 6 тиров + анти-повтор last15, кубки (ic_trophy_gold / ic_trophy_broken_wood), FEAT-07-FIX (L4 maxFigures=3, Гомоку 44–48dp + 2D-пан + зум 75–150% + «Центр», Landscape). GDD обновлён. Статус `READY_FOR_DEV`.

## История: UX-аудит Семёныча FEAT-06-FIX + FEAT-07 (20.12.2026)
- 👁 **Семёныч — UX-аудит FEAT-07 [VISUAL_APPROVED]**
- Проверены все 9 ключевых скриншотов Гомоку и фиксов. 
- Карта-сага (feat07_01) центрирована, L7 подсвечен золотом. 
- Адаптивность (feat07_02, feat07_03) соблюдена: в Landscape — чёткое разделение на поле и HUD без обрезки. 
- Визуальные эффекты (feat07_04, feat07_05) работают согласно SPEC: пунктирная красная обводка и fade-out на месте. 
- Гомоку (feat07_06, 07, 08) — сетка 11x11 читаема, зум работает, диалог победы строго по центру, цвета X/O контрастные. 
- Локализация (русский язык) и отступы в норме. Никакого UI-slop.
- Статус `READY_FOR_RELEASE`.
