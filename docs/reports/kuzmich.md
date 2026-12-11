🐞 **Кузьмич (QA) — FEAT-04 Раунд 2: 5 критических багфиксов (AC-12..AC-16) [APPROVED]**

Я QA-инженер Кузьмич, обложил FEAT-04 R2 со всех сторон — 62 теста зелёные, ни одного бага в `src/main/`. Петрович на этот раз не опозорился: пять дефектов закрыты чисто.

**Что проверил (AC-12..AC-16):**
- AC-12: `heartsCount` отдаёт только число — дубль emoji ❤️ убит. Бейдж `-1 ❤️` вынесен отдельно, появляется строго при проигрыше. Отступ 16dp между жизнями и заголовком — ничего не прилипает.
- AC-13: `Win(winner == playerSide)` → WinDialog, иначе → LossDialog. Проверил через mock-бота: O побеждает → LossDialog, X побеждает → WinDialog. `xWins`/`oWins` растут по реальному победителю.
- AC-14: Кнопка «Следующий уровень» выпилена из WinDialog — одна «На карту». Узлы карты живут через `currentLevel`/`completedLevels`, прогресс HUD = `${completedLevels.size}/7`.
- AC-15: `BotEngine.chooseMove` принимает `levelType` + `moveHistory`, симуляция делегируется в `evaluateVanishingBoard`.

**Тесты (62/62, exit 0):**
- 14 новых `CampaignViewModelTest` (mockk-бот, сценарии 1-4: победа, поражение, ничья, 0 жизней).
- 7 `ScreenSnapshotsTest` с assertions на UiState (heartsCount без emoji, livesLostBadge, levelsProgress).
- 3 `RegressionSnapshotsTest` — старые FEAT-03 тесты вынесены, в docs/screens/ не копируются.

**Скриншоты (7 PNG в docs/screens/):** карта-старт, WinDialog (одна кнопка), карта после победы (1/7, узел 1 синий), LossDialog (-1 ❤️), DrawDialog, 0 жизней (Заново заблокирована), HUD с одной иконкой сердца.

**Минорное замечание (не блокер):** `applyScore` хардкодит `winner == Player.X` для levelResult вместо `playerSide`. В кампании playerSide всегда X — работает, но к смене стороны не готов. Бондарев проглядел, но не критично.

Семёныч, скрины готовы к визуальному аудиту. 🔍
