package io.github.caixiaotong.data

import io.github.caixiaotong.platform.AppDirectories
import io.github.caixiaotong.platform.PlatformContext
import io.github.caixiaotong.platform.createAppDirectories
import io.github.caixiaotong.platform.platformDeleteAtomicFile
import io.github.caixiaotong.platform.platformReadAtomicBytes
import io.github.caixiaotong.platform.platformWriteAtomicBytes
import io.github.caixiaotong.platform.sha256Hex
import io.github.caixiaotong.platform.validateStoredAvatarBytes
import kotlinx.atomicfu.locks.SynchronizedObject
import kotlinx.atomicfu.locks.synchronized
import okio.Path

/** User-chosen images are settings, separate from disposable network snapshots. */
internal class LocalAvatarStore(private val dirs: AppDirectories) : SynchronizedObject() {
    constructor(context: PlatformContext) : this(createAppDirectories(context))

    private val directory: Path get() = dirs.protectedDir / "avatars-v1"

    private fun file(owner: String): Path {
        require(owner.isNotBlank())
        return directory / "${sha256Hex(owner)}.webp"
    }

    fun read(owner: String): ByteArray? = synchronized(this) {
        val target = file(owner)
        val bytes = platformReadAtomicBytes(target, MaxBytes) ?: return@synchronized null
        if (validateStoredAvatarBytes(bytes, MaxBytes)) {
            bytes
        } else {
            platformDeleteAtomicFile(target)
            null
        }
    }

    fun write(owner: String, bytes: ByteArray, checkActive: () -> Unit = {}) = synchronized(this) {
        require(bytes.isNotEmpty() && bytes.size <= MaxBytes)
        platformWriteAtomicBytes(file(owner), bytes, checkActive)
    }

    fun remove(owner: String) = synchronized(this) {
        val target = file(owner)
        platformDeleteAtomicFile(target)
        check(!dirs.fileSystem.exists(target))
    }

    companion object { const val MaxBytes = 200 * 1024 }
}
