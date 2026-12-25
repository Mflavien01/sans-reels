package app.sansreels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class LockTest {
    private val data = mutableMapOf<String, String>()
    private val clock = object : Clock { override var elapsed = 1_000L; override var boot = 1 }
    private val lock = Lock(
        object : Store {
            override fun get(key: String) = data[key]
            override fun put(key: String, value: String?) { if (value == null) data.remove(key) else data[key] = value }
        },
        clock,
    )

    private fun reboot() { clock.boot++; clock.elapsed = 10 }

    @Test fun `le bon code ouvre, un autre non, et le code n'est pas stocké en clair`() {
        lock.setCode("482915")
        assertFalse(lock.tryCode("482916"))
        assertTrue(lock.tryCode("482915"))
        assertFalse(data.values.any { "482915" in it })
    }

    @Test fun `un code court ou avec des lettres est refusé`() {
        assertFalse(Lock.isValid("12345"))
        assertFalse(Lock.isValid("12345a"))
        assertTrue(Lock.isValid("123456"))
    }

    @Test(expected = IllegalStateException::class) fun `on ne remplace pas un code sans l'avoir retiré`() {
        lock.setCode("482915")
        lock.setCode("000000")
    }

    @Test fun `après cinq erreurs, même le bon code doit attendre, de plus en plus longtemps`() {
        lock.setCode("482915")
        repeat(5) { lock.tryCode("000000") }
        assertEquals(Lock.RETRY_MS, lock.retryLeft)
        assertFalse(lock.tryCode("482915"))
        clock.elapsed += Lock.RETRY_MS
        lock.tryCode("000000")
        assertEquals(2 * Lock.RETRY_MS, lock.retryLeft)
        reboot()
        assertEquals(2 * Lock.RETRY_MS, lock.retryLeft)
        clock.elapsed += 2 * Lock.RETRY_MS
        assertTrue(lock.tryCode("482915"))
        assertEquals(0, lock.retryLeft)
    }

    @Test fun `une pause se termine seule, ou au redémarrage`() {
        lock.pause(1_000)
        assertEquals(1_000, lock.pauseLeft)
        clock.elapsed += 1_000
        assertEquals(0, lock.pauseLeft)
        lock.pause(1_000_000)
        reboot()
        assertEquals(0, lock.pauseLeft)
    }

    @Test fun `le déblocage sans code s'ouvre après 24 h, et un redémarrage relance l'attente`() {
        lock.setCode("482915")
        assertNull(lock.emergencyLeft)
        lock.askEmergency()
        clock.elapsed += Lock.EMERGENCY_MS - 1
        assertEquals(1L, lock.emergencyLeft)
        reboot()
        assertEquals(Lock.EMERGENCY_MS, lock.emergencyLeft)
        clock.elapsed += Lock.EMERGENCY_MS
        assertEquals(0L, lock.emergencyLeft)
    }

    @Test fun `retirer le code efface tout`() {
        lock.setCode("482915")
        lock.askEmergency()
        lock.removeCode()
        assertFalse(lock.isSet)
        assertTrue(data.isEmpty())
    }
}
