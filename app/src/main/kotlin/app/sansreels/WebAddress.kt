package app.sansreels

/** Adresses à bloquer dans un navigateur. Pur, donc testable. */
object WebAddress {
    val BROWSERS = setOf(
        "com.android.chrome", "com.sec.android.app.sbrowser", "org.mozilla.firefox", "com.brave.browser",
        "com.microsoft.emmx", "com.opera.browser", "com.opera.mini.native", "com.vivaldi.browser", "com.duckduckgo.mobile.android",
    )

    // Réels, grille Explorer (mais pas la recherche ni les mots-clés, en dessous) et Shorts.
    private val blocked = Regex(
        """^(https?://)?([a-z]+\.)?(instagram\.com/(([\w.]+/)?reels?(/.*)?|explore/?)|youtube\.com/shorts(/.*)?)([?#].*)?$""",
        RegexOption.IGNORE_CASE,
    )

    // Chrome peut glisser des caractères invisibles de sens d'écriture autour de l'adresse.
    fun isBlocked(text: String) = blocked.matches(text.filter { it.code in 0x21..0x7E })
}
