package app.sansreels

/** Un texte lisible à l'écran de TikTok, et la zone qu'il occupe. */
class ScreenLabel(val text: String, val selected: Boolean, val top: Int, val bottom: Int)

/**
 * Repère le fil sans fin de TikTok. Ses identifiants de vues changent à chaque version : on se fie aux mots
 * affichés, en français et en anglais. Pur, donc testable.
 */
object TikTokFeed {
    val PACKAGES = setOf("com.zhiliaoapp.musically", "com.ss.android.ugc.trill", "com.zhiliaoapp.musically.go")

    private val FOR_YOU = setOf("pour toi", "pour vous", "for you")
    private val FOLLOWING = setOf("suivis", "suivi", "suivi(e)s", "abonnements", "following")
    private val INBOX = setOf("boîte de réception", "messages", "inbox")
    private val PROFILE = setOf("profil", "profile")

    /** Haut et bas de la zone à cacher. */
    data class Area(val top: Int, val bottom: Int)

    /**
     * L'onglet « Pour toi » en haut et la barre en bas ne sont ensemble que sur l'accueil. Les profils, les messages
     * et les vidéos ouvertes depuis là n'ont pas ces onglets. Sur l'accueil, seul l'onglet des suivis reste ouvert.
     */
    fun hidden(labels: List<ScreenLabel>, top: Int, bottom: Int): Area? {
        val height = bottom - top
        val tabs = labels.filter { it.bottom < top + height / 4 }
        val bar = labels.filter { it.top > bottom - height / 5 && (it.isIn(INBOX) || it.isIn(PROFILE)) }
        val forYou = tabs.firstOrNull { it.isIn(FOR_YOU) } ?: return null
        if (bar.isEmpty() || tabs.any { it.isIn(FOLLOWING) && it.selected }) return null
        return Area(forYou.bottom, bar.minOf { it.top }).takeIf { it.bottom > it.top }
    }

    fun isInbox(label: ScreenLabel, top: Int, bottom: Int) = label.isIn(INBOX) && label.top > bottom - (bottom - top) / 5

    /** « Boîte de réception, 3 nouvelles notifications » compte aussi : le nom vient en premier. */
    private fun ScreenLabel.isIn(names: Set<String>) = text.substringBefore(',').trim().lowercase() in names
}
