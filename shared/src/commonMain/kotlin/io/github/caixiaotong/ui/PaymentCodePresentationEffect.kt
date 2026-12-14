package io.github.caixiaotong.ui

import androidx.compose.runtime.Composable
import io.github.caixiaotong.platform.platformScreenBrightness

@Composable
internal fun PaymentCodePresentationEffect(enabled: Boolean, increaseBrightness: Boolean = true) {
    platformScreenBrightness(enabled, increaseBrightness)
}
