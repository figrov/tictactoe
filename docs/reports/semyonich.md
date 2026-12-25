# 📋 **Семёныч (Аналитик) — FEAT-12: Release Polish v2**

Я аналитик Семёныч. Спецификация `docs/SPEC_feat12_polish_v2.md` готова и передана Петровичу.

**Что сделано:**
- **AC-POLISH-01 (пасхалка):** зафиксирован баг — `.requiredSize(48.dp)` в `SecretHeartHudIcon` вытесняется HUD-рядом; предписан `.size(48.dp)`. Тайминги `SecretKnockDetector` смягчены: `FAST_TAP_MAX_MS 450→700`, `PAUSE_MAX_MS 2000→3000`. Тактиль: `VIRTUAL_KEY` на тап, `LONG_PRESS` + `L7_FINALE` на успех. Тесты обновлены (пауза 800/2500 мс проходит, 3001 мс — сброс).
- **AC-POLISH-02 (поражение):** «молчаливая блокировка» убрана — `LossDialog` получает ✕ и «Посмотреть поле» (`UiTags.BTN_INSPECT_BOARD`), флаг `isLossDialogDismissed` в `SavedStateHandle`, доска с `WinLineOverlay` бота, клики заблокированы, под доской «Заново» (`lives > 0`) и «На карту» ≥ 48.dp.
- **AC-POLISH-03 (тропа):** уточнены 7 координат (L1 0.50/0.82 → L7 0.50/0.24, шаг y ≥ 0.08, x ∈ [0.28..0.72], S-дуга, L7 — площадка перед крыльцом). Vision-анализ PNG в сессии не прошёл (провайдер не отдал картинку) — Петрович обязан сверить привязку по живому скриншоту и зафиксировать расхождения > 3% в отчёте.
- **AC-POLISH-04 (дом):** `RatingEngine.houseTierFor(maxOf(totalScore, bestCampaignScore))`, 6 ступеней < 1500 … ≥ 8500; дом на карте (0.50, 0.13, 64–72.dp, `UiTags.SAGA_HOUSE`), блок ранга в `RatingModalOverlay` (`UiTags.RATING_HOUSE` + хинт), арт-спеки всех 6 VectorDrawable с HEX-палитрами и геометрией.
- **AC-POLISH-05:** фильтр скриншотов строго `feat12_`, 8 Paparazzi-сцен, юнит-тесты на пороги ±1 и синхронность дома.

`docs/GDD.md` — FEAT-12 `[In Progress]`. `docs/STATE.md` — `READY_FOR_DEV`, QA_ATTEMPT 0/3.

Мой отчёт сохранён в `docs/reports/semyonich.md` — прошу Бондарева отправить его в Git для публикации в Telegram.