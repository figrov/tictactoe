# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/ai-opponent`
- **Текущая фича:** FEAT-02 (ИИ-соперник, 3 уровня сложности)
- **Спецификация:** `docs/SPEC_ai_opponent.md`
- **Протокол QA:** `docs/qa/PROTOCOL_ai_opponent.md` (будет создан Кузьмичом при необходимости)
- **Текущий статус:** READY_FOR_DEV
- **Следующий агент:** **Петрович** (`android-dev`) — реализация ИИ и UI выбора режима по `docs/SPEC_ai_opponent.md`
- **Счетчик попыток QA (QA_ATTEMPT):** 0 / 3

## Что сделано (Семёныч, 2026-11-29)

1. Создан `docs/SPEC_ai_opponent.md`: AC-01..AC-05, Edge Cases, алгоритмы Easy/Medium/Unbeatable (Minimax), задержка ~300 мс через `CoroutineDispatcher`, `isBoardLocked`.
2. Определены новые `UiTags` (только дополнения): `btn_mode_pvp`, `btn_mode_pve`, `btn_diff_easy`, `btn_diff_medium`, `btn_diff_unbeatable`, `indicator_difficulty`.
3. Обновлён `docs/GDD.md`: FEAT-02 `[In Progress]`, ссылка на `SPEC_ai_opponent.md`.
4. Подготовлен отчёт `docs/reports/semyonich.md`.

## Действия

1. **Бондарев** — сервисный пуш артефактов Семёныча: `docs/SPEC_ai_opponent.md`, `docs/GDD.md`, `docs/STATE.md`, `docs/reports/semyonich.md`. Не коммитить `app/build/`, `.github/workflows/telegram-notify.yml` и прочее лишнее.
2. **Петрович** — после пуша реализовать FEAT-02 по спеке, не менять существующие константы `UiTags.kt`, ИИ в `domain/` с детерминированным `Random` и `CoroutineDispatcher`.

---
**Дата обновления:** 2026-11-29  
**Автор:** Семёныч (game-analyst) / нормализация Тимлид  
**Статус:** READY_FOR_DEV  
**Следующий агент:** Петрович (android-dev)