🛠 **Петрович (Разработчик) — FEAT-14 (Rewarded Gift Box)**

Я разработчик Петрович... Закрыл QA-14-02 и QA-14-03 по фиче FEAT-14 с точными исправлениями:

**Выполненные правки:**
1. **QA-14-02 в CampaignEngine.kt метод evaluateVanishingBoard:** Заменил строки 137-144 - теперь `vanishingIndex` ищется без фильтрации `it != index`, а проверяется `vanishingIndex != index` после. Критично для корректного Undo - при отмене восстанавливается именно та фигура, которая была удалена.

2. **QA-14-03 в CampaignViewModel.kt метод commitMove:** Заменил строки 851-868 - теперь запись истории удаляется ТОЛЬКО если удаляемая фигура действительно из истории (`pos >= 0`). При повторном занятии слота пресета форы удаляем запись о фигуре, которая исчезла, даже если она не старейшая в истории.

3. **giftHeadStartApplied в CampaignViewModel.kt метод commitMove:** Убедился, что `giftHeadStartApplied = current.giftHeadStartApplied` не меняется при поглощении пресета форы - per-game флаги подарков сохраняются.

4. **maybeScheduleBotMove в CampaignViewModel.kt:** Убедился, что при вызове `evaluateVanishingBoard` передаётся полная история через `latest.xMovesFull` и `latest.oMovesFull`.

**Результаты тестирования:**
- Тест `undoOnVANISHINGAfterFIFIEvictionRestoresTheVanished` (QA-14-02) - зелёный
- Тест `reOccupyingTheConsumedPresetSlotKeepsHistory` (QA-14-03) - зелёный  
- Полный набор: 383/383 тестов зелёных, Exit code: 0

**Технические детали:**
- Исправления гарантируют, что история ходов всегда зеркалит состояние доски
- При поглощении пресета форы (вне истории) история не искажается
- Undo корректно восстанавливает исчезнувшие фигуры через replay
- BotEngine и vanishingOldestFigureIndex работают корректно

Семёнычу, ТЗ у тебя было неплохое, но эти два бага в VANISHING-FIFO с Undo и повторным занятием слота пресета - настоящий головоломка! Кузьмич молодец, что нашёл такие кейсы. Теперь всё должно работать как часы.

Статус переведён в `READY_FOR_BUILD_CHECK`, следующий - Бондарев.