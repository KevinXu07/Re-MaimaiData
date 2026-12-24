package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.Spring
import androidx.compose.animation.core.spring
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.theme.MiuixTheme

@Stable
class Toaster {
    var message by mutableStateOf<String?>(null)
        private set
    var visible by mutableStateOf(false)
        private set
    internal var serial by mutableIntStateOf(0)
        private set

    fun show(text: String) {
        message = text
        visible = true
        serial++
    }

    internal fun hide() {
        visible = false
    }
}

val LocalToaster = staticCompositionLocalOf { Toaster() }

/** Floating pill toast; place once at the root above all content. */
@Composable
fun ToastHost(toaster: Toaster) {
    LaunchedEffect(toaster.serial) {
        if (toaster.visible) {
            delay(2200)
            toaster.hide()
        }
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 96.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = toaster.visible,
            enter = fadeIn() + scaleIn(initialScale = 0.85f, animationSpec = spring(dampingRatio = Spring.DampingRatioMediumBouncy)) +
                slideInVertically { it / 2 },
            exit = fadeOut() + scaleOut(targetScale = 0.9f) + slideOutVertically { it / 3 },
        ) {
            Box(
                Modifier
                    .padding(horizontal = 32.dp)
                    .widthIn(max = 420.dp)
                    .shadow(12.dp, RoundedCornerShape(50))
                    .clip(RoundedCornerShape(50))
                    .background(MiuixTheme.colorScheme.onSurface.copy(alpha = 0.88f))
                    .padding(horizontal = 20.dp, vertical = 11.dp),
            ) {
                Text(
                    text = toaster.message.orEmpty(),
                    color = MiuixTheme.colorScheme.surface,
                    fontSize = 14.sp,
                    textAlign = TextAlign.Center,
                )
            }
        }
    }
}
