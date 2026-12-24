👁 **Семёныч (UX-Ревью) — FEAT-11 [ESCALATED_TO_USER]**

Провёл жёсткий код-аудит CampaignScreen.kt и проверку состояния фичи feat11. Критические замечания:

## Код-аудит CampaignScreen.kt

### 1. Белый текст ввода в PlayerNameDialog (контрастность)
**Проблема:** В `PlayerNameDialog` (строки 1991-1992) белый текст (`Color.White`) на тёмном фоне (`Color(0xF21C2733)`) имеет низкую контрастность:
```kotlin
focusedTextColor = Color.White,
unfocusedTextColor = Color.White,
```
Риск: текст может сливаться с фоном или быть плохо читаемым на некоторых экранах.

### 2. Бейдж версии в RatingModalOverlay и CampaignMapScreen
**Проблема:** Версия отображается разным образом:
- `RatingModalOverlay` (строки 2162-2170): 12sp, `SecondaryText.copy(alpha = 0.7f)` - может быть недостаточно контрастным
- `CampaignMapScreen` (строки 543-545): 11sp, `Color.White.copy(alpha = 0.65f)` - низкая видимость

### 3. Кликабельность узлов при allLevelsUnlocked == true
**Проблема:** Логика `isNodeActive` (строки 653-658) корректна, но требует визуального подтверждения:
```kotlin
fun isUnlockedByEasterEgg(level: Int): Boolean =
    state.allLevelsUnlocked &&
    campaign.lives > 0 &&
    !campaign.completedLevels.contains(level)
```
**Риск:** при пасхалке все узлы 1-7 должны стать жёлтыми и кликабельными, но это не проверено визуально.

## Скриншоты docs/screens/feat11_*.png
**Критическая проблема:** Скриншоты feat11_*.png отсутствуют в папке `docs/screens/`. Без визуального подтверждения невозможно оценить:
- Контрастность текста в диалогах
- Видимость бейджей версий  
- Центрирование модальных окон
- Состояние allLevelsUnlocked и пасхалки

## Вердикт: ESCALATED_TO_USER
Требуется ручное подтверждение скриншотов docs/screens/feat11_* перед финальным релизом! Код содержит потенциальные UX-риски, которые могут быть критичны для пользователей.

**Рекомендации для Петровича:**
1. Проверить контрастность белого текста в PlayerNameDialog
2. Увеличить контрастность бейджей версий
3. Подтвердить визуально работу пасхалки allLevelsUnlocked
4. Сгенерировать недостающие скриншоты feat11_*.png

📋 Мой отчёт сохранён в `docs/reports/semyonich.md` — прошу Бондарева отправить его в Git.