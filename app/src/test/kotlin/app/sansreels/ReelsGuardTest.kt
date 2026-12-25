package app.sansreels

import org.junit.Assert.assertEquals
import org.junit.Test

class ReelsGuardTest {
    private val guard = ReelsGuard()
    private fun decide(viewer: Boolean, tab: Boolean, now: Long) = guard.decide(viewer, tab, now)

    @Test fun `hors d'un réel, on ne touche à rien`() =
        assertEquals(Action.NONE, decide(viewer = false, tab = false, now = 0))

    @Test fun `l'onglet Réels ramène à l'accueil, même avant l'affichage du lecteur`() {
        assertEquals(Action.HOME_TAB, decide(viewer = false, tab = true, now = 0))
        assertEquals(Action.NONE, decide(viewer = true, tab = true, now = 100))
    }

    @Test fun `un réel ouvert ailleurs se referme avec un seul Retour`() {
        assertEquals(Action.BACK, decide(viewer = true, tab = false, now = 0))
        assertEquals(Action.NONE, decide(viewer = true, tab = false, now = 300))
        assertEquals(Action.NONE, decide(viewer = false, tab = false, now = 400))
    }

    @Test fun `un nouveau réel juste après est refermé sans attendre`() {
        decide(viewer = true, tab = false, now = 0)
        decide(viewer = false, tab = false, now = 200)
        assertEquals(Action.BACK, decide(viewer = true, tab = false, now = 300))
    }

    @Test fun `si rien n'y fait, on quitte Instagram`() {
        val actions = (0..4).map { decide(viewer = true, tab = false, now = it * ReelsGuard.RETRY_MS) }
        assertEquals(List(4) { Action.BACK } + Action.LEAVE_APP, actions)
    }
}
