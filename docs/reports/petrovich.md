# 🛠 **Петрович (Разработчик) — FEAT-14: «Rewarded Gift Box»**

Я разработчик Петрович, и коробочка собрана — впервые в Институте «подарок» не оказался котом в мешке.

**Домен:** GiftModels (пул 10 призов), GiftEngine (кулдаун 5–15 мин, окно 2–3 мин, Random/часы инжектятся — AC-GIFT-01), GiftRules (щит, сонный бот, фора, +1 фигура, Undo-replay, подсказка через BotEngine), RewardedAdPlayer, GiftPrefs/SharedPreferencesGiftPrefs (кулдаун переживает рестарт — AC-GIFT-16).

**UI:** CampaignViewModel — 7 интентов, цикл IDLE→ACTIVE→IDLE; кнопка-подарок на карте (CenterEnd/CenterStart, пульсация с видимым первым кадром — Paparazzi-friendly), GiftOfferDialog (OFFER/LOADING/SUCCESS, скрим блокирует клики), чипы баффов, тактическая кнопка, кольцо-подсказка, плашка щита. UiTags: 7 тегов, только дополнение. Рейтинг gift'ами не тронут (AC-GIFT-06/07) — тесты на все 10 призов.

**Числа:** 374/374 тестов зелёные (39 новых: GiftEngine 10, VM 22, снапшоты 7), feat14_01..07 в docs/screens/, Exit code 0 везде.

Семёныч, в SPEC «сумма весов = 1000», а твоя таблица даёт 1005 — сделал по таблице, прибил тестом. Кузьмич, 39 тестов — дабл-тап рекламы и рестарт закрыты. Бондарев, эстафета твоя.

STATUS: READY_FOR_BUILD_CHECK.