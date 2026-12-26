# QA-Протокол FEAT-12 — Release Polish v2

**Агент:** Кузьмич (qa-engineer)
**Дата:** 2026-12-25
**Ветка:** `feat/polish-v2-map-and-loss`
**Статус:** APPROVED

---

## Проверка AC-POLISH-01 — Пасхалка «1 — пауза — 5 — пауза — 7»

### Тайминги
- **FAST_TAP_MAX_MS = 700L** (`SecretKnockDetector.kt:22`) — подтверждено, расширение с 450L.
- **PAUSE_MAX_MS = 3000L** (`SecretKnockDetector.kt:25`) — подтверждено, расширение с 2000L.
- Логика burst-серий не изменена (gap < 700 → серия, 700..3000 → фиксация, > 3000 → сброс).

### Хит-зона сердца
- `.size(48.dp)` в `SecretHeartHudIcon` (`CampaignScreen.kt:505`) — **строгая фиксация** зоны, не `requiredSize`.
- `HapticFeedbackConstants.VIRTUAL_KEY` на каждое нажатие (`CampaignScreen.kt:511`).
- `HapticFeedbackType.LongPress` при успехе (`CampaignScreen.kt:516`).

### Тесты
- `SecretKnockDetectorTest` — 9 тестов зелёных: границы 699/700 и 3000/3001, хаос-диапазон расширен до 4500 мс, все граничные случаи покрыты.

**Статус:** ✅ PASS

---

## Проверка AC-POLISH-02 — Просмотр доски при поражении

### Флаг и персистентность
- `isLossDialogDismissed: Boolean = false` (`CampaignUiState.kt:126`) — подтверждено.
- `SavedStateHandle["game.isLossDialogDismissed"]` (`CampaignViewModel.kt:920/1052/1211`) — поворот экрана НЕ возвращает диалог.
- Сброс флага: `handleCampaignPlayCurrent`, `handleCampaignLevelSelect`, `handleRematch`, `handleCampaignBackToMap`, `handleResetCampaign` (`CampaignViewModel.kt:205/247/279/309/342/774`).

### Кнопки в LossDialog
- «✕» 48×48.dp в правом верхнем углу (`CampaignScreen.kt:1932`), `contentDescription = "Закрыть и посмотреть поле"`.
- «Посмотреть поле» (`CampaignScreen.kt:2006`) с тегом `UiTags.BTN_INSPECT_BOARD`, только при `lives > 0` (AC-POLISH-02c: анти-мёртвая-кнопка).

### Состояние «диалог закрыт»
- Чистая доска с `WinLineOverlay` бота (`CampaignScreen.kt:1603`), клики заблокированы (`isLocked`).
- Статус-текст: «Поражение. Бот собрал линию.» (`CampaignUiState.kt:167`).
- Ряд кнопок «Заново» (`lives > 0`) и «На карту» под доской (`CampaignScreen.kt:1160`), обе ≥ 48.dp.

### Тесты
- `Feat12CampaignViewModelTest` — 8 тестов зелёных: DismissLossDialog флаг, no-op при победе, персистентность через SavedStateHandle, сброс на Rematch/ToMap/LevelSelect/PlayCurrent.

**Статус:** ✅ PASS

---

## Проверка AC-POLISH-03 — Координаты тропы L1–L7

### Таблица координат
- `CampaignLevelNodes` (`CampaignScreen.kt:811-818`): L1=0.50/0.82, L2=0.35/0.72, L3=0.45/0.60, L4=0.57/0.52, L5=0.49/0.44, L6=0.40/0.36, L7=0.58/0.24.
- Отступление от SPEC по L3/L4/L6/L7 — **право §A** (пиксельный анализ bg_saga_map.png, расхождение > 3%).

### Валидация через тесты
- `Feat10MapCropTest` (`Feat10MapCropTest.kt:64-93`): все 7 долей при Portrait 1080×2400 остаются внутри экрана с отступом ≥ 8.dp (24px) вместе с полуразмером узла.

