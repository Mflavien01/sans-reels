package app.sansreels

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class TikTokFeedTest {
    private fun tab(text: String, selected: Boolean = false) = ScreenLabel(text, selected, 120, 200)
    private fun bar(text: String) = ScreenLabel(text, false, 2200, 2300)
    private val bar = listOf(bar("Accueil"), bar("Boîte de réception, 3 nouvelles notifications"), bar("Profil"))
    private fun hidden(vararg labels: ScreenLabel) = TikTokFeed.hidden(labels.toList() + bar, 0, 2400)

    @Test fun `Pour toi et Explorer sont cachés, entre les onglets et la barre`() {
        assertEquals(TikTokFeed.Area(200, 2200), hidden(tab("Suivis"), tab("Pour toi", true)))
        assertEquals(TikTokFeed.Area(200, 2200), hidden(tab("Explorer", true), tab("Suivis"), tab("Pour toi")))
        assertEquals(TikTokFeed.Area(200, 2200), TikTokFeed.hidden(listOf(tab("For You", true), bar("Inbox")), 0, 2400))
    }

    @Test fun `sans onglet marqué, on cache dans le doute`() =
        assertEquals(TikTokFeed.Area(200, 2200), hidden(tab("Suivis"), tab("Pour toi")))

    @Test fun `les suivis restent ouverts`() = assertNull(hidden(tab("Suivis", true), tab("Pour toi")))

    @Test fun `messages, profils et vidéos choisies restent ouverts`() {
        assertNull(hidden(tab("Messages")))
        assertNull(hidden(tab("@pour.toi")))
        assertNull(hidden(ScreenLabel("Pour toi", false, 1500, 1560))) // une légende, au milieu de l'écran
        assertNull(TikTokFeed.hidden(listOf(tab("Pour toi", true)), 0, 2400)) // pas de barre : autre page
    }

    @Test fun `la boîte de réception n'est cherchée que dans la barre du bas`() {
        assertTrue(TikTokFeed.isInbox(bar("Boîte de réception, 3 nouvelles notifications"), 0, 2400))
        assertFalse(TikTokFeed.isInbox(tab("Messages"), 0, 2400))
        assertFalse(TikTokFeed.isInbox(bar("Profil"), 0, 2400))
    }
}
