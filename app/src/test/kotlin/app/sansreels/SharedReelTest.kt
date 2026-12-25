package app.sansreels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class SharedReelTest {
    private val shared = SharedReel()
    private fun see(now: Long, viewer: Boolean = true, thread: Boolean = false, sender: Boolean = false, vararg authors: String) =
        shared.allows(viewer, thread, sender, authors.toList(), now)

    @Test fun `un réel du fil est refusé`() = assertFalse(see(0, authors = arrayOf("a")))

    @Test fun `un réel ouvert depuis une conversation est permis, avant même que l'expéditeur s'affiche`() {
        see(0, viewer = false, thread = true)
        assertTrue(see(500))
        assertTrue(see(5_000, sender = true, authors = arrayOf("a")))
    }

    @Test fun `la conversation ne compte plus si on l'a quittée depuis un moment`() {
        see(0, viewer = false, thread = true)
        see(1_000, viewer = false)
        assertFalse(see(SharedReel.FROM_THREAD_MS + 1))
    }

    @Test fun `le réel suivant est refusé, et le reste`() {
        see(0, viewer = false, thread = true)
        assertTrue(see(100, sender = true, authors = arrayOf("a")))
        assertTrue(see(200, sender = true, authors = arrayOf("a", "b")))
        assertFalse(see(300, sender = true, authors = arrayOf("b")))
        assertFalse(see(400, sender = true, authors = arrayOf("b")))
    }

    @Test fun `rouvrir un autre réel depuis la conversation est permis`() {
        see(0, sender = true, authors = arrayOf("a"))
        see(100, viewer = false, thread = true)
        assertTrue(see(200, sender = true, authors = arrayOf("b")))
    }
}
