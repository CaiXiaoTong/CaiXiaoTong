package io.github.caixiaotong.platform

actual val isIosPlatform: Boolean = false
actual val platformName: String = "Android"
internal actual fun iosSystemVersion(): String? = null
