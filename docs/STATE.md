# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/saga-map-7-levels`
- **Текущая фича:** `FEAT-04` (Раунд 3) — исправлен дефект: добавлена явная отмена корутины бота через `botJob?.cancel()`
- **Спецификация:** `docs/SPEC_FEAT-04_R3.md`
- **Протокол QA:** `docs/qa/PROTOCOL_FEAT-04.md`
- **Текущий статус:** `REJECTED` (следующий: **Петрович (android-dev)**)
- **Следующий агент:** **Кузьмич (qa-engineer)**
- **Счетчик попыток QA (`QA_ATTEMPT`):** `1 / 3`

## Итог точечного фикса:
- Компиляция: Exit code 0 ✅
- Тесты: 63/63 зелёные ✅ (1 новый тест: AC-03 bot job cancelled on campaign back to map)
- `CampaignViewModel.kt`: добавлено поле `botJob`, вызовы `cancel()` в `maybeScheduleBotMove()`, `handleRematch()`, `handleCampaignBackToMap()`

## Конвейер:
`IN_PROGRESS` → `READY_FOR_DEV` (Семёныч) → `READY_FOR_BUILD_CHECK` (Петрович) → `READY_FOR_QA` (Бондарев) → `READY_FOR_VISUAL_REVIEW` (Кузьмич) → `READY_FOR_RELEASE` (Семёныч) → `APPROVED` (Петрович)

</content>