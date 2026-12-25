package app.sansreels

/**
 * Temps accordé chaque jour pour regarder des réels. Pur, donc testable.
 *
 * Le compteur ne repart de zéro que si la date avance. Avancer l'heure du téléphone consomme donc le temps du
 * lendemain, et la reculer ne rend rien.
 */
class ReelsTime(private val store: Store, private val today: () -> Long) {
    /** Temps écoulé pas encore écrit : inutile de toucher au stockage plusieurs fois par seconde. */
    private var unsaved = 0L

    var minutes: Int
        get() = store.get(MINUTES)?.toInt() ?: DEFAULT_MINUTES
        set(value) {
            store.put(MINUTES, value.toString())
            // Compteur bloqué dans le futur (horloge déréglée) : choisir une durée le remet d'aplomb.
            if (day > today()) store.put(DAY, null)
        }

    val left get() = (minutes * 60_000L - used).coerceAtLeast(0)

    fun spend(duration: Long) {
        unsaved += duration
        if (unsaved >= SAVE_EVERY_MS) save()
    }

    fun save() {
        if (unsaved == 0L) return
        val total = used
        store.put(DAY, maxOf(day, today()).toString())
        store.put(USED, total.toString())
        unsaved = 0
    }

    private val day get() = store.get(DAY)?.toLong() ?: Long.MIN_VALUE
    private val used get() = unsaved + if (today() > day) 0 else store.get(USED)?.toLong() ?: 0

    companion object {
        const val DEFAULT_MINUTES = 15
        val CHOICES = listOf(0, 5, 15, 30, 60)
        const val SAVE_EVERY_MS = 5_000L
        private const val MINUTES = "feed_minutes" // nom de la version 1.4, gardé pour ne pas perdre le réglage
        private const val DAY = "reels_day"
        private const val USED = "reels_used"
    }
}

/** Noms des fils choisis par la personne (et non par l'algorithme), tels qu'Instagram les affiche. */
object FollowingFeed {
    private val NAMES = setOf("suivi(e)", "suivi(e)s", "suivis", "following", "favoris", "favorites")
    fun isFollowing(title: CharSequence?) = title?.toString()?.trim()?.lowercase() in NAMES
}
