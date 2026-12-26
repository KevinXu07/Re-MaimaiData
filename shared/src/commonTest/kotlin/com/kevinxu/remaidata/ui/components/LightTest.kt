package com.kevinxu.remaidata.ui.components

import androidx.compose.ui.graphics.Color
import com.kevinxu.remaidata.ui.theme.DarkPalette
import com.kevinxu.remaidata.ui.theme.LightPalette
import kotlin.test.Test
import kotlin.test.assertTrue

class LightTest {
    @Test
    fun anyColourOfAPictureCanBeReadOnEitherPage() {
        val colors = (0 until 360 step 15).flatMap { hue -> listOf(0f, 0.4f, 1f).flatMap { s -> listOf(0f, 0.5f, 1f).map { Color.hsl(hue.toFloat(), s, it) } } }
        for (color in colors) {
            assertTrue(contrast(color.readableOn(LightPalette.page), LightPalette.page) >= 3.2f, "$color on the light page")
            assertTrue(contrast(color.readableOn(DarkPalette.page), DarkPalette.page) >= 6f, "$color on the dark page")
        }
    }

    @Test
    fun theHueStays() {
        val orange = Color.hsl(30f, 1f, 0.5f)
        for (page in listOf(LightPalette.page, DarkPalette.page)) {
            val read = orange.readableOn(page)
            assertTrue(read.red > read.green && read.green > read.blue, "$read")
        }
    }
}