**Статус:** ✅ PASS

---

## Проверка AC-POLISH-04 — Эволюция домика по рейтингу

### Функция и пороги
- `houseTierFor(score: Int): Int` (`RatingEngine.kt:229`): `HOUSE_TIER_THRESHOLDS.count { score >= it } + 1`.
- Пороги: **1500 / 3000 / 5000 / 7000 / 8500** (`RatingEngine.kt:211`).

### Иконки и отображение
- 6 VectorDrawable в `app/src/main/res/drawable/`: `ic_house_1_hut.xml` … `ic_house_6_skyscraper.xml` — **все существуют**.
- `SagaHouseNode` (`CampaignScreen.kt:683`): Portrait 72.dp / Landscape 64.dp, тег `UiTags.SAGA_HOUSE`, VIRTUAL_KEY-хаптик, hit-area ≥ 48.dp.
- `RatingModalOverlay` (`CampaignScreen.kt:2286`): блок резиденции с тегом `UiTags.RATING_HOUSE` (`CampaignScreen.kt:2379`), иконка ступени 60.dp + подпись ранга + `nextTierHint`.

### Синхронность
- `CampaignUiState.houseTier` — единственный источник для карты и модалки, рассинхрон структурно невозможен (`RatingEngineHouseTierTest.kt:128-146`).

### Тесты
- `RatingEngineHouseTierTest` — 7 тестов зелёных: все границы 1499/1500 … 8499/8500, `max(totalScore, bestCampaignScore)`, названия ступеней, подсказки, синхронность.

**Статус:** ✅ PASS

---

## Проверка AC-POLISH-05 — Тесты и скриншоты

### Фильтр UpdateDocsScreensTask
- `app/build.gradle.kts:166`: `it.extension == "png" && it.name.contains("feat12_")` — фильтр сузён **строго до feat12_**, накопление старых фич прекращено.

### Юнит-тесты
- `Feat12CampaignViewModelTest` — 8 тестов.
- `RatingEngineHouseTierTest` — 7 тестов.
- `SecretKnockDetectorTest` — 9 тестов.
- `Feat10MapCropTest` — 6 тестов (расширен новыми координатами).

### Paparazzi-скриншоты
- `docs/screens/` — **8 PNG-файлов** с префиксом `feat12_`:
  - `feat12_01_map_portrait.png` — карта Portrait с домом и подписью ранга.
  - `feat12_02_map_landscape.png` — карта Landscape.
  - `feat12_03_house_tier1.png` — ступень 1 (score 0).
  - `feat12_04_house_tier3.png` — ступень 3 (score 3500).
  - `feat12_05_house_tier6.png` — ступень 6 (score 9000).
  - `feat12_06_rating_modal_house.png` — модалка рейтинга с иконкой и хинтом.
  - `feat12_07_board_after_loss.png` — доска после закрытия LossDialog Portrait.
  - `feat12_08_board_after_loss_landscape.png` — доска после закрытия LossDialog Landscape.

### Провизия
- `testDebugUnitTest` — **304/304** зелёных (Exit code: 0, Бондарев подтвердил в отчёте).

**Статус:** ✅ PASS

---

## Итоговый вердикт

**FEAT-12 Release Polish v2 — APPROVED**

Все критерии приемки AC-POLISH-01…05 выполнены:
- Пасхалка с мягкими таймингами и строгой хит-зоной.
- Просмотр доски при поражении с персистентностью и анти-сlop-поведением.
- Координаты тропы L1–L7 валидированы пиксельным анализом и тестами.
- Эволюция домика: 6 ступеней, синхронность, все иконки на месте.
- Тесты зелёные, скриншоты свежие, фильтр `feat12_` настроен.

**Следующий агент:** Семёныч (game-analyst) — визуальный UX-аудит скриншотов.