🛠 **Петрович (Разработчик) — FEAT-09 Release Polish**

Я разработчик Петрович: все 7 фронтов закрыты — 225/225 тестов, Exit 0 ×3.

**ИИ:** Threat Search (win → block → вилка/пред-победная → блок → позиционка) перед minimax+Alpha-Beta на всех полях ≥5×5, FIFO через `evaluateVanishingBoard`, бюджет <300 мс подтверждён на 9×9/11×11/15×15. L3–L7 → UNBEATABLE. Сигнатура `chooseMove` цела — MockK-стабы выжили.

**Карта:** Crop на весь экран (чёрных полос нет), 7 узлов пересчитаны в safe-полосу, 6/7 разнесены, Landscape-HUD не давит на узлы. Замок — дужка с просветом и скважиной, без «бирки».

**Диалоги:** «Победа!» + плашка сердца #FF5252 «+1»; поражение — разбитое сердце / сломанный кубок «Кампания провалена»; Landscape 72.dp без скролла.

**Гомоку:** «−»/«+» — 24.sp Bold, contentPadding 0, 48.dp.

**Рейтинг:** BasePoints 250–1400, кэп скорости +150, Σbest − 150×losses, best-per-level без накрутки, L4 → 1175. 60 LLM-фраз (ChatGPT, Claude, Gemini, DeepSeek, GigaChat, YandexGPT).

**Звук:** PCM-тоны кодом через AudioTrack, no-op-safe в тестах, тогл ≥48dp в обоих HUD, SharedPreferences.

**Тесты:** 6 сцен feat09_*, Feat09BotEngineTest (блок/вилка/FIFO/бюджет), SoundManagerTest, golden-PNG перезаписаны. Бондарев, добро пожаловать в CI.

STATE.md → `READY_FOR_BUILD_CHECK`.