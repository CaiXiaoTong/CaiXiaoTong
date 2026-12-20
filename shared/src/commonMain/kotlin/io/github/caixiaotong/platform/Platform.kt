package io.github.caixiaotong.platform

expect val isIosPlatform: Boolean
expect val platformName: String
internal expect fun iosSystemVersion(): String?
