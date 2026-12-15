package io.github.caixiaotong.data

import androidx.datastore.core.Serializer
import io.github.caixiaotong.platform.AppDirectories
import io.github.caixiaotong.platform.sha256
import io.github.caixiaotong.platform.toHexLower
import okio.FileSystem
import okio.Path
import okio.Path.Companion.toOkioPath
import okio.buffer
import okio.sink
import okio.source
import java.io.File
import java.io.InputStream
import java.io.OutputStream

internal fun digestHex(bytes: ByteArray) = sha256(bytes).toHexLower()

internal class TestDirectories(root: File) : AppDirectories {
    override val filesDir = root.toOkioPath()
    override val cacheDir = filesDir
    override val protectedDir = filesDir
    override val fileSystem = FileSystem.SYSTEM
    override fun touch(path: Path, timestampMillis: Long) {
        path.toFile().setLastModified(timestampMillis)
    }
}

internal object StreamPreferencesSerializer : Serializer<AppPreferences> {
    override val defaultValue = AppPreferencesSerializer.defaultValue
    override suspend fun readFrom(input: InputStream) = AppPreferencesSerializer.readFrom(input.source().buffer())
    override suspend fun writeTo(t: AppPreferences, output: OutputStream) {
        val sink = output.sink().buffer()
        AppPreferencesSerializer.writeTo(t, sink)
        sink.flush()
    }
}
