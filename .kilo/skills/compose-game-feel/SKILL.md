---
name: compose-game-feel
description: Проектный стандарт тактильности, микро-анимаций, концентрической геометрии и совместимости с Paparazzi для игры TicTacToe.
---

# Compose Game Feel — Project Standard (TicTacToe)

1. **Связка скиллов:** При проектировании и вёрстке UI применяй принципы `make-interfaces-feel-better` (пружинное сжатие `0.96f` при тапе, концентрические скругления `outerRadius = innerRadius + padding`, табличные цифры `fontFeatureSettings = "tnum"`), `ui-ux-pro-max` (эргономика одной руки, контраст WCAG, `WindowInsets`, TalkBack `semantics`) и `anti-ui-slop`.
2. **Haptic & Reduce Motion:** Используй `LocalHapticFeedback.current` для кликов/победы и проверяй системный `Settings.Global.ANIMATOR_DURATION_SCALE` (при `0f` используй `snap()`).
3. **Совместимость с Paparazzi-скриншотами:** Не задавай `alpha = 0f` или `scale = 0f` на старте композиции в `ScreenSnapshotsTest`, иначе элементы будут невидимы на статичных снимках.
4. **Кодировка:** Все файлы сохраняй строго в UTF-8 без BOM с окончаниями строк LF.