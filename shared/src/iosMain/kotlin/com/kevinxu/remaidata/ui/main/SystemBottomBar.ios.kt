package com.kevinxu.remaidata.ui.main

import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.ExperimentalComposeUiApi
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.platform.LocalWindowInfo
import androidx.compose.ui.viewinterop.UIKitInteropInteractionMode
import androidx.compose.ui.viewinterop.UIKitInteropProperties
import androidx.compose.ui.viewinterop.UIKitView
import com.kevinxu.remaidata.ui.theme.Mai
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.readValue
import kotlinx.cinterop.useContents
import platform.CoreGraphics.CGRectMake
import platform.CoreGraphics.CGRectZero
import platform.UIKit.UIColor
import platform.UIKit.UIDevice
import platform.UIKit.UIImage
import platform.UIKit.UITabBar
import platform.UIKit.UITabBarDelegateProtocol
import platform.UIKit.UITabBarItem
import platform.UIKit.UIUserInterfaceStyle
import platform.UIKit.UIView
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
    val screenWidth = LocalWindowInfo.current.containerDpSize.width.value.toDouble()
    UIKitView(
        factory = {
            val bar = UITabBar()
            bar.setItems(Tab.entries.map { UITabBarItem(it.title, UIImage.systemImageNamed(it.symbol), it.ordinal.toLong()) })
            bar.setDelegate(delegate)
            TabBarHolder(bar)
        },
        modifier = modifier,
        update = { holder ->
            holder.barWidth = screenWidth
            val bar = holder.bar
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

/**
 * Lays out the [bar] as wide as the screen, on which its looks depend, but may be narrower itself: just as wide as
 * what is drawn of the bar, so that the page can still be touched beside it.
 */
@OptIn(ExperimentalForeignApi::class)
private class TabBarHolder(val bar: UITabBar) : UIView(CGRectZero.readValue()) {
    var barWidth = 0.0
        set(value) {
            if (field != value) setNeedsLayout()
            field = value
        }

    init {
        addSubview(bar)
    }

    override fun layoutSubviews() {
        super.layoutSubviews()
        bounds.useContents { bar.setFrame(CGRectMake((size.width - barWidth) / 2, 0.0, barWidth, size.height)) }
    }
}

private class TabBarDelegate(private val onSelect: (Tab) -> Unit) : NSObject(), UITabBarDelegateProtocol {
    override fun tabBar(tabBar: UITabBar, didSelectItem: UITabBarItem) = onSelect(Tab.entries[didSelectItem.tag.toInt()])
}

private val Tab.symbol: String
    get() = when (this) {
        Tab.Home -> "house.fill"
        Tab.Songs -> "opticaldisc.fill"
        Tab.Tools -> "square.grid.2x2.fill"
        Tab.Settings -> "slider.horizontal.3"
    }

private fun Color.toUIColor() =
    UIColor(red = red.toDouble(), green = green.toDouble(), blue = blue.toDouble(), alpha = alpha.toDouble())
