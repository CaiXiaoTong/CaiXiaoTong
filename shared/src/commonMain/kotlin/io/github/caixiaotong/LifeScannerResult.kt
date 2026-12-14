package io.github.caixiaotong

import androidx.compose.runtime.saveable.Saver
import io.github.caixiaotong.data.life.DeviceScanRoute
import io.github.caixiaotong.data.life.LifeProvider
import io.github.caixiaotong.data.life.UnifiedDeviceCode
import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

@Serializable
data class LifeScannerResult(val raw: String, val manualProvider: LifeProvider? = null) {
    fun route(): DeviceScanRoute? = if (manualProvider == null) UnifiedDeviceCode.identify(raw)
        else UnifiedDeviceCode.identifyManual(raw, manualProvider)

    companion object {
        internal val StateSaver = Saver<LifeScannerResult?, String>(
            save = { it?.let { result -> Json.encodeToString(result) } ?: "" },
            restore = { runCatching { Json.decodeFromString<LifeScannerResult>(it) }.getOrNull() },
        )
    }
}
