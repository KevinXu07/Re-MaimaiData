package com.kevinxu.remaidata.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.kevinxu.remaidata.ui.theme.Mai
import platform.UIKit.UIColor
import platform.UIKit.UIDevice
import platform.UIKit.UIImage
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UIUserInterfaceStyle
import platform.darwin.NSObject

internal actual val hasSystemBottomBar: Boolean =
    (UIDevice.currentDevice.systemVersion.substringBefore('.').toIntOrNull() ?: 0) >= 26

@OptIn(ExperimentalComposeUiApi::class)
@Composable
internal actual fun SystemTabBar(selected: Tab, onSelect: (Tab) -> Unit, modifier: Modifier) {
    val p = Mai.palette
    val select by rememberUpdatedState(onSelect)
    // The bar only keeps a weak reference to it.
    val delegate = remember { TabBarDelegate { select(it) } }
    UIKitView(
        factory = {
            UITabBar().apply {
                setItems(Tab.entries.map { UITabBarItem(it.title, UIImage.systemImageNamed(it.symbol), it.ordinal.toLong()) })
                setDelegate(delegate)
            }
        },
        modifier = modifier,
        update = { bar ->
            bar.overrideUserInterfaceStyle =
                if (p.dark) UIUserInterfaceStyle.UIUserInterfaceStyleDark else UIUserInterfaceStyle.UIUserInterfaceStyleLight
            bar.tintColor = p.ink.toUIColor()
            val item = bar.items?.get(selected.ordinal) as? UITabBarItem
            if (bar.selectedItem != item) bar.selectedItem = item
        },
        properties = UIKitInteropProperties(
            interactionMode = UIKitInteropInteractionMode.NonCooperative,
            isNativeAccessibilityEnabled = true,
            // The glass has to lie above the page to show it.
            placedAsOverlay = true,
        ),
    )
}

private class TabBarDelegate(private val onSelect: (Tab) -> Unit) : NSObject(), UITabBarDelegateProtocol {
    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) = onSelect(Tab.entries[didSelectItem.tag.toInt()])
}

private val Tab.symbol: String
    get() = when (this) {
        Tab.Songs -> "opticaldisc.fill"
        Tab.Scores -> "chart.bar.fill"
        Tab.Tools -> "square.grid.2x2.fill"
        Tab.Settings -> "slider.horizontal.3"
    }

private fun Color.toUIColor() =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
