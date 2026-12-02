# Текущее состояние разработки (Handoff State)

- **Активная ветка:** `feat/scoreboard-rematch` (создаётся от актуального `main` на Этапе 0)
- **Текущая фича:** FEAT-03 — Scoreboard, Quick Rematch, Side Selection, App Icon & PvE UX Polish
- **Спецификация:** `docs/SPEC_scoreboard_rematch.md`
- **Текущий статус:** `READY_FOR_DEV`
- **Следующий агент:** **Петрович (`android-dev`)**
- **Счётчик попыток QA (QA_ATTEMPT):** 0 / 3

## Что сделано

1. **FEAT-01 и FEAT-02 завершены и влиты в `main`:** реализованы PvP и PvE (Easy / Medium / Unbeatable Minimax), восстановление после process death (`resumePendingBotMoveIfNeeded()`), 23 зелёных unit-теста и 8 Paparazzi-скриншотов в `docs/screens/`.
2. **Внеочередной UX_AUDIT завершён (`APPROVED_WITH_UX_BACKLOG`):** сформирован приоритетный бэклог `UX-01..UX-11` в `docs/UX_AUDIT.md` и добавлены задачи `FEAT-03..FEAT-05` в `docs/GDD.md`.
3. **Инфраструктура и скиллы:** подключены UI/UX-скиллы (`compose-game-feel`, `make-interfaces-feel-better`, `ui-ux-pro-max`, `anti-ui-slop`), настроены UTF-8 без BOM, `.gitignore` и CI.
4. **Проектирование FEAT-03:** Создана детальная спецификация `docs/SPEC_scoreboard_rematch.md`, объединяющая рематч, счёт, выбор стороны и иконку.