# QA-ПРОТОКОЛ FEAT-14 «Rewarded Gift Box» — РАУНД 2 — ОТКЛОНЕНО

**Автор:** Кузьмич (QA) · дата 2026-12-28 · ветка `feat/rewarded-gift-box` · QA_ATTEMPT: 3/3 · вердикт: **REJECTED** (ESCALATED_TO_USER).

## Итог раунда 1: QA-14-01 — ЗАКРЫТ (фикс провалидирован)

Фикс Петровича (`commitMove`: запись истории удаляется только при `removed != null && history.isNotEmpty() && history.first() == removed`) проверен точечно по патчу (`CampaignViewModel.kt` ~806–826) и сквозняком:

- репро-тест раунда 1 `head start preset is removed FIRST on VANISHING FIFO` — ЗЕЛЁНЫЙ;
- новый тест `undo after head start preset consumed by FIFO replays the pre-round board` — ЗЕЛЁНЫЙ: Undo после поглощения пресета форы replay-ит доску ВТОЧНУЮ в состояние перед отменённым раундом (пресет восстанавливается replay-ем, `xMoves`/`oMoves` зеркалят доску);
- новый тест `vanishingOldestFigureIndex points at preset while on board then at true oldest after consumption` — ЗЕЛЁНЫЙ: пока пресет на доске — пульсация на нём, после поглощения — на истинно старейшей X@0 (`history.first()`).

Инвариант «запись истории ↔ фигура на доске» для исходной комбинации Фора × VANISHING-FIFO восстановлен. Но перекрёстные сценарии вокруг FIFO-исчезновений вскрыли два хвоста.

## Итог прогонов (раунд 2)

- `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q`: **Exit code 1**. 383 теста (379 + 4 новых Кузьмича), **2 failed** — репро-тесты QA-14-02 и QA-14-03 (оставлены красными по протоколу, в пуш не коммитятся). Остальные 381 — зелёные.
- `updateDocsScreens` / `compileDebugAndroidTestKotlin` Gradle не достиг (стоп на упавших тестах) — не критично: UI-рендер не менялся с раунда 1, `docs/screens/` уже содержит 7 актуальных PNG feat14_; `compileDebugAndroidTestKotlin` подтверждён зелёным в CI Бондарева (раунд 2), правки Кузьмича затронули только `src/test/`.

## БАГ QA-14-02 (БЛОКЕР): Undo на VANISHING после FIFO-исчезновения не восстанавливает исчезнувшие фигуры (AC-GIFT-11)

- **Компоненты:** `domain/gift/GiftRules.kt` (`undoLastRound`/`replayBoard`) × `presentation/CampaignViewModel.kt` (`commitMove`, `handleUseGiftUndo`).
- **Симптом:** AC-GIFT-11 обещает «VANISHING-safe: исчезнувшая фигура восстановлена» (и KDoc `undoLastRound`: «исчезнувшая при отменённом ходе фигура возвращается»). Когда FIFO съедает РЕАЛЬНУЮ запись истории в отменённом раунде, `commitMove` удаляет эту запись (`removeAt(0)` — корректное зеркало доски), но у Undo остаётся только `dropLast(1)` + replay: стёртую запись вернуть НЕОТКУДА — доска намертво теряет фигуры, которые стояли ПЕРЕД отменённым раундом. Работает БЕЗ форы, на чистом VANISHING-уровне.
- **Шаги воспроизведения (детерминированные, L2 VANISHING_3X3, лимит 3, заряд Undo = 1):**
  1. Ходы: `CellClicked(0)`→O@1; `(2)`→O@3; `(5)`→O@6; `(7)`→FIFO съедает X@0 (`xMoves=[2,5,7]`); O@8→FIFO съедает O@1 (`oMoves=[3,6,8]`).
  2. `UseGiftUndo`. Факт: `xMoves=[2,5]`, `oMoves=[3,6]`, доска X={2,5}, O={3,6} — фигуры X@0 и O@1, ПРОСТОЯВШЕЕ ПЕРЕД раундом, исчезли с доски.
  3. Ожидание (AC-GIFT-11): `xMoves=[0,2,5]`, `oMoves=[1,3,6]`, доска X={0,2,5}, O={1,3,6}.
