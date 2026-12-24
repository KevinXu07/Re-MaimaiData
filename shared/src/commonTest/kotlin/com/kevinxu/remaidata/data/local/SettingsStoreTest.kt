package com.kevinxu.remaidata.data.local

import com.kevinxu.remaidata.platform.SecretStore
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.job
import kotlinx.coroutines.test.runTest
import okio.FileSystem
import okio.SYSTEM
import kotlin.random.Random
import kotlin.test.AfterTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertFalse
import kotlin.test.assertNull
import kotlin.test.assertTrue

class SettingsStoreTest {
    private class FakeSecrets(var value: String? = null, var broken: Boolean = false) : SecretStore {
        override fun read(): String? = value
        override fun write(value: String?): Boolean {
            if (!broken) this.value = value
            return !broken
        }
    }

    private val root = FileSystem.SYSTEM_TEMPORARY_DIRECTORY / "settings-test-${Random.nextLong()}"
    private val files = FileStore(root)
    private val scope = CoroutineScope(SupervisorJob() + Dispatchers.Default)

    init {
        FileSystem.SYSTEM.createDirectories(root)
    }

    @AfterTest
    fun cleanUp() = FileSystem.SYSTEM.deleteRecursively(root)

    private suspend fun open(secrets: SecretStore) = SettingsStore(files, secrets, scope).apply { load() }

    private suspend fun SettingsStore.updateAndWait(transform: (AppSettings) -> AppSettings) {
        update(transform)
        scope.coroutineContext.job.children.forEach { it.join() }
    }

    private suspend fun file(): String = files.read(FileStore.SETTINGS).orEmpty()

    private val signedIn: (AppSettings) -> AppSettings = {
        it.copy(currentUser = "me", token = "tok-1", accounts = listOf(SavedAccount("me", "pw-1"), SavedAccount("other")))
    }

    private suspend fun writeLegacyFile() = files.write(
        FileStore.SETTINGS,
        """{"favorites":[7],"currentUser":"me","token":"tok-1","accounts":[{"username":"me","password":"pw-1"},{"username":"other"}]}""",
    )

    @Test
    fun credentialsSurviveRestartButNeverReachTheFile() = runTest {
        val secrets = FakeSecrets()
        open(secrets).updateAndWait(signedIn)

        assertFalse("tok-1" in file())
        assertFalse("pw-1" in file())
        val reopened = open(secrets).settings.value
        assertEquals("tok-1", reopened.token)
        assertEquals(listOf(SavedAccount("me", "pw-1"), SavedAccount("other")), reopened.accounts)
    }

    @Test
    fun plainTextCredentialsAreMovedOutOfTheFile() = runTest {
        writeLegacyFile()
        val secrets = FakeSecrets()

        val migrated = open(secrets).settings.value
        assertEquals("tok-1", migrated.token)
        assertEquals("pw-1", migrated.accounts.first().password)
        assertFalse("tok-1" in file())
        assertFalse("pw-1" in file())
        assertEquals(migrated, open(secrets).settings.value)
        assertEquals(setOf(7), migrated.favorites)
    }

    @Test
    fun migrationIsRetriedWhenSecretsCannotBeSaved() = runTest {
        writeLegacyFile()
        val secrets = FakeSecrets(broken = true)

        assertEquals("tok-1", open(secrets).settings.value.token)
        assertTrue("tok-1" in file())

        secrets.broken = false
        assertEquals("tok-1", open(secrets).settings.value.token)
        assertFalse("tok-1" in file())
    }

    @Test
    fun forgettingEverythingRemovesTheSecret() = runTest {
        val secrets = FakeSecrets()
        val store = open(secrets)
        store.updateAndWait(signedIn)
        store.updateAndWait { it.copy(token = null, currentUser = null, accounts = emptyList()) }

        assertNull(secrets.value)
    }

    @Test
    fun secretsLeftByAnEarlierInstallAreDropped() = runTest {
        val secrets = FakeSecrets("""{"token":"old"}""")

        assertNull(open(secrets).settings.value.token)
        assertNull(secrets.value)
    }

    @Test
    fun unreadableSecretsSignOutButKeepTheRest() = runTest {
        open(FakeSecrets()).updateAndWait { signedIn(it).copy(favorites = setOf(7)) }

        val restored = open(FakeSecrets()).settings.value
        assertNull(restored.token)
        assertEquals(listOf(SavedAccount("me"), SavedAccount("other")), restored.accounts)
        assertEquals(setOf(7), restored.favorites)
    }
}
