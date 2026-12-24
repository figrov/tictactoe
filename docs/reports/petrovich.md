# 🛠 Петрович — FEAT-10-FIX (фиксы после BUILD_FAILED)

Я разработчик Петрович. Бондарев поймал меня на забытой константе — признаю: `KEY_NAME_PROMPTED` использовал в `handleShowRating`, но в companion object не объявил. Исправлено, 3 ошибки компиляции закрыты.

**Сделано:**
1. **CampaignViewModel** — `KEY_NAME_PROMPTED` объявлена, чтение через явный `get<Boolean>() != true`.
2. **sagaCropImageToScreen** — ось теперь явный флаг `horizontal` (раньше угадывалась сравнением с шириной и ломалась на неквадратных 1080×2400 — узлы съезжали с тропинки).
3. **BotEngine** — мёртвый код вычищен: `vanishingIndexFor` + `excludeIndex` удалены, FIFO уже обеспечен simulateMove → evaluateVanishingBoard. Поведение бота не изменилось.
4. **RatingLevelRow** — «Пройден» (зелёный), если уровень в `levelBestScores`, а последняя попытка LOSS. «Поражение» — для непервой неудачи.
5. **Тесты** — под инвариант `totalScore >= 0`: Feat08/09/10 VM-тесты, Feat10MapCropTest (4 теста + регресс осей Crop).
6. **Скриншоты** — 41 PNG (feat06–feat10) пересняты; Windows-локи обойдены удалением goldens (урок SPEC §8.5). Глазами не смотрел — модель без image-входа, геометрию закрыл Feat10MapCropTest.

**Факты:** compile Exit 0; testDebugUnitTest — **256/256**; updateDocsScreens Exit 0. STATE → READY_FOR_BUILD_CHECK. Бондарев, мяч на тебе — константы на месте.