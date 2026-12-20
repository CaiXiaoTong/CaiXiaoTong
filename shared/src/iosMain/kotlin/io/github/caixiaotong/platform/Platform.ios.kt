package io.github.caixiaotong.platform

actual val isIosPlatform: Boolean = true
actual val platformName: String = "iOS"
internal actual fun iosSystemVersion(): String? = platform.UIKit.UIDevice.currentDevice.systemVersion
