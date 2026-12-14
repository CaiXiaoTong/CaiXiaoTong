package io.github.caixiaotong.data.life

import io.github.caixiaotong.platform.PlatformContext
import io.github.caixiaotong.platform.createSecureKeyValueStore

internal actual fun createHellobikeIdentityStore(context: PlatformContext): HellobikeIdentityStore {
    val store = createSecureKeyValueStore(
        context,
        "hellobike_client_identity",
        "caixiaotong.hellobike.id.v1",
    )
    return object : HellobikeIdentityStore {
        override fun read(): String? = store.readString("ssid")
        override fun write(value: String) {
            store.writeStrings(mapOf("ssid" to value))
        }
    }
}
