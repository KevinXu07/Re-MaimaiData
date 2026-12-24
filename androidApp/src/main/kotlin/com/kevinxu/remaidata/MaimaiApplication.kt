package com.kevinxu.remaidata

import android.app.Application
import com.kevinxu.remaidata.platform.AndroidPlatform

class MaimaiApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AndroidPlatform.init(this)
    }
}
