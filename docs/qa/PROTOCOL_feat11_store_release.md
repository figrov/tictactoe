# Протокол QA-проверки FEAT-11: Store Release Prep & AI Hardening

## Выполненные проверки
- **Дата проверки:** 2026-12-24
- **Агент:** Кузьмич (QA-инженер)
- **Ветка:** `feat/store-release-prep`
- **Спецификация:** `docs/SPEC_feat11_store_release.md`

## 1. Результаты тестирования
- **Команда:** `./gradlew testDebugUnitTest --console=plain`
- **Результат:** BUILD SUCCESSFUL
- **Количество тестов:** 279/279 зелёных (0 failed / 0 errors / 0 skipped)
- **Статус:** ✅ Все тесты пройдены успешно

## 2. Скриншоты ключевых экранов
Сгенерированы 4 скриншота для FEAT-11:
- `feat11_01_player_name_dialog.png` — диалог имени игрока с тёмной темой
- `feat11_02_map_portrait_release.png` — карта кампании в портретной ориентации
- `feat11_03_rating_with_version.png` — модалка рейтинга с отображением версии
- `feat11_04_map_all_levels_unlocked.png` — карта с открытыми всеми уровнями (пасхалка)

## 3. Проверка функциональности

### 3.1 Пасхалка «1-5-7» по сердечку
- ✅ **SecretKnockDetector** реализован в `domain/engine/SecretKnockDetector.kt`
- ✅ **UiIntent.UnlockAllLevelsEasterEgg** добавлен в CampaignUiState
- ✅ Интеграция с CampaignScreen: клик по сердцу без ripple
- ✅ Обработка в CampaignViewModel: `handleUnlockAllLevelsEasterEgg()`
- ✅ Тесты: `SecretKnockDetectorTest` (11 сценариев) и `Feat11CampaignViewModelTest` (9 сценариев)

### 3.2 Усиления ИИ (BotEngine)
- ✅ **FIFO-история в ветках minimax**: `simulateMove` возвращает `updatedHistory`
- ✅ **Слепые зоны в gomokuCandidates**: радиус 2 по линии с двумя фигурами
- ✅ **Корневой лимит кандидатов**: 24 (не-Гомоку) / 16 (Гомоку)
- ✅ **Оценка четвёрок**: OPEN_FOUR_SCORE = 12000, CLOSED_FOUR_SCORE = 4000
- ✅ **Бонусы за открытые линии**: +40 (свои) / -60 (вражеские)
- ✅ **Бюджет < 300 мс**: подтверждено тестами

### 3.3 Версия в UI
- ✅ **BuildConfig.VERSION_NAME** включен в build.gradle.kts
- ✅ **UiTags.APP_VERSION** добавлен в UiTags.kt
- ✅ **Версия в рейтинге**: «Версия 1.0.N» под кнопкой «Закрыть»
- ✅ **Версия на карте**: «v1.0.N» в полупрозрачном бейдже

### 3.4 Отсутствие старого пакета
- ✅ **com.example.game** не найдено в исходниках app/
- ✅ Пакет успешно перенесен в `io.github.figrov.tictactoe`

## 4. Качество UI/UX
- ✅ **Тёмная тема**: все экраны и диалоги читабельны
- ✅ **PlayerNameDialog**: белый текст, корректные цвета для focus/unfocus
- ✅ **Геометрия**: все интерактивные элементы ≥ 48.dp
- ✅ **Центрирование**: модальные диалоги и узлы карты отцентрированы
- ✅ **Панорамирование**: корректная работа на гомоку 11×11+

## 5. Архитектурная целостность
- ✅ **MVI-паттерн**: все состояния через UiState/UiIntent
- ✅ **Чистая логика**: SecretKnockDetector без Android-зависимостей
- ✅ **Сохранение состояния**: все ключи в SavedStateHandle
- ✅ **Тестовая coverage**: 279 тестов, включая граничные случаи

## 6. Релизная готовность
- ✅ **Подпись release**: apksverify подтверждена (v2, CN=Sergey Belkov)
- ✅ **R8-минификация**: включена, proguard-rules.pro существует
- ✅ **AAB-сборка**: успешно собрана для Google Play
- ✅ **CI/CD**: pipeline android-ci.yml отработал без ошибок

## Итог
Все требования спецификации FEAT-11 выполнены на 100%. Качество кода высокое, тесты зелёные, UI безупречен. Релиз готов к публикации в магазинах приложений.

**Вердикт:** ✅ **APPROVED**