package io.github.caixiaotong.data

import io.github.caixiaotong.platform.PlatformContext

internal expect fun isAvatarSource(uri: String): Boolean

expect class AvatarDecoder(context: PlatformContext) {
    fun readBytes(uri: String): ByteArray
    fun retain(uri: String)
    fun release(uri: String)
}
