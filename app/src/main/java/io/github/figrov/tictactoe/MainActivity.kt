package io.github.figrov.tictactoe

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import io.github.figrov.tictactoe.data.AndroidSoundPlayer
import io.github.figrov.tictactoe.data.SharedPreferencesGiftPrefs
import io.github.figrov.tictactoe.data.SharedPreferencesRatingStorage
import io.github.figrov.tictactoe.data.SharedPreferencesSoundPreferences
import io.github.figrov.tictactoe.presentation.CampaignViewModel
import io.github.figrov.tictactoe.ui.CampaignScreen
import io.github.figrov.tictactoe.ui.theme.TicTacToeTheme

class MainActivity : ComponentActivity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        // FEAT-08 (SPEC §2.1): персистентность рейтинга через SharedPreferences —
        // лучшие очки уровней, поражения, временные метки и окно анти-повтора фраз
        // переживают полный перезапуск приложения. Дубль в SavedStateHandle — поворот экрана.
        CampaignViewModel.ratingStorageProvider = {
            SharedPreferencesRatingStorage(applicationContext)
        }
        // FEAT-09 (SPEC §7.1/§7.3): звук — PCM-тоны кодом через AudioTrack (внешних файлов нет),
        // состояние тумблера — SharedPreferences (переживает перезапуск приложения).
        CampaignViewModel.soundPlayerProvider = { AndroidSoundPlayer() }
        CampaignViewModel.soundPreferencesProvider = {
            SharedPreferencesSoundPreferences(applicationContext)
        }
        // FEAT-14 (SPEC §6.2): персистентность подарков через SharedPreferences (campaign_gift_prefs) —
        // кулдаун/окно/баффы/заряды переживают полный перезапуск; кулдаун НЕ сбрасывается
        // (timestamps абсолютные). adPlayerProvider НЕ прописываем — дефолт VM
        // (SimulatedRewardedAdPlayer с гарантированным REWARD_EARNED) достаточен до
        // появления реального SDK в data/ads/.
        CampaignViewModel.giftPrefsProvider = {
            SharedPreferencesGiftPrefs(applicationContext)
        }
        setContent {
            // FEAT-11 S3 (AC-REL-03): тёмная тема на всё приложение — все диалоги
            // и карты спроектированы под тёмный фон.
            TicTacToeTheme(darkTheme = true) {
                Surface(
                    modifier = Modifier.fillMaxSize(),
                    color = MaterialTheme.colorScheme.background
                ) {
                    CampaignScreen()
                }
            }
        }
    }
}
