package io.github.caixiaotong.data.life

import android.content.Context
import io.github.caixiaotong.platform.PlatformContext

internal actual fun createHellobikeIdentityStore(context: PlatformContext): HellobikeIdentityStore =
    object : HellobikeIdentityStore {
        private val preferences = context.androidContext.applicationContext
            .getSharedPreferences("hellobike_client_identity", Context.MODE_PRIVATE)

        override fun read(): String? = preferences.getString("ssid", null)

        override fun write(value: String) {
            preferences.edit().putString("ssid", value).apply()
        }
    }
