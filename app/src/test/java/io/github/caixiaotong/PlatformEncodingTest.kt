package io.github.caixiaotong

import io.github.caixiaotong.data.DisplayCodecs
import io.github.caixiaotong.platform.base64Decode
import io.github.caixiaotong.platform.base64MimeDecode
import io.github.caixiaotong.platform.randomUuidMostSignificantBits
import kotlinx.serialization.json.buildJsonObject
import kotlinx.serialization.json.put
import org.junit.Assert.*
import org.junit.Test
import org.junit.runner.RunWith
import org.robolectric.RobolectricTestRunner
import org.robolectric.annotation.Config
import java.util.Base64

@RunWith(RobolectricTestRunner::class)
@Config(sdk = [35])
class PlatformEncodingTest {
    @Test fun strictMimeAndCachedAvatarInputsKeepTheirAndroidDecoders() {
        for (text in listOf("TQ==", "TQ", "TWE", "T\r\nWE=", "T!WE", "TR==", "T", "TQ=", "TQ===")) {
            fun checkBytes(expected: () -> ByteArray, actual: () -> ByteArray) {
                val original = runCatching(expected)
                if (original.isSuccess) assertArrayEquals(text, original.getOrThrow(), actual())
                else assertThrows(text, IllegalArgumentException::class.java) {
                    val decoded = actual()
                    fail("Expected invalid Base64 input to fail, got ${decoded.size} bytes")
                }
            }
            checkBytes({ Base64.getDecoder().decode(text) }) { base64Decode(text) }
            checkBytes({ Base64.getMimeDecoder().decode(text) }) { base64MimeDecode(text) }
            checkBytes({ android.util.Base64.decode(text, android.util.Base64.NO_WRAP) }) {
                DisplayCodecs.Avatar.decode(buildJsonObject { put("bytes", text) })
            }
        }
    }

    @Test fun requestAndSessionSeedsRetainTheUuidVersionBits() {
        repeat(16) { assertEquals(4L, (randomUuidMostSignificantBits() ushr 12) and 15L) }
    }
}
