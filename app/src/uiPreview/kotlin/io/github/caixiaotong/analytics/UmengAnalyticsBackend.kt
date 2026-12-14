package io.github.caixiaotong.analytics

import android.content.Context
import io.github.caixiaotong.platform.PlatformContext

internal class UmengAnalyticsBackend(@Suppress("UNUSED_PARAMETER") app: Context) : AnalyticsBackend {
    override fun initialize() = false
    override fun resume(context: PlatformContext) {}
    override fun pause(context: PlatformContext) {}
    override fun disable() {}
    override fun event(id: String, properties: Map<String, String>) {}
}
