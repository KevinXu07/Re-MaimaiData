package com.kevinxu.remaidata

import androidx.compose.ui.window.ComposeUIViewController
import com.kevinxu.remaidata.ui.App
import platform.Foundation.NSBundle
import platform.UIKit.UIViewController

@Suppress("unused", "FunctionName") // Called from Swift.
fun MainViewController(): UIViewController = ComposeUIViewController {
    val version = NSBundle.mainBundle.infoDictionary?.get("CFBundleShortVersionString") as? String
    App(appVersion = version ?: "")
}
