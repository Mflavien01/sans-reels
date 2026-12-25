package app.sansreels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ReelsTimeTest {
    private val data = mutableMapOf<String, String>()
    private val store = object : Store {
        override fun get(key: String) = data[key]
        override fun put(key: String, value: String?) { if (value == null) data.remove(key) else data[key] = value }
    }
    private var today = 100L
    private val time = ReelsTime(store) { today }
    private val minute = 60_000L

    @Test fun `quinze minutes par défaut, qui s'épuisent`() {
        assertEquals(15 * minute, time.left)
        time.spend(5 * minute)
        assertEquals(10 * minute, time.left)
        time.spend(20 * minute)
        assertEquals(0, time.left)
    }

    @Test fun `les petites durées comptent, même avant d'être écrites`() {
        repeat(7) { time.spend(1_000) }
        assertEquals(15 * minute - 7_000, time.left)
        time.save()
        assertEquals(15 * minute - 7_000, ReelsTime(store) { today }.left)
    }

    @Test fun `le compteur repart le lendemain`() {
        time.spend(15 * minute)
        today++
        assertEquals(15 * minute, time.left)
        time.spend(6_000)
        assertEquals(15 * minute - 6_000, time.left)
    }

    @Test fun `avancer puis reculer la date ne fait pas gagner de temps`() {
        time.spend(15 * minute)
        today++
        time.spend(15 * minute)
        today--
        assertEquals(0, time.left)
        today++
        assertEquals(0, time.left)
    }

    @Test fun `choisir une durée garde le temps déjà passé, sauf si la date était dans le futur`() {
        time.spend(10 * minute)
        time.minutes = 30
        assertEquals(20 * minute, time.left)
        time.minutes = 0
        assertEquals(0, time.left)
        today -= 50
        time.minutes = 15
        assertEquals(15 * minute, time.left)
    }

    @Test fun `on reconnaît le fil des suivis, pas celui de l'algorithme`() {
        listOf("Suivi(e)", "Following", "Favoris").forEach { assertTrue(it, FollowingFeed.isFollowing(it)) }
        listOf("Pour vous", "For you", "", null).forEach { assertFalse("$it", FollowingFeed.isFollowing(it)) }
    }
}
