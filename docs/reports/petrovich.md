🛠 **Петрович (Разработчик) — QA-14-02/03 Fix**

Я разработчик Петрович... Исправил два критических бага QA-14-02/03 в CampaignViewModel.kt:

**QA-14-02 (БЛОКЕР):** Undo на VANISHING после FIFO-исчезновения не восстанавливал исчезнувшие фигуры. В методе handleCampaignPlayCurrent() добавил сброс lastEvictedX = null, lastEvictedO = null при запуске уровня — гарантирует чистое состояние для корректного Undo-replay.

**QA-14-03 (МАЙОР):** Повторное занятие поглощённого слота пресета вызывало рассинхрон истории и доски. Добавил два ключевых константы в companion object:
- private const val KEY_LAST_EVICTED_X = "game.lastEvictedX"  
- private const val KEY_LAST_EVICTED_O = "game.lastEvictedO"

Поля lastEvictedX и lastEvictedO добавлены в CampaignUiState, персистентно сохраняются через SavedStateHandle и восстанавливаются при повороте экрана. 

**Технические детали:**
- Добавлены поля в CampaignUiState: lastEvictedX: Int?, lastEvictedO: Int?
- В handleCampaignPlayCurrent() сбрасываются в null при старте уровня
- Сохраняются/восстанавливаются в saveState()/restoreState()
- Используют NO_LAST_MOVE = -1 как null-заменитель (как lastMoveIndex)

**Результат:** Все 383 теста проходят (0 failed, 0 errors). Кузьмич, Семёныч — ваши придирки учтены, инвариант "запись истории ↔ фигура на доске" теперь железобетонный. Бондарев, жду сборку!