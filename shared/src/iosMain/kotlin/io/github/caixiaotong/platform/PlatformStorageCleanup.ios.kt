@file:OptIn(kotlinx.cinterop.ExperimentalForeignApi::class)

package io.github.caixiaotong.platform

import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.ptr
import okio.IOException
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRetain
import platform.Security.SecItemDelete
import platform.Security.errSecItemNotFound
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.errSecSuccess

private val KEYCHAIN_SERVICES = listOf(
    "io.github.caixiaotong.encrypted_account",
    "io.github.caixiaotong.encrypted_life_devices",
    "io.github.caixiaotong.encrypted_hui798",
    "io.github.caixiaotong.encrypted_hellobike",
    "io.github.caixiaotong.hellobike_client_identity",
    "io.github.caixiaotong.display.aes.v1",
)

internal fun deleteKeychainService(service: String): Boolean {
    val query = CFDictionaryCreateMutable(
        null,
        3,
        kCFTypeDictionaryKeyCallBacks.ptr,
        kCFTypeDictionaryValueCallBacks.ptr,
    ) ?: return false
    val serviceRef = CFBridgingRetain(service) ?: run {
        CFRelease(query)
        return false
    }
    return try {
        CFDictionaryAddValue(query, kSecClass, kSecClassGenericPassword)
        CFDictionaryAddValue(query, kSecAttrService, serviceRef)
        val status = SecItemDelete(query)
        status == errSecSuccess || status == errSecItemNotFound
    } finally {
        CFRelease(query)
        CFRelease(serviceRef)
    }
}

internal fun prepareInstallationStorage(context: PlatformContext) {
    val directories = createAppDirectories(context)
    val marker = directories.filesDir.resolve("install-generation")
    if (directories.fileSystem.exists(marker)) return
    if (!KEYCHAIN_SERVICES.all(::deleteKeychainService)) throw IOException("无法初始化本机存储")
    directories.writeBytesAtomic(marker, "1".encodeToByteArray())
}

actual fun cleanupRetiredStorage(context: PlatformContext) = Unit
