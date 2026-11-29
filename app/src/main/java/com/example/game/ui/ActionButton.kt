package com.example.game.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.material3.Button
import androidx.compose.material3.ButtonDefaults
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.scale
import androidx.compose.ui.platform.testTag

/**
 * Кнопка действия с анимацией
 * @param text Текст кнопки
 * @param onClick Обработчик клика
 * @param enabled Доступность кнопки
 */
@Composable
fun ActionButton(
    text: String,
    onClick: () -> Unit,
    enabled: Boolean,
    modifier: Modifier = Modifier,
    testTag: String? = null
) {
    val scale = remember { Animatable(if (enabled) 1f else 0.8f) }

    LaunchedEffect(enabled) {
        scale.animateTo(
            targetValue = if (enabled) 1f else 0.8f,
            animationSpec = tween(durationMillis = 100)
        )
    }

    Button(
        onClick = onClick,
        enabled = enabled,
        modifier = modifier
            .fillMaxWidth()
            .scale(scale.value)
            .then(if (testTag != null) Modifier.testTag(testTag) else Modifier),
        colors = ButtonDefaults.buttonColors(
            containerColor = MaterialTheme.colorScheme.primary,
            contentColor = MaterialTheme.colorScheme.onPrimary
        )
    ) {
        Text(text = text)
    }
}
