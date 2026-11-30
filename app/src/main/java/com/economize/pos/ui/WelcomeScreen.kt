package com.economize.pos.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.*
import androidx.compose.material3.*
import androidx.compose.runtime.*
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.window.Dialog
import androidx.compose.ui.window.DialogProperties
import com.economize.pos.R
import kotlin.math.sin

@Composable
fun WelcomeScreen(onFinished: () -> Unit) {
    val elapsed = remember { Animatable(0f) }
    val finish by rememberUpdatedState(onFinished)
    val name = s(R.string.app_name)
    LaunchedEffect(Unit) {
        elapsed.animateTo(930f, tween(durationMillis = 930, easing = LinearEasing))
        finish()
    }
    Dialog(onDismissRequest = onFinished, properties = DialogProperties(usePlatformDefaultWidth = false)) {
        BrandTheme(palette.first(), "system") {
            Surface(Modifier.fillMaxSize()) {
                Box(contentAlignment = Alignment.Center) {
                    Row(Modifier.clearAndSetSemantics { contentDescription = name }) {
                        name.forEachIndexed { index, letter ->
                            val progress = ((elapsed.value - index * 48f) / 390f).coerceIn(0f, 1f)
                            val scale = 0.76f + 0.24f * progress + 0.20f * sin(Math.PI * progress).toFloat()
                            Text(letter.toString(), Modifier.graphicsLayer {
                                alpha = (progress * 3).coerceAtMost(1f)
                                scaleX = scale
                                scaleY = scale
                                translationY = (1f - scale) * size.height
                            }, style = MaterialTheme.typography.displayMedium, color = MaterialTheme.colorScheme.primary)
                        }
                    }
                }
            }
        }
    }
}
