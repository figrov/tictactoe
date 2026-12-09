# Game Design Document (GDD) — TicTacToe

## 1. Концепт и Core Loop
- **Жанр:** Казуальная настольная головоломка (Tabletop / Puzzle).
- **Платформа:** Android (minSdk 26, Portrait, Jetpack Compose).
- **Core Loop:** Выбор режима -> Партия на поле -> Фиксация победы/ничьей -> Мгновенный рестарт.

## 2. Реестр фич

| ID | Фича | Спецификация | Статус |
| :--- | :--- | :--- | :--- |
| `FEAT-01` | Базовое игровое поле 3x3 (PvP на одном экране) | `docs/SPEC_core_gameplay.md` | `[Done]` |
| `FEAT-02` | ИИ-соперник (3 уровня сложности) | `docs/SPEC_ai_opponent.md` | `[Done]` |
| `FEAT-03` | Scoreboard, Quick Rematch, Side Selection, App Icon & PvE UX Polish | `docs/SPEC_scoreboard_rematch.md` | `[Done]` |
| `FEAT-04` | Карта-сага, система жизней и 7 уровней (3x3, исчезающие, 5x5, 9x9, Гомоку) | `docs/SPEC_saga_campaign.md` | `[In Progress]` |

## 3. UX-аудит

- **Аудит:** `docs/UX_AUDIT.md` (2026-11-30, Семёныч)
- **QA-протокол:** `docs/qa/PROTOCOL_ux_audit.md` (Кузьмич)
- **Скриншоты:** `docs/screens/*.png` (01–08)
- **Вердикт:** `APPROVED_WITH_UX_BACKLOG` — критических UX-блокеров нет, приоритет P1: UX-01 (индикатор ожидания хода бота).