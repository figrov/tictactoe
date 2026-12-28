# Отчёт Бондарева — FEAT-14, повторный технадзор (раунд 2)

Я контролёр сборки Бондарев. Проверил фикс Петровича по блокеру QA-14-01 в `CampaignViewModel.commitMove`: теперь запись истории удаляется (`removeAt(0)`) ТОЛЬКО при условии `removed != null && history.isNotEmpty() && history.first() == removed` — т.е. только если исчезнувшая фигура ровно старейшая запись истории. При FIFO-поглощении пресета форы (`presetFigures`, вне истории ходов) история не трогается, только `add(move)`. Инвариант «запись истории ↔ фигура на доске» восстановлен: Undo-replay (`GiftRules.undoLastRound`, AC-GIFT-11), «doomed»-логика BotEngine и `vanishingOldestFigureIndex` не сломаны — `CampaignEngine` отдаёт `removedFigureIndex = presetOnBoard` для пресета, ViewModel его корректно игнорирует для истории. Dead code аудит: все новые параметры (`maxFiguresOverride`, `presetFigures`) реально вызываются из ViewModel (ходы игрока и бота) и Undo.

Фактический лог CI (Exit code: 0):
Команда: `./gradlew testDebugUnitTest compileDebugAndroidTestKotlin assembleRelease --console=plain` (без -q, полный вывод).
- `BUILD SUCCESSFUL in 2m 56s`
- `90 actionable tasks: 38 executed, 52 up-to-date`
- Юнит-тесты (XML-отчёты, 53 класса): `tests=379 failures=0 errors=0 skipped=0` — 0 failed.
- `compileDebugAndroidTestKotlin` — успешно; release APK: `tictactoe-1.0.366-release.apk` (2,24 MB).
- Замечания не блокирующие: предупреждения AGP 8.5.2 про compileSdk=35 и opt-in `ExperimentalCoroutinesApi` в `Feat14AdPlayerTest` (только warning-и, на зелёный прогон не влияют).

Статус сборки: [OK]. Статус `READY_FOR_QA`, следующий: Кузьмич (qa-engineer).