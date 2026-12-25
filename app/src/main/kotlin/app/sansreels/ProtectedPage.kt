package app.sansreels

/** Un texte de la page qui contient le nom de l'app. */
data class Mention(val text: String, val viewId: String?, val clickable: Boolean = false)

/**
 * Pages système d'où l'on pourrait couper ou désinstaller l'app. Pur, donc testable.
 *
 * Dans les Réglages, une simple ligne de liste (toutes les applis…) reste accessible : seule la page
 * propre à l'app est protégée. Ailleurs (désinstallation, veille des applis), toute mention l'est.
 */
object ProtectedPage {
    const val SETTINGS = "com.android.settings"
    val PACKAGES = setOf(
        SETTINGS,
        "com.samsung.accessibility",
        "com.samsung.android.lool",
        "com.samsung.android.packageinstaller",
        "com.google.android.packageinstaller",
        "com.android.packageinstaller",
        "com.google.android.permissioncontroller",
        "com.android.permissioncontroller",
        "com.miui.securitycenter",
    )

    fun matches(packageName: String, appName: String, mentions: List<Mention>) = when {
        mentions.isEmpty() -> false
        packageName != SETTINGS && packageName != "com.samsung.accessibility" -> true
        else -> mentions.any { it.text.trim() != appName || !it.isListRow }
    }

    /** Les pages récentes des Réglages (Compose) n'ont pas d'identifiants : une ligne s'y reconnaît à ce qu'on peut la toucher. */
    private val Mention.isListRow get() = viewId == "android:id/title" || (viewId == null && clickable)
}
