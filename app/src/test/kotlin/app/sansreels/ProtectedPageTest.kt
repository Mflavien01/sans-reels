package app.sansreels

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class ProtectedPageTest {
    private fun settings(vararg mentions: Mention) = ProtectedPage.matches(ProtectedPage.SETTINGS, "Sans Réels", mentions.toList())
    private val row = Mention("Sans Réels", "android:id/title")

    @Test fun `les autres pages et les listes restent ouvertes`() {
        assertFalse(settings())
        assertFalse(settings(row))
    }

    @Test fun `la page de l'app est protégée`() {
        assertTrue(settings(Mention("Sans Réels", "com.android.settings:id/entity_header_title")))
        assertTrue(settings(Mention("Raccourci vers Sans Réels", "android:id/title")))
        assertTrue(settings(row, Mention("Sans Réels", null)))
    }

    @Test fun `dans une page Compose, seule la ligne cliquable d'une liste reste ouverte`() {
        assertFalse(settings(Mention("Sans Réels", null, clickable = true)))
        assertTrue(settings(Mention("Sans Réels", null, clickable = false)))
    }

    @Test fun `la désinstallation est protégée`() =
        assertTrue(ProtectedPage.matches("com.google.android.packageinstaller", "Sans Réels", listOf(row)))
}
