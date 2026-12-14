package io.github.caixiaotong.ui

import android.content.Context
import android.content.SharedPreferences
import io.github.caixiaotong.analytics.AnalyticsFixtures
import io.github.caixiaotong.data.*
import kotlinx.coroutines.*
import java.util.WeakHashMap

private val preferences = WeakHashMap<Context, AppPreferencesRepository>()
internal fun testPreferences(context: Context): AppPreferencesRepository = preferences.getOrPut(context.applicationContext) {
    appPreferencesRepositoryFixture(MemoryPreferences(), CoroutineScope(SupervisorJob() + Dispatchers.Unconfined))
}
internal fun themeSettingsFixture(context: Context) = ThemeSettings(testPreferences(context))
internal fun themeSettingsFixture(repository: AppPreferencesRepository) = ThemeSettings(repository)
internal fun usageConsentFixture(context: Context) = UsageConsent(io.github.caixiaotong.platform.PlatformContext(context),
    UsageNotice.hash, context.getSharedPreferences("encrypted_account", Context.MODE_PRIVATE).contains("credentials"),
    AnalyticsFixtures.from(context)::revoke)
internal fun usageConsentFixture(prefs: SharedPreferences, hash: String, previousLogin: Boolean = false, onRevoked: () -> Unit = {}) =
    UsageConsent(usageConsentStorage(prefs), hash, previousLogin, onRevoked)
