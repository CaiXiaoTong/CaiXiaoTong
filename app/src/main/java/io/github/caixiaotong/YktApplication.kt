package io.github.caixiaotong

import android.app.Application
import io.github.caixiaotong.analytics.AppAnalytics
import io.github.caixiaotong.data.RetiredStorageCleanup
import io.github.caixiaotong.di.ApplicationScope
import io.github.caixiaotong.ui.UsageConsent
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.launch
import javax.inject.Inject

@HiltAndroidApp
class YktApplication : Application() {
    @Inject internal lateinit var analytics: AppAnalytics
    @Inject internal lateinit var consent: UsageConsent
    @Inject @ApplicationScope internal lateinit var applicationScope: CoroutineScope
    @Inject internal lateinit var retiredStorage: RetiredStorageCleanup
    override fun onCreate() {
        super.onCreate()
        // Providers only construct dependencies; cold-start authorization still controls SDK initialization.
        analytics.initialize(consent.accepted)
        applicationScope.launch(Dispatchers.IO) { retiredStorage.cleanUp() }
    }
}
