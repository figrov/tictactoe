# QA-ПРОТОКОЛ FEAT-14 «Rewarded Gift Box» — ОТКЛОНЕНО

**Автор:** Кузьмич (QA) · дата 2026-12-28 · ветка `feat/rewarded-gift-box` · QA_ATTEMPT: 1/3 · вердикт: **REJECTED** (возврат Петровичу).

## Итог прогонов

- `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q`: **Exit code 1**. 379 тестов, **1 failed** — репро-тест бага QA-14-01 (см. ниже). Остальные 378 — зелёные, включая дописанные Кузьмичом тесты.
- CI Бондарева (374/374) был зелёным, потому что брешь покрытия в его поставку не попала — см. раздел «Замечания к покрытию».

## БАГ QA-14-01 (БЛОКЕР): рассинхрон истории ходов и доски при FIFO-исчезновении пресета форы

- **Компонент:** `presentation/CampaignViewModel.kt`, `commitMove()` (строки ~806–816).
- **Симптом:** при срабатывании FIFO на VANISHING-уровне, где старейшей фигурой является **пресет форы** («Фора на старте», не входит в историю ходов), движок `CampaignEngine.evaluateVanishingBoard` верно удаляет пресет первым, но `commitMove` БЕЗУСЛОВНО делает `history.removeAt(0)` — удаляется первый РЕАЛЬНЫЙ ход, хотя его фигура осталась на доске.
- **Шаги воспроизведения (детерминированные):**
  1. Бафф «Фора на старте» активен; старт L2 (VANISHING_3X3, лимит фигур 3). Пресет X@4 (центр).
  2. Ходы игрока: `CellClicked(0)` → O@1; `CellClicked(5)` → O@2; `CellClicked(7)`.
  3. На доске: X@{0,5,7} (пресет 4 съеден FIFO — ВЕРНО). Факт: `xMoves = [5, 7]` — запись о ходе 0 ПОТЕРЯНА, хотя X@0 на доске есть. Ожидание: `xMoves = [0, 5, 7]` (история зеркалит фигурам на доске — инвариант FEAT-08).
- **Последствия (почему блокер, а не косметика):**
  1. **AC-GIFT-11 сломан:** `GiftRules.undoLastRound` реплейлит усечённую историю + пресет — восстановит НЕВЕРНУЮ доску (потеряет X@0 и ответный ход бота), VANISHING-safe Undo для партий с форой врёт.
  2. **BotEngine «doomed»-логика** (FEAT-13 T2.2) использует `history.first()` — укажет «обречённой» не ту клетку.
  3. **`vanishingOldestFigureIndex`** (подсветка старейшей фигуры в UI) покажет неверную клетку.
- **Репро-тест (оставлен красным в рабочем дереве, НЕ закоммичен по протокол пуша):** `app/src/test/java/io/github/figrov/tictactoe/presentation/Feat14CampaignViewModelTest.kt` → `head start preset is removed FIRST on VANISHING FIFO`. Падает на `assertEquals(listOf(0, 5, 7), s.xMoves)`.
- **Предлагаемое исправление (решение за Петровича):** в `commitMove` удалять из истории только запись, corresпондирующую удалённой фигуре: `if (history.isNotEmpty() && history.first() == result.removedFigureIndex) removeAt(0)`; иначе (исчез пресет/фигура вне истории) — историю не трогать, только `add(move)`. После фикса репро-тест должен позеленеть БЕЗ правок.

## Замечания к покрытию (дописаны Кузьмичом в рабочий树, не блокер, но в следующий коммит Петровича включить)

1. `Feat14AdPlayerTest` (SPEC §15.1) в поставке ОТСУТСТВОВАЛ — создан: симулятор гарантированно `REWARD_EARNED`, длительность ровно `AD_SIMULATED_DURATION_MS` (виртуальное время), детерминизм повторных просмотров. 3/3 зелёные.
2. AC-GIFT-06: инвариант рейтинга в тесте «all 10 prizes» НЕ проверял `bestCampaignScore`/`campaignHistory` (SPEC §2 запрещает трогать их явно) — расширено, зелёное.
3. AC-GIFT-12: сброс `hintCellIndex` (ход игрока / Undo / конец партии) не был покрыт — добавлен тест, зелёный.
4. Скриншоты: фильтр `updateDocsScreens` в `app/build.gradle.kts` тащил в `docs/screens/` кадры закрытых фич feat12_/feat13_ (16 PNG при жёстком лимите 5–7) — фильтр сужен до `feat14_` (правило Кузьмича: в `docs/screens/` только активная фича).

## Вердикт

**REJECTED.** QA_ATTEMPT: 0 → 1. Следующий агент: **Петрович** (android-dev) — исправить `commitMove`, прогнать `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q` до Exit code 0 (репро-тест QA-14-01 должен позеленеть), включить в коммит дописанные QA-тесты и фильтр скриншотов, обновить `docs/STATE.md` → `READY_FOR_BUILD_CHECK`.