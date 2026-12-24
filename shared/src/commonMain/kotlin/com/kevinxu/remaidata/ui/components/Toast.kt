package com.kevinxu.remaidata.ui.components

import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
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
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.coroutines.delay
import top.yukonga.miuix.kmp.basic.Text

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

/** Short message above the floating bar; place once at the root above all content. */
@Composable
fun ToastHost(toaster: Toaster) {
    LaunchedEffect(toaster.serial) {
        if (toaster.visible) {
            delay(2200)
            toaster.hide()
        }
    }
    Box(Modifier.fillMaxSize().navigationBarsPadding().padding(bottom = 92.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(
            visible = toaster.visible,
            enter = fadeIn(tween(160)) + slideInVertically(tween(220)) { it / 2 },
            exit = fadeOut(tween(160)),
        ) {
            Text(
                text = toaster.message.orEmpty(),
                color = Mai.palette.page,
                fontSize = 14.sp,
                modifier = Modifier
                    .padding(horizontal = PageMargin)
                    .widthIn(max = 480.dp)
                    .fillMaxWidth()
                    .clip(RoundedCornerShape(8.dp))
                    .background(Mai.palette.ink)
                    .padding(horizontal = 16.dp, vertical = 13.dp),
            )
        }
    }
}
