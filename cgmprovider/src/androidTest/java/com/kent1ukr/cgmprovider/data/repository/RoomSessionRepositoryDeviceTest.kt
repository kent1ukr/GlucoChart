package com.kent1ukr.cgmprovider.data.repository

import androidx.room3.Room
import androidx.test.ext.junit.runners.AndroidJUnit4
import androidx.test.platform.app.InstrumentationRegistry
import com.kent1ukr.cgmprovider.data.local.crypto.TinkCredentialsCipher
import com.kent1ukr.cgmprovider.data.local.db.CgmDatabase
import com.kent1ukr.cgmprovider.data.local.entity.GlucoseReadingEntity
import com.kent1ukr.cgmprovider.domain.model.LoginResult
import com.kent1ukr.cgmprovider.domain.model.SessionState
import com.kent1ukr.cgmprovider.domain.model.User
import kotlinx.coroutines.test.runTest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.junit.runner.RunWith

/** Room + real Tink/Keystore. A second repository on the same database simulates an app restart. */
@RunWith(AndroidJUnit4::class)
class RoomSessionRepositoryDeviceTest {

    private val context = InstrumentationRegistry.getInstrumentation().targetContext
    private val db = Room.inMemoryDatabaseBuilder<CgmDatabase>(context).build()
    private val dao = db.sessionDao()
    private val cipher = TinkCredentialsCipher(context)

    private val user = User(
        id = "user-1", firstName = "Anna", lastName = "Smith", email = "anna@example.com",
        country = "NL", uiLanguage = "en-US", uom = "1", dateFormat = "2", timeFormat = "2",
        accountType = "pat", createdAt = 1, lastLoginAt = 2,
    )
    private val farFuture = System.currentTimeMillis() / 1000 + 3600

    private fun success(expires: Long? = farFuture) = LoginResult.Success(user, "secret-token", expires)

    @After
    fun tearDown() = db.close()

    @Test
    fun persistentSessionSurvivesRestart() = runTest {
        RoomSessionRepository(dao, cipher).start(success(), persistent = true)

        val restarted = RoomSessionRepository(dao, cipher)
        restarted.restore()

        assertEquals(SessionState.SignedIn(user), restarted.state.value)
        assertEquals("secret-token", restarted.currentToken())
    }

    @Test
    fun nonPersistentSessionIsWipedOnRestart() = runTest {
        RoomSessionRepository(dao, cipher).start(success(), persistent = false)

        val restarted = RoomSessionRepository(dao, cipher)
        restarted.restore()

        assertEquals(SessionState.SignedOut, restarted.state.value)
        assertNull(restarted.currentToken())
        assertNull(dao.getSession())
        assertNull(dao.getUser(user.id))
    }

    @Test
    fun closingTheAppEndsOnlyNonPersistentSessions() = runTest {
        val repo = RoomSessionRepository(dao, cipher)
        repo.start(success(), persistent = true)
        repo.endIfNotPersistent()
        assertTrue(repo.state.value is SessionState.SignedIn)

        repo.start(success(), persistent = false)
        repo.endIfNotPersistent()
        assertEquals(SessionState.SignedOut, repo.state.value)
        assertNull(dao.getUser(user.id))
    }

    @Test
    fun expiredSessionIsWipedOnRestart() = runTest {
        RoomSessionRepository(dao, cipher).start(success(expires = 1), persistent = true)
        val restarted = RoomSessionRepository(dao, cipher)
        restarted.restore()
        assertEquals(SessionState.SignedOut, restarted.state.value)
        assertNull(dao.getSession())
    }

    @Test
    fun tokenIsStoredEncryptedAndProfileIsStored() = runTest {
        val repo = RoomSessionRepository(dao, cipher)
        repo.start(success(), persistent = true)

        val stored = dao.getSession()!!
        assertNotEquals("secret-token", stored.encryptedToken)
        assertTrue(!stored.encryptedToken.contains("secret-token"))
        assertEquals("Anna", dao.getUser(user.id)?.firstName)
        assertEquals("secret-token", repo.currentToken())
    }

    @Test
    fun refreshedTokenIsStoredAndSurvivesRestart() = runTest {
        val repo = RoomSessionRepository(dao, cipher)
        repo.start(success(), persistent = true)
        repo.updateToken("newer-token", farFuture)
        assertEquals("newer-token", repo.currentToken())

        val restarted = RoomSessionRepository(dao, cipher)
        restarted.restore()
        assertEquals("newer-token", restarted.currentToken())
    }

    @Test
    fun accountIdIsSha256OfUserId() = runTest {
        val repo = RoomSessionRepository(dao, cipher)
        repo.start(success(), persistent = true)
        val expected = java.security.MessageDigest.getInstance("SHA-256")
            .digest(user.id.encodeToByteArray()).joinToString("") { "%02x".format(it) }
        assertEquals(expected, repo.currentAccountId())
        repo.clear()
        assertNull(repo.currentAccountId())
    }

    @Test
    fun clearRemovesEverythingIncludingReadings() = runTest {
        val repo = RoomSessionRepository(dao, cipher)
        repo.start(success(), persistent = true)
        db.glucoseDao().upsert(
            GlucoseReadingEntity("p1", System.currentTimeMillis(), 120.0, 120.0, "MG_DL", "STABLE", false, false)
        )
        repo.clear()
        assertNull(db.glucoseDao().latest())
        assertEquals(SessionState.SignedOut, repo.state.value)
        assertNull(repo.currentToken())
        assertNull(dao.getSession())
        assertNull(dao.getUser(user.id))
    }
}
