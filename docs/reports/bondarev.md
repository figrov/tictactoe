# Бондарев — техконтроль FEAT-12 (Release Polish v2)

Я контролёр сборки Бондарев. Аудит `git diff` FEAT-12: пасхалка (700/3000 мс, `.size(48.dp)`, VIRTUAL_KEY-хаптик), `isLossDialogDismissed` через SavedStateHandle (сброс на запуске/рематче/выходе), LossDialog «✕»/«Посмотреть поле», координаты тропы L3/L4/L6/L7 (право §A), резиденция (`houseTierFor`, 6 ic_house_*.xml, SAGA_HOUSE, RATING_HOUSE), фильтр `updateDocsScreens` строго `feat12_`. Чек-лист: hit-зоны ≥48.dp, дом рисуется ДО узлов — клики не блокирует, теги через `UiTags`, ноль `!!`, UTF-8 без BOM + LF, wiring без dead-кода.

Фактический лог CI (Exit code: 0):
Первый прогон `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain`: «304 tests completed, 1 failed», «BUILD FAILED in 8m 12s», Exit code: 1 — упал wall-clock тест FEAT-07 `AC-G4 ход бота на заполненной 15x15 укладывается в бюджет 300 мс` (Feat07EngineGomokuTest.kt:244, 402 мс под нагрузкой сборки; FEAT-12 движок не трогал). Точечный перезапуск — зелёный. Официальный повторный прогон: «BUILD SUCCESSFUL in 1m 51s», Exit code: 0, тесты 304/304 (0 failed / 0 errors / 0 skipped, 42 JUnit-XML), APK 2283.5 KB + AAB 3819.1 KB, R8 + lintVital OK.

Замечание не-блокер: AC-G4 — флейк по системным часам под CPU-нагрузкой; рекомендовать в следующей фиче инжектируемый таймер.

Статус сборки: [OK]. STATE.md → READY_FOR_QA, следующий: Кузьмич (qa-engineer).