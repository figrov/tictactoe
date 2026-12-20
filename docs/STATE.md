# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/rating-and-trophies` (отбита Бондаревым от `feat/saga-map-7-levels`)
- **Текущая фича:** `FEAT-08` — Сквозной рейтинг кампании, кубки (золотой/сломанный деревянный), таймер уровней, FEAT-07-FIX (баланс/масштаб)
- **Спецификация:** `docs/SPEC_feat08_rating.md` (готова)
- **Текущий статус:** `READY_FOR_QA`
- **Следующий агент:** `qa-engineer` (Кузьмич)
- **QA_ATTEMPT:** `0 / 3`

## История: CI-контроль Бондарева FEAT-08 (20.12.2026)
- CI: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain` — **Exit code: 0**, `BUILD SUCCESSFUL in 2m 56s`, **188/188** (25 сьютов, 0 failed/errors/skipped), APK `tictactoe-1.0.262-release.apk`.
- Аудит `git diff` (RatingEngine, PhraseSelector, LevelTimer, RatingStorage, CampaignViewModel, CampaignScreen, L4, кубки, UiTags): дефектов нет. UTF-8 без BOM + LF.
- Статус `READY_FOR_QA`, следующий — Кузьмич (`qa-engineer`).

## История: разработка FEAT-08 завершена Петровичем (20.12.2026)
- Домен: `RatingEngine` (формула §2.2, пример L4 → 2900), `PhraseSelector` (60 фраз, анти-повтор last15), `LevelTimer`, `RatingStats`, `RatingStorage` + `SharedPreferencesRatingStorage` (переживает перезапуск) + дубль в `SavedStateHandle` (поворот).
- UI: кнопка «Рейтинг» в HUD карты, модалка `rating_screen`, финальный экран с золотым кубком (L7, 7/7), сломанный деревянный кубок в LossDialog, счётчик фигур + предупреждение на всех VANISHING, зум Гомоку 75–150% + «Центр» к последнему ходу, Landscape: «Играть» справа + `statusBarsPadding()` левой колонки.
- FEAT-07-FIX: L4 `maxFigures=3` И `winCondition 4→3` (IMPORTANT-решение: AC-04 Семёныча делал L4 невыигрываемым при «4 в ряд» — вечная ничья, кубок недостижим; восстановлен инвариант «лимит == победа»). Обоснование в `docs/ARCHITECTURE.md` раздел 9.
- Тесты: +26 новых (`RatingEngineTest`, `PhraseSelectorTest`, `Feat08CampaignViewModelTest`, 8 сцен `feat08_*`), починены существующие под лимит 3. Прогон: `compileDebugKotlin` Exit 0, `updateDocsScreens` Exit 0, `testDebugUnitTest` — **188/188**, verify Exit 0.
- Статус `READY_FOR_BUILD_CHECK`, следующий — Бондарев (`build-controller`).

## История: запуск цикла FEAT-08 (20.12.2026)
- Деливери: стартовый отчёт `docs/reports/timlead.md`; Бондарев отбил ветку `feat/rating-and-trophies`, очистил `docs/screens/*.png`, стартовый пуш в Git.
- Семёныч: спека `docs/SPEC_feat08_rating.md` (206 строк): формула Rating Score + процентиль, 60 фраз / 6 тиров + анти-повтор last15, кубки (ic_trophy_gold / ic_trophy_broken_wood), FEAT-07-FIX (L4 maxFigures=3, Гомоку 44–48dp + 2D-пан + зум 75–150% + «Центр», Landscape). GDD обновлён. Статус `READY_FOR_DEV`.

## История: FEAT-06-FIX + FEAT-07 завершена — `APPROVED` (20.12.2026)
- FEAT-06-FIX + FEAT-07 завершена — `APPROVED` (20.12.2026): CI Exit 0, 154/154, UX [VISUAL_APPROVED], 15 PNG, финальный релизный пуш Петровича.

## История: QA Кузьмича FEAT-06-FIX + FEAT-07 (20.12.2026)
- QA-прогон: `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q` — **Exit code: 0**, **154/154**. `docs/screens/` — 15 PNG, все сцены SPEC §6 на месте.
- Протокол `docs/qa/PROTOCOL_feat07_gomoku.md`: **11/11 AC PASS**.
- Статус `READY_FOR_VISUAL_REVIEW`, следующий — Семёныч (`game-analyst`).

## История: CI-контроль Бондарева FEAT-06-FIX + FEAT-07 (20.12.2026)
- CI: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain` — **Exit code: 0**, `BUILD SUCCESSFUL`.
- Статус `READY_FOR_QA`, следующий — Кузьмич (`qa-engineer`).

## История: разработка FEAT-06-FIX + FEAT-07 завершена Петровичем (20.12.2026)
- FEAT-06-FIX: адаптивность, Landscape, карта-сага, пульсация, вспышка.
- FEAT-07: Гомоку, расширение 11x11, зум/панорама, BotEngine, прогрессия, testTag.
- Статус `READY_FOR_BUILD_CHECK`.

## История: UX-аудит Семёныча FEAT-06-FIX + FEAT-07 (20.12.2026)
- 👁 **Семёныч — UX-аудит FEAT-07 [VISUAL_APPROVED]**
- Проверены все 9 ключевых скриншотов Гомоку и фиксов. 
- Карта-сага (feat07_01) центрирована, L7 подсвечен золотом. 
- Адаптивность (feat07_02, feat07_03) соблюдена: в Landscape — чёткое разделение на поле и HUD без обрезки. 
- Визуальные эффекты (feat07_04, feat07_05) работают согласно SPEC: пунктирная красная обводка и fade-out на месте. 
- Гомоку (feat07_06, 07, 08) — сетка 11x11 читаема, зум работает, диалог победы строго по центру, цвета X/O контрастные. 
- Локализация (русский язык) и отступы в норме. Никакого UI-slop.
- Статус `READY_FOR_RELEASE`.
