package app.sansreels

/** Adresses à bloquer dans un navigateur. Pur, donc testable. */
object WebAddress {
    val BROWSERS = setOf(
        "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.brave.browser",
        "com.microsoft.emmx", "com.opera.browser", "com.opera.mini.native", "com.vivaldi.browser", "com.duckduckgo.mobile.android",
    )

    // Explorer : la grille, mais pas la recherche ni les mots-clés, qui sont en dessous.
    private val pages = mapOf(
        Block.REELS to """instagram\.com/([\w.]+/)?reels?(/.*)?""",
        Block.EXPLORE to """instagram\.com/explore/?""",
        Block.SHORTS to """youtube\.com/shorts(/.*)?""",
        Block.TIKTOK to """tiktok\.com(/([a-z]{2}(-[a-z]{2})?/?|foryou/?|(explore|discover|live)(/.*)?)?)?""",
    ).mapValues { (_, page) -> Regex("""^(https?://)?([a-z]+\.)?$page([?#].*)?$""", RegexOption.IGNORE_CASE) }

    /** Dans le navigateur, on ne ferme que ce qui est aussi bloqué dans les apps. */
    fun isBlocked(text: String, active: Set<Block>): Boolean {
        if (Block.WEB !in active) return false
        // Chrome peut glisser des caractères invisibles de sens d'écriture autour de l'adresse.
        val address = text.filter { it.code in 0x21..0x7E }
        return pages.any { (block, page) -> block in active && page.matches(address) }
    }
}
