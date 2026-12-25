package app.sansreels

/**
 * Dit si le réel à l'écran a été reçu en message, donc peut être regardé. Pur, donc testable.
 *
 * L'autorisation vaut pour une ouverture du lecteur et pour un seul auteur : si celui-ci change, c'est
 * qu'on est passé au réel suivant.
 */
class SharedReel {
    private var threadSeenAt: Long? = null
    private var open = false
    private var allowed = false
    private var author: String? = null

    /**
     * @param inThread une conversation est à l'écran
     * @param senderShown le lecteur affiche l'expéditeur, ce qu'il ne fait que pour un réel reçu
     * @param authors auteurs des réels visibles (deux pendant un balayage)
     */
    fun allows(viewer: Boolean, inThread: Boolean, senderShown: Boolean, authors: List<String>, now: Long): Boolean {
        if (!viewer) {
            if (inThread) threadSeenAt = now
            open = false
            return false
        }
        if (!open) {
            open = true
            author = null
            allowed = threadSeenAt?.let { now - it < FROM_THREAD_MS } ?: false
            refused = false
        }
        if (senderShown && !refused) allowed = true
        if (author == null) author = authors.singleOrNull()
        if (author != null && authors.isNotEmpty() && author !in authors) {
            refused = true
            allowed = false
        }
        return allowed
    }

    private var refused = false

    companion object {
        /** L'expéditeur s'affiche un peu après la vidéo : venir d'une conversation suffit entre-temps. */
        const val FROM_THREAD_MS = 2_000L
    }
}
