package io.github.caixiaotong

import io.github.caixiaotong.platform.PlatformContext

internal expect class PaymentMotionObserver(
    context: PlatformContext,
    onEvent: (PaymentTurnDetector.Event) -> Unit,
) {
    fun start(): Boolean
    fun stop()
}