- **Репро-тест (красный, в рабочем дереве):** `Feat14CampaignViewModelTest` → `undo on VANISHING after FIFO eviction restores the vanished figure`. Падает на `expected: <[0, 2, 5]> but was: <[2, 5]>`.
- **Последствия:** игрок жмёт «Отмена» — вместо отката раунда получает ПРОПАЖУ двух фигур с доски; Undo-replay врёт о состоянии партии; подсказка/doomed-логика работают на усечённой истории.
- **Направление фикса (решение за Петровичем):** хранить в состоянии исчезнувшие записи (например `vanishedMoves` на сторону либо «кладбище» раундов) и восстанавливать их в `undoLastRound`/replay; ЛИБО честно ограничить Undo на VANISHING-партии с уже случившимся исчезновением (но «молчаливых» серых блокировок anti-ui-slop не допускает — кнопка обязана объяснять). Главное — не сломать инвариант FEAT-08 «история ↔ доска» в живой игре.

## БАГ QA-14-03 (МАЖОР, тот же класс, что QA-14-01): повторный рассинхрон при занятии поглощённого слота пресета

- **Компоненты:** `domain/engine/CampaignEngine.kt` (`evaluateVanishingBoard`: слот пресета имеет АБСОЛЮТНЫЙ приоритет FIFO, условие `it != index`) × `presentation/CampaignViewModel.kt` (`commitMove`: условие фикса `history.first() == removed`).
- **Симптом:** после поглощения пресета игрок заново занимает освобождённый центр (X@4). Движок на следующий ход съедает фигуру СЛОТА (X@4), а не `history.first()` — условие фикса НЕ срабатывает, запись исчезнувшей фигуры остаётся в истории: `xMoves=[5,7,4,0]` против доски X={5,7,0} (4 записи на 3 фигуры, запись 4 указывает в пустую клетку). Инвариант «запись истории ↔ фигура на доске» сломан ВТОРИЧНО — под угрозой снова Undo-replay, doomed-логика BotEngine и `vanishingOldestFigureIndex`.
- **Шаги воспроизведения (L2, лимит 3, фора):** пресет X@4; `(0)`→O@1; `(5)`→O@2; `(7)`→съеден пресет@4; `(4)` повторное занятие→съеден X@0 (новый X@4 выжил: слот исключён `it != index`), O@6→съеден O@1; `(0)`→движок съедает X@4 (приоритет слота). Факт: `xMoves=[5,7,4,0]`. Ожидание: `xMoves=[5,7,0]`.
- **Репро-тест (красный):** `re-occupying the consumed preset slot keeps history mirrored with the board`. Падает на `expected: <[5, 7, 0]> but was: <[5, 7, 4, 0]`.
- **Направление фикса (решение за Петровичем):** в `commitMove` удалять исчезнувшую запись там, где она стоит (`if (removed in history) removeAt(history.indexOf(removed))`), ЛИБО прекращать передавать `presetFigures`, как только оригинальный пресет поглощён (тогда движок съедает `history.first()` и условие срабатывает). Инвариант должен держать в обоих вариантах.

## Скриншоты (QA-уровень)

- `docs/screens/` — ровно **7 PNG**, все с префиксом `feat14_` (жёсткий лимит 5–7 соблюдён, legacy-фич нет): feat14_01 карта Portrait, feat14_02 карта Landscape, feat14_03 диалог Portrait, feat14_04 диалог Landscape, feat14_05 загрузка рекламы, feat14_06 «Подарок получен!», feat14_07 HUD+тактический инструмент.
- Vision в этой среде QA-модели недоступен — геометрия и читаемость проверены ПРОГРАММНО: диалог `Alignment.Center` + скрим `0xB8000000` с реальным blocking-кликов, карточка с `verticalScroll` (обрезок на низких экранах нет), `btn_gift_box` 56.dp ≥ 48.dp, `btn_use_gift_action` `heightIn(min = 48.dp)` + `weight(1f)` (не сжимается в полоску), «✕» 48×48 без testTag (урок FEAT-12), координаты Portrait/Landscape по SPEC §8.1; весь UI-текст русский. Снапшот-тесты утверждают состояние (чипы баффов, приоритет метки «Отмена», подсказка только на пустой клетке) — зелёные. Пиксельный аудит — этапы Семёныча после фикса.

## Вердикт

**REJECTED.** QA_ATTEMPT: 1 → 2. Следующий агент: **Петрович** (android-dev) — исправить QA-14-02 и QA-14-03 (инвариант «запись истории ↔ фигура на доске» должен держать во ВСЕХ сценариях FIFO-исчезновений, включая Undo и повторное занятие слота пресета), прогнать `./gradlew testDebugUnitTest updateDocsScreens compileDebugAndroidTestKotlin --console=plain -q` до Exit code 0 (ОБА репро-теста должны позеленеть БЕЗ правок — Кузьмич их не трогал), обновить `docs/STATE.md` → `READY_FOR_BUILD_CHECK`. При попытках > 3 — `ESCALATED_TO_USER`.