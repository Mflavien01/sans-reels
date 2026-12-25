package app.sansreels

import java.security.MessageDigest
import java.security.SecureRandom
import java.util.Base64
import javax.crypto.SecretKeyFactory
import javax.crypto.spec.PBEKeySpec

/** Petit stockage clé/valeur ; `null` efface. */
interface Store {
    fun get(key: String): String?
    fun put(key: String, value: String?)
}

/** Temps écoulé depuis le démarrage du téléphone : changer l'heure dans les réglages n'y fait rien. */
interface Clock {
    val elapsed: Long
    val boot: Int
}

/**
 * Verrou posé par un tiers. Pur (aucune dépendance Android), donc testable.
 *
 * Une échéance ne vaut que pour le démarrage en cours : après un redémarrage, une pause est finie et une
 * attente repart de zéro. Redémarrer ne fait donc jamais gagner de temps.
 */
class Lock(private val store: Store, private val clock: Clock) {
    val isSet get() = store.get(HASH) != null

    /** Temps de pause restant (0 = les réels sont bloqués). */
    val pauseLeft: Long
        get() = deadline(PAUSE)?.let { (boot, at) -> if (boot == clock.boot) (at - clock.elapsed).coerceAtLeast(0) else 0 } ?: 0

    /** Attente avant de pouvoir retenter un code. */
    val retryLeft get() = waitLeft(RETRY, retryDelay()) ?: 0

    /** Attente avant le déblocage sans code ; `null` si rien n'est demandé, 0 quand c'est ouvert. */
    val emergencyLeft get() = waitLeft(EMERGENCY, EMERGENCY_MS)

    fun setCode(code: String) {
        check(!isSet) { "un code est déjà posé" }
        require(isValid(code))
        val salt = ByteArray(16).also(SecureRandom()::nextBytes)
        store.put(SALT, Base64.getEncoder().encodeToString(salt))
        store.put(HASH, hash(code, salt))
    }

    fun tryCode(code: String): Boolean {
        val expected = store.get(HASH) ?: return true
        if (retryLeft > 0) return false
        val salt = Base64.getDecoder().decode(store.get(SALT))
        if (MessageDigest.isEqual(hash(code, salt).toByteArray(), expected.toByteArray())) {
            store.put(FAILURES, null)
            store.put(RETRY, null)
            store.put(EMERGENCY, null)
            return true
        }
        store.put(FAILURES, (failures + 1).toString())
        if (failures >= FREE_TRIES) startWait(RETRY, retryDelay())
        return false
    }

    fun removeCode() = listOf(HASH, SALT, FAILURES, RETRY, EMERGENCY).forEach { store.put(it, null) }

    fun pause(duration: Long) = startWait(PAUSE, duration)
    fun endPause() = store.put(PAUSE, null)
    fun askEmergency() = startWait(EMERGENCY, EMERGENCY_MS)
    fun cancelEmergency() = store.put(EMERGENCY, null)

    private val failures get() = store.get(FAILURES)?.toInt() ?: 0
    private fun retryDelay() = (RETRY_MS shl (failures - FREE_TRIES).coerceIn(0, 8)).coerceAtMost(EMERGENCY_MS)

    private fun startWait(key: String, duration: Long) = store.put(key, "${clock.boot}:${clock.elapsed + duration}")

    private fun deadline(key: String) = store.get(key)?.split(':')?.let { it[0].toInt() to it[1].toLong() }

    private fun waitLeft(key: String, duration: Long): Long? {
        val (boot, at) = deadline(key) ?: return null
        if (boot != clock.boot) {
            startWait(key, duration)
            return duration
        }
        return (at - clock.elapsed).coerceAtLeast(0)
    }

    private fun hash(code: String, salt: ByteArray): String {
        val key = SecretKeyFactory.getInstance("PBKDF2WithHmacSHA256").generateSecret(PBEKeySpec(code.toCharArray(), salt, 50_000, 256))
        return Base64.getEncoder().encodeToString(key.encoded)
    }

    companion object {
        const val MIN_DIGITS = 6
        const val FREE_TRIES = 5
        const val RETRY_MS = 5 * 60_000L
        const val EMERGENCY_MS = 24 * 3_600_000L
        private const val HASH = "hash"
        private const val SALT = "salt"
        private const val FAILURES = "failures"
        private const val RETRY = "retry"
        private const val PAUSE = "pause"
        private const val EMERGENCY = "emergency"

        fun isValid(code: String) = code.length >= MIN_DIGITS && code.all(Char::isDigit)
    }
}
