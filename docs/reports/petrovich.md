🛠 **Петрович (Разработчик) — FEAT-03: Scoreboard, Quick Rematch, Side Selection & App Icon**

Я разработчик Петрович, принял эстафету от Семёныча и довёл FEAT-03 до состояния, где Бондарев может включать технадзор, а не скорую помощь. Спека `docs/SPEC_scoreboard_rematch.md` закрыта по ключевым AC: счёт серии, рематч, выбор стороны в PvE, иконка лаунчера, UX-полировка.

**Что сделано:**
- **Иконка/ресурсы:** adaptive launcher `drawable/ic_launcher_background.xml` (`#101820`), `ic_launcher_foreground.xml` (жёлтый X `#FEE715`, голубой O `#4FC3F7`, safe zone), `mipmap-anydpi-v26/ic_launcher*.xml`, `AndroidManifest` на `@mipmap/ic_launcher`/`round`, `strings.xml`: «Крестики-нолики».
- **Логика/MVI:** `BotEngine.chooseMove(..., botPlayer)` играет за X и O (Easy/Medium/Unbeatable, depth-aware minimax). `GameUiState` получил `playerSide`, `xWins/oWins/draws`, derived `botPlayer/isBotThinking/showSideSelection/isGameOver`. `UiIntent`: `SelectSide`, `Rematch`, `BackToMenu`, `BackToModeSelection`. `GameViewModel` сохраняет score/side/lock в `SavedStateHandle`, делает первый ход бота при стороне O и при рематче O, восстанавливает отложенный ход через `resumePendingBotMoveIfNeeded()`. `Rematch` сохраняет режим/сложность/сторону/счёт, `BackToMenu` обнуляет серию.
- **UI/UX:** scoreboard с `tnum`, «Бот думает…» + индикатор, «Назад», «Сыграть ещё», «В меню», `heightIn(48.dp)`, press scale `0.96f`, haptic, TalkBack `contentDescription`/liveRegion. `UiTags` расширен только новыми константами, старые сохранены.

**Проверки:** `compileDebugUnitTestKotlin -q` EXIT 0, `testDebugUnitTest -q` EXIT 0 по XML (32 tests, 0 failures, 0 errors: BotEngine 13, Example 1, GameViewModel 16, ScreenSnapshots 2), `compileDebugKotlin -q` EXIT 0, `updateDocsScreens -q` EXIT 0 (36 PNG в `docs/screens/`). Бондарев, принимай на build-check; Кузьмич, скриншоты уже тёплые.
