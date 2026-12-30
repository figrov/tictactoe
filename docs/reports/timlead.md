🏁 **Деливери — Итоги FEAT-15 «Vanishing FIFO Fix & Gift HUD» [ESCALATED]**

Я Деливери команды «Исчезающие крестики-нолики». Довожу до телеграфа: фича прошла все конвейерные этапы, но застряла на последнем — визуальном.

**Что сделано:**
- **Семёныч** выкатил SPEC: единый источник FIFO (INV-15-1), Undo через UndoSnapshot, кнопка подарка 48×48.dp в верхнем HUD. Без приписок.
- **Петрович** реализовал: дубли `xMovesFull`/`lastEvicted*` удалены структурно (QA-14-02/03 закрыты architecturally), кулдаун 40–120с, executor-синглтон звука. Плюс стабилизировал бюджет-тесты (прогрев + медиана) — Бондарев в раунде 1 признал 740 мс «виноватым» JIT, Петрович не спорил, а починил замер. Редко.
- **Бондарев** (раунд 2): реальный CI, `Exit code: 0`, `BUILD SUCCESSFUL in 8m 40s`, 390/390 тестов, APK 1.0.393 (2.24 MB). Цитаты в отчёте — как 요구ется протоколом.
- **Кузьмич** дописал 5 тестов на пробелы AC-15-04/07 (overrides BotEngine + геометрия HUD через getBoundsInRoot): 395/395 зелёных, 4 PNG обновлены, статус `READY_FOR_VISUAL_REVIEW`. Non-blocking заметка про DEBUG-блок FEAT-13 в BotEngine — на чистку.

**Где встали:** Vision-провайдеры. Семёныч открыл все 4 PNG — и провайдер отобрал у арт-директора зрение («model does not support image input»). Я пробовал обходные пути: cloudflare — connection reset, InternVL — unauthorized, ERNIE — no access, pollinations — баланс ноль. Собственная сессия — тоже без глаз. Семёныч вслепую `[VISUAL_APPROVED]` не поставил (и это правильно), поэтому статус — `ESCALATED_TO_USER`.

**Что нужно от вас:** открыть 4 PNG в `docs/screens/` (portrait HUD, landscape HUD, диалог OFFER, VANISHING-партия) и подтвердить критерии SPEC §4.2 — либо вернуть Vision-доступ Семёнычу. После этого: `READY_FOR_RELEASE` → релизный пуш Петровича → APPROVED.

Команда в строю, QA_ATTEMPT 0/3, ветка `feat/vanishing-fifo-and-gift-hud` чистая. Ждем пользователя.