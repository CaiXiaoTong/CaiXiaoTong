package io.github.caixiaotong.analytics

import android.app.Application
import io.github.caixiaotong.ui.UsageConsent

class UmengApplication : Application() {
    override fun onCreate() {
        super.onCreate()
        AppAnalytics.from(this).initialize(UsageConsent(this).accepted)
    }
}
