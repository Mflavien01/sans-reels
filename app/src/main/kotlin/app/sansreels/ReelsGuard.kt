package app.sansreels

/** Ce qu'on fait quand un réel est à l'écran. */
enum class Action { NONE, HOME_TAB, BACK, LEAVE_APP }

/**
 * Décide comment sortir d'un réel. Pur (aucune dépendance Android), donc testable.
 *
 * On laisse [RETRY_MS] à Instagram pour refermer le lecteur avant de réessayer : deux « Retour »
 * trop rapprochés feraient sortir de l'écran d'où venait l'utilisateur.
 */
class ReelsGuard {
    private var attempts = 0
    private var lastAttempt = 0L

    fun decide(viewerVisible: Boolean, reelsTabSelected: Boolean, now: Long): Action {
        if (!viewerVisible && !reelsTabSelected) {
            attempts = 0
            return Action.NONE
        }
        if (attempts > 0 && now - lastAttempt < RETRY_MS) return Action.NONE
        lastAttempt = now
        attempts++
        return when {
            attempts > MAX_ATTEMPTS -> { attempts = 0; Action.LEAVE_APP }
            // Dans l'onglet Réels, « Retour » peut quitter Instagram : on revient à l'accueil.
            reelsTabSelected -> Action.HOME_TAB
            else -> Action.BACK
        }
    }

    companion object {
        const val RETRY_MS = 700L
        const val MAX_ATTEMPTS = 4
    }
}
