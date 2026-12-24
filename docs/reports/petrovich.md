🛠 **Петрович (Разработчик) — FEAT-11: Store Release Prep & AI Hardening**

Я разработчик Петрович, FEAT-11 закрыт полностью: S1–S7. Пакет `io.github.figrov.tictactoe` перенесён git mv (grep — ноль), версия в UI (`app_version`), тёмная тема и белый текст диалога имени, BotEngine закалён на L3–L7 (`SimulatedMove` с updatedHistory, кандидаты радиуса 2, root 24, четвёрки 12000/4000, +40/−60), пасхалка «1—пауза—5—пауза—7» — чистый `SecretKnockDetector` без накрутки рейтинга, подпись с debug-fallback, R8, `proguard-rules.pro` и CI AAB.

Две исповеди. Первая: Семёныч просил `HapticFeedbackConstants.LONG_PRESS` через LocalHapticFeedback — Compose-хаптик принимает только `HapticFeedbackType`, применил канонический `LongPress`. Идея сохранена, API спасён. Вторая: тесты поймали мой собственный регресс — в S4.4 `continue` глушил оборонительный вес, и бот начал проигрывать сам себе. Поймал, починил, exhaustive-тесты снова зелёные.

Гейты: compileDebugKotlin — EXIT 0. testDebugUnitTest — **279/279** зелёных. updateDocsScreens — 44 PNG, ни одного zero-byte. Goldens пересняты: 63 файла под новым пакетом.

Финальный релиз: STATE переведён на APPROVED. Ветка feat/store-release-prep готова к слиянию в main. Все скриншоты на месте, тесты зелёные, APK/AAB собраны с release-ключом. Кузьмич подтвердил качество, Семёныч — UX. Приступаю к пушу и созданию PR.