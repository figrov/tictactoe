package io.github.figrov.tictactoe.ui

object UiTags {
    const val MODE_PVP = "btn_mode_pvp"
    const val MODE_PVE = "btn_mode_pve"
    const val DIFF_EASY = "btn_diff_easy"
    const val DIFF_MEDIUM = "btn_diff_medium"
    const val DIFF_UNBEATABLE = "btn_diff_unbeatable"
    const val INDICATOR_DIFFICULTY = "indicator_difficulty"

    const val BOARD = "game_board"
    const val CELL_PREFIX = "cell_"
    const val STATUS_TEXT = "status_text"
    const val BTN_NEW_GAME = "btn_new_game"
    const val MODE_SELECTION = "mode_selection"
    const val DIFFICULTY_SELECTION = "difficulty_selection"

    const val SCORE_X = "score_x"
    const val SCORE_O = "score_o"
    const val SCORE_DRAW = "score_draw"
    const val BOT_THINKING_INDICATOR = "bot_thinking_indicator"
    const val BTN_REMATCH = "btn_rematch"
    const val BTN_MENU = "btn_menu"
    const val PVE_SIDE_X = "pve_side_x"
    const val PVE_SIDE_O = "pve_side_o"
    const val SIDE_SELECTION = "side_selection"
    const val BTN_BACK = "btn_back"
    
    // Campaign/FEAT-04 tags
    const val CAMPAIGN_SCREEN = "campaign_screen"
    const val HEARTS_COUNT = "hearts_count"
    const val LIVES_LOST_BADGE = "lives_lost_badge"
    const val LEVELS_PROGRESS = "levels_progress"
    const val LEVEL_NODE_1 = "level_node_1"
    const val LEVEL_NODE_2 = "level_node_2"
    const val LEVEL_NODE_3 = "level_node_3"
    const val LEVEL_NODE_4 = "level_node_4"
    const val LEVEL_NODE_5 = "level_node_5"
    const val LEVEL_NODE_6 = "level_node_6"
    const val LEVEL_NODE_7 = "level_node_7"
    const val BTN_PLAY_CURRENT = "btn_play_current"
    
    // HUD elements
    const val HUD_LIVES_CONTAINER = "hud_lives_container"
    const val HUD_LEVEL_INFO = "hud_level_info"
    
    // Dialog elements
    const val DIALOG_WIN = "dialog_win"
    const val DIALOG_LOSS = "dialog_loss"
    const val DIALOG_DRAW = "dialog_draw"
    const val BTN_TO_MAP = "btn_to_map"
    const val BTN_NEXT_LEVEL = "btn_next_level"

    // FEAT-07 (Гомоку): индикатор масштаба поля 11×11+ в зоне HUD
    const val BOARD_ZOOM_LEVEL = "board_zoom_level"

    // FEAT-08 (SPEC §4.3): рейтинг, кубки, индикатор исчезающих фигур, управление Гомоку.
    // Только дополнение справочника — существующие константы и значения переименовывать запрещено.
    const val BTN_RATING = "btn_rating"
    const val RATING_SCREEN = "rating_screen"
    const val RATING_SCORE = "rating_score"
    const val RATING_PERCENTILE = "rating_percentile"
    const val RATING_QUOTE = "rating_quote"
    const val TROPHY_GOLD = "trophy_gold"
    const val TROPHY_BROKEN_WOOD = "trophy_broken_wood"
    const val FINAL_SCREEN = "final_screen"
    const val FIGURES_COUNTER = "figures_counter"
    const val VANISHING_INDICATOR = "vanishing_indicator"
    const val GOMOKU_PAN_CONTAINER = "gomoku_pan_container"
    const val GOMOKU_ZOOM_CONTROLS = "gomoku_zoom_controls"
    const val GOMOKU_CENTER_BTN = "gomoku_center_btn"
    const val BTN_CLOSE_RATING = "btn_close_rating"
    const val BTN_NEW_CAMPAIGN = "btn_new_campaign"
    const val BTN_ZOOM_OUT = "btn_zoom_out"
    const val BTN_ZOOM_IN = "btn_zoom_in"

    // FEAT-09 (SPEC §9): реестр дополнён — существующие константы и значения НЕ переименованы.
    const val BTN_SOUND_TOGGLE = "btn_sound_toggle"
    const val IC_BROKEN_HEART = "ic_broken_heart"
    const val IC_SAGA_LOCK = "ic_saga_lock"
    const val WIN_BONUS_PLATE = "win_bonus_plate"

    // FEAT-10 (SPEC §3.1/§3.3): диалог имени игрока и блокировки рекордов/истории в рейтинге.
    // Только дополнение справочника — существующие константы и значения переименовывать запрещено.
    const val DIALOG_PLAYER_NAME = "dialog_player_name"
    const val INPUT_PLAYER_NAME = "input_player_name"
    const val BTN_SAVE_NAME = "btn_save_name"
    const val BTN_SKIP_NAME = "btn_skip_name"
    const val RATING_BEST_RECORD = "rating_best_record"

    /** FEAT-13 (SPEC §T3.3): блок «История серий» удалён из модалки рейтинга — тег оставлен в справочнике. */
    @Deprecated("FEAT-13: домик убран")
    const val RATING_HISTORY = "rating_history"

    // FEAT-11 (SPEC §4.4): версия приложения — строка «Версия …» в модалке рейтинга
    // и бейдж «v1.0.N» на карте. Только дополнение справочника.
    const val APP_VERSION = "app_version"

    // FEAT-12 (SPEC §3/§5.4/§6.2): просмотр доски при поражении, резиденция на карте
    // и в модалке рейтинга. Только дополнение справочника — существующие константы
    // и значения переименовывать запрещено (анти-слом контракт Кузьмича/CI).
    const val BTN_INSPECT_BOARD = "btn_inspect_board"

    /** FEAT-13 (SPEC §T3.3): домик с карты-саги удалён — тег оставлен в справочнике (анти-слом CI). */
    @Deprecated("FEAT-13: домик убран")
    const val SAGA_HOUSE = "saga_house"

    /** FEAT-13 (SPEC §T3.3): блок резиденции в модалке рейтинга удалён — тег оставлен в справочнике. */
    @Deprecated("FEAT-13: домик убран")
    const val RATING_HOUSE = "rating_house"

    // FEAT-13 (SPEC §T4.2/§T6.2): карьерная лестница НИИ в модалке рейтинга и нейтральная
    // плашка DrawDialog «Жизни сохранены». Только дополнение справочника — существующие
    // константы и значения переименовывать запрещено (анти-слом контракт Кузьмича/CI).
    const val RATING_CAREER = "rating_career"
    const val DRAW_NEUTRAL_PLATE = "draw_neutral_plate"

    // FEAT-14 (SPEC §12): «Rewarded Gift Box» — ТОЛЬКО дополнение справочника.
    // Существующие константы и значения НЕ переименованы (анти-слом контракт Кузьмича/CI).
    const val BTN_GIFT_BOX = "btn_gift_box"
    const val DIALOG_GIFT_OFFER = "dialog_gift_offer"
    const val BTN_WATCH_AD = "btn_watch_ad"
    const val BTN_DECLINE_GIFT = "btn_decline_gift"
    const val ACTIVE_BUFF_BADGE = "active_buff_badge"
    const val BTN_USE_GIFT_ACTION = "btn_use_gift_action"
    const val BTN_GIFT_OK = "btn_gift_ok"
}
