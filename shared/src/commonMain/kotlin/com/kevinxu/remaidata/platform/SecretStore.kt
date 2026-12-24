package com.kevinxu.remaidata.platform

/** Holds one piece of text encrypted by the system. It never leaves this device, not even in a backup. */
interface SecretStore {
    /** Null when nothing is stored or it can no longer be decrypted. */
    fun read(): String?

    /** Replaces the stored text, or removes it for null. Returns whether that worked. */
    fun write(value: String?): Boolean
}

expect fun createSecretStore(): SecretStore
