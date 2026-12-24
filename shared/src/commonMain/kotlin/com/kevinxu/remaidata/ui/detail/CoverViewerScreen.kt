package com.kevinxu.remaidata.ui.detail

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.detectTransformGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.aspectRatio
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.navigationBarsPadding
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.statusBarsPadding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.onSizeChanged
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.kevinxu.remaidata.LocalAppGraph
import com.kevinxu.remaidata.ui.components.SongCover
import com.kevinxu.remaidata.ui.navigation.LocalNavigator
import kotlinx.coroutines.launch
import top.yukonga.miuix.kmp.basic.Icon
import top.yukonga.miuix.kmp.basic.IconButton
import top.yukonga.miuix.kmp.basic.Text
import top.yukonga.miuix.kmp.icon.MiuixIcons
import top.yukonga.miuix.kmp.icon.extended.Close

@Composable
fun CoverViewerScreen(songId: Int) {
    val graph = LocalAppGraph.current
    val navigator = LocalNavigator.current
    val library by graph.songs.library.collectAsStateWithLifecycle()
    val song = library?.byId?.get(songId)
    val scope = rememberCoroutineScope()
    val scale = remember { Animatable(1f) }
    val offset = remember { Animatable(Offset.Zero, Offset.VectorConverter) }
    var viewport by remember { mutableStateOf(IntSize.Zero) }

    /** Keeps the (square, full-width) jacket covering the viewport, or centered on an axis where it fits. */
    fun clampPan(pan: Offset, zoom: Float): Offset {
        val side = viewport.width * zoom
        val maxX = ((side - viewport.width) / 2).coerceAtLeast(0f)
        val maxY = ((side - viewport.height) / 2).coerceAtLeast(0f)
        return Offset(pan.x.coerceIn(-maxX, maxX), pan.y.coerceIn(-maxY, maxY))
    }

    Box(
        Modifier
            .fillMaxSize()
            .background(Color.Black)
            .onSizeChanged { viewport = it }
            .pointerInput(Unit) {
                detectTapGestures(
                    onDoubleTap = {
                        scope.launch {
                            val target = if (scale.value > 1.2f) 1f else 2.5f
                            launch { scale.animateTo(target, spring(dampingRatio = 0.8f, stiffness = 300f)) }
                            offset.animateTo(Offset.Zero, spring(dampingRatio = 0.8f, stiffness = 300f))
                        }
                    },
                )
            }
            .pointerInput(Unit) {
                detectTransformGestures { _, pan, zoom, _ ->
                    scope.launch {
                        val newScale = (scale.value * zoom).coerceIn(1f, 5f)
                        scale.snapTo(newScale)
                        offset.snapTo(clampPan(offset.value + pan, newScale))
                    }
                }
            },
        contentAlignment = Alignment.Center,
    ) {
        if (song != null) {
            Column(horizontalAlignment = Alignment.CenterHorizontally) {
                SongCover(
                    song = song,
                    large = true,
                    cornerRadius = 0.dp,
                    modifier = Modifier
                        .fillMaxWidth()
                        .aspectRatio(1f)
                        .graphicsLayer {
                            scaleX = scale.value
                            scaleY = scale.value
                            translationX = offset.value.x
                            translationY = offset.value.y
                        },
                )
            }
            Text(
                text = song.title,
                color = Color.White.copy(alpha = 0.85f),
                fontSize = 15.sp,
                fontWeight = FontWeight.Medium,
                textAlign = TextAlign.Center,
                modifier = Modifier
                    .align(Alignment.BottomCenter)
                    .navigationBarsPadding()
                    .padding(horizontal = 32.dp, vertical = 28.dp)
                    // Fades out while zooming in, when the jacket slides underneath.
                    .graphicsLayer { alpha = (1f - (scale.value - 1f) * 4f).coerceIn(0f, 1f) },
            )
        }
        IconButton(
            onClick = { navigator.pop() },
            modifier = Modifier.align(Alignment.TopEnd).statusBarsPadding().padding(16.dp),
            backgroundColor = Color.White.copy(alpha = 0.14f),
        ) {
            Icon(MiuixIcons.Close, contentDescription = "关闭", tint = Color.White)
        }
    }
}
