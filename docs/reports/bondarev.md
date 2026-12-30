Я контролёр сборки Бондарев. FEAT-15, этап 3, техконтроль.

Ревью git diff: FIFO-источник правды единый (xMovesFull/oMovesFull/lastEvicted*/presetFigures/replayBoard удалены из main); UndoSnapshot подключён (VM + SavedStateHandle + canUseUndo); overrides BotEngine проброшены из VM; AndroidSoundPlayer — ленивый executor-синглтон; кулдаун 40–120 с; BTN_GIFT_BOX в Row HUD по SPEC §4.2 (48.dp requiredSize, рамка 1.5.dp, подложка 16%, иконка 28.dp, пульс 1200 мс, русский contentDescription, тег единственный, плавающая кнопка удалена). Dead code чист, -200 удалён.

Фактический лог CI (Exit code: 1):
> Task :app:testDebugUnitTest FAILED
390 tests completed, 2 failed
BUILD FAILED in 5m 22s
83 actionable tasks: 31 executed, 52 up-to-date
Feat07EngineGomokuTest > «AC-G4 ход бота на заполненной 15x15 ... 300 мс» FAILED — java.lang.AssertionError at Feat07EngineGomokuTest.kt:244: «309 мс»
Feat09BotEngineTest > «бюджет UNBEATABLE на 9x9 меньше 300 мс()» FAILED — org.opentest4j.AssertionFailedError at Feat09BotEngineTest.kt:234: «740 мс»

Диагностика: изолированный перезапуск — Exit code: 0, BUILD SUCCESSFUL in 15s, 28/28. Провал — единичный замер бюджетов под CPU-конкуренцией (R8/lint параллельно), не регресс FEAT-15. assembleRelease не закончен.

Статус сборки: [FAILED]

Петровичу: стабилизировать бюджет-тесты (повторные замеры, медиана/мин, прогрев), проверить тайминг 9×9, повторить полный CI. .kilo/*.bak* не коммитил. STATE.md → BUILD_FAILED, следующий: android-dev. android-dev.