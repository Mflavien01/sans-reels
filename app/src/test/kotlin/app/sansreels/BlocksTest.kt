package app.sansreels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class BlocksTest {
    private val data = mutableMapOf<String, String>()
    private val store = object : Store {
        override fun get(key: String) = data[key]
        override fun put(key: String, value: String?) { if (value == null) data.remove(key) else data[key] = value }
    }
    private val blocks = Blocks(store)

    @Test fun `tout est bloqué par défaut`() = assertEquals(Block.entries.toSet(), blocks.active)

    @Test fun `un blocage retiré n'en touche aucun autre et se retient`() {
        blocks[Block.SHORTS] = false
        assertFalse(Blocks(store)[Block.SHORTS])
        assertEquals(Block.entries.toSet() - Block.SHORTS, Blocks(store).active)
        blocks[Block.SHORTS] = true
        assertTrue(Blocks(store)[Block.SHORTS])
    }

    @Test fun `poser ou retirer le code garde les choix`() {
        val lock = Lock(store, object : Clock { override val elapsed = 0L; override val boot = 1 })
        blocks[Block.TIKTOK] = false
        lock.setCode("123456")
        assertFalse(blocks[Block.TIKTOK])
        lock.removeCode()
        assertFalse(blocks[Block.TIKTOK])
    }
}
