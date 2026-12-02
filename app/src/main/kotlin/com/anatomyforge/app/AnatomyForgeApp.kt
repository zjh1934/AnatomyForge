package com.anatomyforge.app

import android.app.Application
import com.anatomyforge.logging.AppLog
import com.anatomyforge.logging.LogConfig
import com.anatomyforge.logging.LogScheduler
import com.anatomyforge.logging.TokenStore
import dagger.hilt.android.HiltAndroidApp

/** 一进来就把日志装好，之前填过令牌就接着按节奏上传。 */
@HiltAndroidApp
class AnatomyForgeApp : Application() {
    override fun onCreate() {
        super.onCreate()
        AppLog.install(this)
        if (TokenStore(this).isEnabled()) LogScheduler.enable(this)
        AppLog.i("层见启动 · ${LogConfig.deviceLabel()}")
    }
}
