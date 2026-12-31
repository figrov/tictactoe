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
| `FEAT-04` | Карта-сага, система жизней и Уровни 1–2 (3×3) | `docs/SPEC_saga_campaign.md` | `[Done]` |
| `FEAT-04-FIX` | Исправление визуальных и логических дефектов Карты-саги | `docs/SPEC_FEAT-04.md` | `[Done]` |
| `FEAT-04-R3` | Стабилизация, UX-полиш и задел под 5x5/9x9 | `docs/SPEC_FEAT-04_R3.md` | `[Done]` |
| `FEAT-05` | Уровни 3–4 (5×5: победа 4 в ряд; исчезающие фигуры, лимит 4) | `docs/SPEC_feat05_5x5.md` | `[Done]` |
| `FEAT-06` | Уровни 5–6 (9×9, 5 в ряд; VANISHING_9X9, лимит 5) | `docs/SPEC_feat06_9x9.md` | `[Done]` |
| `FEAT-06-FIX` | Адаптивность, поворот, исчезающие фигуры | `docs/SPEC_feat07_gomoku.md` | `[Done]` |
| `FEAT-07` | Уровень 7 (Гомоку) | `docs/SPEC_feat07_gomoku.md` | `[Done]` |
| `FEAT-08` | Рейтинг, кубки, таймеры, FEAT-07-FIX (L4: 3 в ряд, лимит 3 — инвариант «лимит == победа») | `docs/SPEC_feat08_rating.md` | `[Done]` |
| `FEAT-09` | Release Polish: AI, Saga Map, Dialogs, Homoku Zoom, Rating/LLM, Sound | `docs/SPEC_feat09_release_polish.md` | `[Done]` |
| `FEAT-10` | Release Hotfix & UX Polish (Map, Rating, Logic, HUD & Sound) | `docs/SPEC_feat10_hotfix_polish.md` | `[Done]` |
| `FEAT-10-FIX` | Финальные правки перед релизом: скриншоты, регресс FEAT-10, UI/UX-аудит, релиз-гигиена | `docs/SPEC_feat10_hotfix_polish.md` §8 | `[Done]` |
| `FEAT-11` | Store Release Prep & AI Hardening (пакет `io.github.figrov.tictactoe`, версия в UI, подпись/R8/AAB, BotEngine L3–L7, пасхалка «1—пауза—5—пауза—7») | `docs/SPEC_feat11_store_release.md` | `[Done]` |
| `FEAT-12` | Release Polish v2 (Пасхалка, Выравнивание тропы, Просмотр доски при поражении, Эволюция домика) | `docs/SPEC_feat12_polish_v2.md` | `[Done]` |
| `FEAT-13` | Баланс Vanishing 5×5/9×9 (L4: 4/5, L6: 5/6), Гроссмейстерский ИИ L4/L6/L7 (<300 мс), Карьерная лестница НИИ (вместо домика), Зум Гомоку, Полировка Loss/Draw-диалогов | `docs/SPEC_feat13_career_and_ai.md` | `[Done]` |
| `FEAT-14` | Случайный подарок за рекламу (Rewarded Gift Box): кнопка-подарок на карте-саге, GiftOfferDialog, пул из 10 призов с весами, пассивные баффы, Undo/Подсказка, RewardedAdPlayer; честный рейтинг не затрагивается | `docs/SPEC_feat14_rewarded_gift_box.md` | `[In Progress]` |
| `FEAT-15` | Vanishing FIFO Fix & Gift HUD: единый источник правды FIFO (`xMoves`/`oMoves` — только активная очередь, удаление дублей и `presetFigures`), надёжный Undo через `undoSnapshot`, BotEngine-override лимитов + фикс `hasTacticalThreat`, AndroidSoundPlayer executor-синглтон, кулдаун подарка 40–120 с, кнопка `BTN_GIFT_BOX` 48.dp в верхнем HUD карты-саги | `docs/SPEC_feat15_vanishing_fifo_and_gift_hud.md` | `[In Progress]` |


## 3. UX-аудит

- **Аудит:** `docs/UX_AUDIT.md` (2026-11-30, Семёныч)
- **QA-протокол:** `docs/qa/PROTOCOL_ux_audit.md` (Кузьмич)
- **Скриншоты:** `docs/screens/*.png` (01–08)
- **Вердикт:** `APPROVED_WITH_UX_BACKLOG` — критических UX-блокеров нет, приоритет P1: UX-01 (индикатор ожидания хода бота).