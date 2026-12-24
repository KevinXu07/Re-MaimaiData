package com.kevinxu.remaidata.platform

import kotlinx.cinterop.BetaInteropApi
import kotlinx.cinterop.ExperimentalForeignApi
import kotlinx.cinterop.alloc
import kotlinx.cinterop.memScoped
import kotlinx.cinterop.ptr
import kotlinx.cinterop.value
import platform.CoreFoundation.CFDictionaryAddValue
import platform.CoreFoundation.CFDictionaryCreateMutable
import platform.CoreFoundation.CFMutableDictionaryRef
import platform.CoreFoundation.CFRelease
import platform.CoreFoundation.CFTypeRef
import platform.CoreFoundation.CFTypeRefVar
import platform.CoreFoundation.kCFBooleanTrue
import platform.CoreFoundation.kCFTypeDictionaryKeyCallBacks
import platform.CoreFoundation.kCFTypeDictionaryValueCallBacks
import platform.Foundation.CFBridgingRelease
import platform.Foundation.CFBridgingRetain
import platform.Foundation.NSData
import platform.Foundation.NSString
import platform.Foundation.NSUTF8StringEncoding
import platform.Foundation.create
import platform.Foundation.dataUsingEncoding
import platform.Security.SecItemAdd
import platform.Security.SecItemCopyMatching
import platform.Security.SecItemDelete
import platform.Security.SecItemUpdate
import platform.Security.errSecItemNotFound
import platform.Security.errSecSuccess
import platform.Security.kSecAttrAccessible
import platform.Security.kSecAttrAccessibleWhenUnlockedThisDeviceOnly
import platform.Security.kSecAttrAccount
import platform.Security.kSecAttrService
import platform.Security.kSecClass
import platform.Security.kSecClassGenericPassword
import platform.Security.kSecMatchLimit
import platform.Security.kSecMatchLimitOne
import platform.Security.kSecReturnData
import platform.Security.kSecValueData

actual fun createSecretStore(): SecretStore = KeychainItem

/** A single generic-password item in the keychain, excluded from backups and device transfers. */
@OptIn(ExperimentalForeignApi::class, BetaInteropApi::class)
private object KeychainItem : SecretStore {
    // Kept for the life of the process, so never released.
    private val service: CFTypeRef? = CFBridgingRetain("com.kevinxu.remaidata")
    private val account: CFTypeRef? = CFBridgingRetain("credentials")

    private val identity: List<Pair<CFTypeRef?, CFTypeRef?>>
        get() = listOf(kSecClass to kSecClassGenericPassword, kSecAttrService to service, kSecAttrAccount to account)

    override fun read(): String? = memScoped {
        val found = alloc<CFTypeRefVar>()
        val query = identity + listOf(kSecReturnData to kCFBooleanTrue, kSecMatchLimit to kSecMatchLimitOne)
        val status = dictionary(query) { SecItemCopyMatching(it, found.ptr) }
        if (status != errSecSuccess) return@memScoped null
        (CFBridgingRelease(found.value) as? NSData)?.let { NSString.create(it, NSUTF8StringEncoding)?.toString() }
    }

    override fun write(value: String?): Boolean {
        if (value == null) {
            val status = dictionary(identity) { SecItemDelete(it) }
            return status == errSecSuccess || status == errSecItemNotFound
        }
        val data = CFBridgingRetain(NSString.create(string = value).dataUsingEncoding(NSUTF8StringEncoding))
        try {
            val content = listOf<Pair<CFTypeRef?, CFTypeRef?>>(
                kSecValueData to data,
                kSecAttrAccessible to kSecAttrAccessibleWhenUnlockedThisDeviceOnly,
            )
            val updated = dictionary(identity) { query -> dictionary(content) { SecItemUpdate(query, it) } }
            if (updated != errSecItemNotFound) return updated == errSecSuccess
            return dictionary(identity + content) { SecItemAdd(it, null) } == errSecSuccess
        } finally {
            if (data != null) CFRelease(data)
        }
    }

    private inline fun <T> dictionary(entries: List<Pair<CFTypeRef?, CFTypeRef?>>, block: (CFMutableDictionaryRef?) -> T): T {
        val dictionary = CFDictionaryCreateMutable(null, 0, kCFTypeDictionaryKeyCallBacks.ptr, kCFTypeDictionaryValueCallBacks.ptr)
        entries.forEach { (key, value) -> CFDictionaryAddValue(dictionary, key, value) }
        try {
            return block(dictionary)
        } finally {
            if (dictionary != null) CFRelease(dictionary)
        }
    }
}
