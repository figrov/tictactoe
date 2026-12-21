package com.example.game

import android.os.Bundle
import androidx.activity.ComponentActivity
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Surface
import androidx.compose.ui.Modifier
import com.example.game.data.AndroidSoundPlayer
import com.example.game.data.SharedPreferencesRatingStorage
import com.example.game.data.SharedPreferencesSoundPreferences
import com.example.game.presentation.CampaignViewModel
import com.example.game.ui.CampaignScreen
import com.example.game.ui.theme.TicTacToeTheme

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
        setContent {
            TicTacToeTheme {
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
