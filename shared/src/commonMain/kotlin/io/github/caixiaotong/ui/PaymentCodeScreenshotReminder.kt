package io.github.caixiaotong.ui

import androidx.compose.runtime.Composable
import io.github.caixiaotong.platform.platformScreenshotReminder

@Composable
internal fun PaymentCodeScreenshotEffect(enabled: Boolean, onScreenshot: () -> Unit) {
    platformScreenshotReminder(active = enabled, onScreenshot = onScreenshot)
}
