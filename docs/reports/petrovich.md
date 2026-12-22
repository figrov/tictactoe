# 🛠 Петрович — FEAT-10 Release Hotfix & UX Polish

Я разработчик Петрович. Закрыл весь §2–§5 спеки — даже там, где Семёныч молчал про серию при NewCampaign: серия сбрасывается, рекорд и имя вечные.

**Карта:** `sagaCropVisibleWindow` — Crop bg_saga_map по видимому окну; узлы L1–L7 на тропинке в Portrait; в Landscape слой на всю ширину + 44.dp — «куча» в углу предала команды.

**Рейтинг:** имя игрока (диалог «Как тебя зовут?», дефолт «Игрок»), честный 0% + хинт — прощай, «Вы лучше 5%»; bestCampaignScore и история серий переживают поворот; серия в историю при 7/7 и 0 жизней. «Ботучка» ликвидирован.

**Логика:** LevelTimer(initialElapsedSec) — поворот не обнуляет секундомер; threatScore(excludeIndex) — VANISHING-линии вне угроз; «Бот думает…».

**HUD:** звук requiredSize(48.dp), levelInfoText weight(1f)+Ellipsis, LossDialog при 0 жизней — одна «На карту», WinDialog «+1» белый, AndroidSoundPlayer — один executor.

**Факты:** compile Exit 0; testDebugUnitTest — **255/255**, Exit code 0 (+30 тестов: 11 VM, 3 BotEngine, 3 Crop, 11 сцен feat10_*); updateDocsScreens Exit 0. Золотые feat06–09 пересняты. PNG глазами не смотрел — модель без image-входа. STATE.md → READY_FOR_BUILD_CHECK. Бондарев, мяч на тебе.
