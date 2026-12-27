package app.sansreels

import android.accessibilityservice.AccessibilityService
import android.content.res.Configuration
import android.graphics.Bitmap
import android.graphics.Color
import android.graphics.Rect
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.os.PowerManager
import android.os.SystemClock
import android.view.Display
import android.view.WindowInsets
import android.view.WindowManager
import android.view.accessibility.AccessibilityEvent
import android.view.accessibility.AccessibilityNodeInfo
import android.view.accessibility.AccessibilityWindowInfo
import java.util.concurrent.ExecutorService
import java.util.concurrent.Executors

class ReelsBlockerService : AccessibilityService() {
    private val main = Handler(Looper.getMainLooper())
    private val evaluate = Runnable { evaluate() }
    private val instagramGuard = ReelsGuard()
    private val youtubeGuard = ReelsGuard()
    private val webGuard = ReelsGuard()
    private val settingsGuard = ReelsGuard()
    private val sharedReel = SharedReel()
    private lateinit var lock: Lock
    private lateinit var background: ExecutorService
    private lateinit var iconMask: IconMask
    private lateinit var reelCover: TextCover
    private lateinit var shield: ReelShield
    private lateinit var exploreCover: TextCover
    private lateinit var feedCover: TextCover
    private lateinit var tiktokCover: TextCover
    private lateinit var settingsCover: TextCover
    private val overlays get() = listOf(iconMask, reelCover, shield, exploreCover, feedCover, tiktokCover, settingsCover)

    private lateinit var reelsTime: ReelsTime
    private lateinit var blocks: Blocks
    /** Les blocages choisis, relus à chaque vérification. */
    private var active = emptySet<Block>()
    /** Un réel est ouvert et autorisé. */
    private var reelOpen = false
    /** Dernière fois qu'un réel décompté était à l'écran ; 0 s'il n'y en a plus. */
    private var reelSeenAt = 0L
    /** On attend le menu d'Instagram pour y toucher « Suivi(e) », jusqu'à cette heure ; 0 si on n'attend rien. */
    private var menuDeadline = 0L
    private var menuFailed = false
    private var feedCoveredAt = -MENU_OPENING_MS
    private var iconMaskedAt = -MENU_OPENING_MS

    /** TikTok vient d'être ouvert : s'il s'ouvre sur « Pour toi », on passe une fois aux messages. */
    private var tiktokOpening = true

    private var lastEvaluation = 0L
    private var retriesLeft = 0
    private var nextSample = 0L
    private var sampleInterval = MIN_SAMPLE_MS

    override fun onServiceConnected() {
        background = Executors.newSingleThreadExecutor()
        iconMask = IconMask(this)
        reelCover = TextCover(this, R.drawable.ic_video_off, R.string.blocked, dark = true)
        shield = ReelShield(this) { performGlobalAction(GLOBAL_ACTION_BACK) }
        exploreCover = TextCover(this, R.drawable.ic_search, R.string.explore_hidden, dark = false)
        feedCover = TextCover(this, R.drawable.ic_video_off, R.string.feed_hidden, dark = false).apply { onButton(::askFollowing) }
        tiktokCover = TextCover(this, R.drawable.ic_video_off, R.string.tiktok_hidden, dark = false).apply {
            say(getString(R.string.tiktok_hidden), getString(R.string.tiktok_open))
            onButton { windows.mapNotNull { it.root }.firstOrNull { it.packageName in TikTokFeed.PACKAGES }?.let(::openInbox) }
        }
        settingsCover = TextCover(this, R.drawable.ic_lock, R.string.settings_protected, dark = false)
        lock = lock()
        reelsTime = reelsTime()
        blocks = blocks()
        schedule(0)
    }

    override fun onAccessibilityEvent(event: AccessibilityEvent) {
        // Les changements de fenêtres (sans nom de paquet) disent quand Instagram arrive ou part.
        if (event.eventType != AccessibilityEvent.TYPE_WINDOWS_CHANGED && event.packageName !in WATCHED) return
        retriesLeft = RETRIES
        schedule((lastEvaluation + THROTTLE_MS - SystemClock.uptimeMillis()).coerceAtLeast(0))
    }

    override fun onInterrupt() = Unit

    override fun onDestroy() {
        main.removeCallbacksAndMessages(null)
        if (::iconMask.isInitialized) {
            overlays.forEach(Overlay::hide)
            reelsTime.save()
            background.shutdown()
        }
        super.onDestroy()
    }

    /** Ne repousse jamais une vérification déjà prévue plus tôt : une vidéo émet des événements en continu. */
    private var scheduledAt = Long.MAX_VALUE

    private fun schedule(delay: Long) {
        val at = SystemClock.uptimeMillis() + delay
        if (at >= scheduledAt) return
        main.removeCallbacks(evaluate)
        scheduledAt = at
        main.postAtTime(evaluate, at)
    }

    private fun evaluate() {
        scheduledAt = Long.MAX_VALUE
        lastEvaluation = SystemClock.uptimeMillis()
        // Sinon Android peut nous resservir un écran périmé (panneau déjà refermé, par exemple).
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) clearCache()

        val windows = windows // de la plus haute à la plus basse
        val roots = windows.filter { it.type == AccessibilityWindowInfo.TYPE_APPLICATION }
            .mapNotNull { window -> window.root?.takeIf { it.packageName in WATCHED }?.let { window to it } }
        val paused = lock.pauseLeft > 0
        active = blocks.active

        protectSettings(roots)
        val youtube = roots.firstOrNull { it.second.packageName == YOUTUBE }.takeUnless { paused || Block.SHORTS !in active }
        // Menu du titre ouvert : Android ne montre plus que lui, pas la page derrière. On laisse alors nos caches en place.
        val menu = roots.firstOrNull { it.second.isMenu() }?.second.takeUnless { paused }
        val instagram = roots.firstOrNull { it.second.packageName == INSTAGRAM && !it.second.isMenu() }.takeUnless { paused }
        val shorts = youtube?.let { (window, root) -> shortsPlayer(root, windows.above(window)) }
        act(youtubeGuard.decide(shorts != null, false, lastEvaluation), null)
        reelOpen = false
        if (instagram == null) countReels(false)
        val reel = instagram?.let { (window, root) -> handleInstagram(root, windows.above(window)) }
        val feed = instagram?.let { (window, root) -> feedOnScreen(root, windows.above(window)) }.takeIf { reel == null && !reelOpen && Block.FOR_YOU in active }
        pickFollowing(menu)
        if (menu != null) keepCovers(menu) else handleFeed(feed)
        if (instagram != null && iconMask.shown) iconMaskedAt = lastEvaluation
        if (instagram == null && menu == null) listOf(iconMask, shield, exploreCover).forEach(Overlay::hide)
        handleTikTok(roots.firstOrNull { it.second.packageName in TikTokFeed.PACKAGES }.takeUnless { paused || Block.TIKTOK !in active }, windows)
        val web = roots.firstOrNull { it.second.packageName in WebAddress.BROWSERS }.takeUnless { paused || Block.WEB !in active }
            ?.let { (window, root) -> blockedPage(root)?.takeUnless { windows.above(window).cover(it.centerX(), it.centerY()) } }
        act(webGuard.decide(web != null, false, lastEvaluation), null)
        (reel ?: shorts ?: web)?.let(reelCover::show) ?: reelCover.hide()

        when {
            // Filet de sécurité si un événement manque : nos fenêtres ne doivent jamais rester en trop.
            reelCover.shown || tiktokCover.shown || settingsCover.shown || menuDeadline > 0 -> schedule(RECHECK_COVER_MS)
            roots.isNotEmpty() -> schedule(RECHECK_MS)
            // Une app qui arrive au premier plan n'est pas lisible tout de suite.
            retriesLeft-- > 0 -> schedule(RETRY_MS)
        }
    }

    /** Le petit menu « Suivi(e) / Favoris », qui est une fenêtre à part. */
    private fun AccessibilityNodeInfo.isMenu() = packageName == INSTAGRAM && allById("context_menu_item").isNotEmpty()

    private class Feed(val chosen: Boolean, val area: Rect)

    /**
     * Le fil affiché et la zone de ses publications. Celui de l'accueil (« Pour vous ») partage l'écran avec les
     * stories et la barre d'onglets ; « Suivi(e) » est un écran à part, sans barre d'onglets.
     */
    private fun feedOnScreen(root: AccessibilityNodeInfo, above: List<AccessibilityWindowInfo>): Feed? {
        val list = root.byId("sticky_header_list") ?: root.byId("refreshable_container") ?: return null
        val page = list.bounds()
        val screen = root.bounds()
        if (page.left != screen.left || page.right != screen.right) return null // balayage entre onglets
        val tab = root.byId("feed_tab")
        // Ces barres se replient au défilement : présentes, mais plus visibles.
        val homeBar = root.anyById("main_feed_action_bar")?.takeIf { it.bounds().run { left == screen.left && right == screen.right } }
        val chosen = when {
            tab != null && tab.isActive() && homeBar != null && root.byId("action_bar_button_back") == null ->
                FollowingFeed.isFollowing(root.anyById("title_text")?.text)
            tab == null && FollowingFeed.isFollowing(root.anyById("action_bar_title")?.text) -> true
            else -> return null
        }
        val top = root.byId("reels_tray_container").takeIf { tab != null } ?: homeBar?.takeIf { it.isVisibleToUser }
            ?: root.byId("action_bar_container")
        val area = Rect(
            page.left, maxOf(page.top, top?.bounds()?.bottom ?: 0), page.right,
            if (tab != null) tab.bounds().top - dp(8) else minOf(page.bottom, screen.bottom - navigationBar()),
        )
        val covered = area.height() <= 0 || above.cover(area.centerX(), area.centerY()) ||
            list.isCoveredInside(area.centerX(), area.centerY()) ||
            tab != null && tab.bounds().let { tab.isCoveredInside(it.centerX(), it.centerY()) }
        return if (covered) null else Feed(chosen, area)
    }

    /** Seul « Pour vous » est caché : le fil des suivis reste toujours ouvert. */
    private fun handleFeed(feed: Feed?) {
        if (feed?.chosen == true) menuFailed = false
        if (feed == null || feed.chosen) {
            feedCover.hide()
            return
        }
        if (menuFailed) feedCover.say(getString(R.string.feed_manual), null)
        else feedCover.say(getString(R.string.feed_hidden), getString(R.string.feed_open))
        feedCover.show(feed.area)
        feedCoveredAt = lastEvaluation
    }

    private fun reelsAllowed() = Block.REELS !in active || reelsTime.left > 0

    /** Décompte le temps du jour tant qu'un réel est regardé, écran allumé. */
    private fun countReels(watching: Boolean) {
        val counting = watching && getSystemService(PowerManager::class.java).isInteractive
        if (counting && reelSeenAt > 0) reelsTime.spend((lastEvaluation - reelSeenAt).coerceAtMost(MAX_REEL_STEP_MS))
        if (!counting && reelSeenAt > 0) reelsTime.save()
        reelSeenAt = if (counting) lastEvaluation else 0
    }

    /** Instagram est illisible le temps que son menu s'ouvre, et nos caches ont pu être retirés : on les remet. */
    private fun keepCovers(menu: AccessibilityNodeInfo) {
        if (!reelsAllowed() && (iconMask.shown || lastEvaluation - iconMaskedAt < MENU_OPENING_MS)) {
            iconMaskedAt = lastEvaluation
            iconMask.restore()
        }
        if (feedCover.shown || lastEvaluation - feedCoveredAt < MENU_OPENING_MS) {
            feedCoveredAt = lastEvaluation
            feedCover.restore(below = menu.bounds().bottom)
        }
    }

    /** Bouton « Voir les suivis » : ouvre le menu du titre d'Instagram, [pickFollowing] y choisit la bonne ligne. */
    private fun askFollowing() {
        val roots = windows.mapNotNull { it.root }.filter { it.packageName == INSTAGRAM }
        val opened = roots.any { it.isMenu() } || // déjà ouvert à la main
            roots.firstNotNullOfOrNull { it.anyById("action_bar_title_view") }
                ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
        if (opened) menuDeadline = SystemClock.uptimeMillis() + MENU_WAIT_MS else menuFailed = true
        schedule(0)
    }

    private fun pickFollowing(menu: AccessibilityNodeInfo?) {
        if (menuDeadline == 0L) return
        val item = menu?.allById("context_menu_item")?.firstOrNull { item ->
            FollowingFeed.isFollowing(item.contentDescription) ||
                item.allById("context_menu_item_label").any { FollowingFeed.isFollowing(it.text) }
        }
        if (item?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true) menuDeadline = 0
        else if (lastEvaluation > menuDeadline) {
            menuDeadline = 0
            menuFailed = true
        }
    }

    private fun navigationBar() = getSystemService(WindowManager::class.java).maximumWindowMetrics.windowInsets
        .getInsets(WindowInsets.Type.navigationBars()).bottom

    /** Tant qu'un code est posé (même pendant une pause), on ne peut ni couper ni désinstaller l'app. */
    private fun protectSettings(roots: List<Pair<AccessibilityWindowInfo, AccessibilityNodeInfo>>) {
        val name = getString(R.string.app_name)
        val page = if (!lock.isSet) null else roots.firstOrNull { (_, root) ->
            root.packageName in ProtectedPage.PACKAGES && ProtectedPage.matches(
                root.packageName.toString(), name, root.mentions(name),
            )
        }
        if (page != null) settingsCover.show(Rect().also(page.first::getBoundsInScreen)) else settingsCover.hide()
        act(settingsGuard.decide(page != null, false, lastEvaluation), null)
    }

    /** Parcours à la main : findAccessibilityNodeInfosByText ne voit rien dans les pages Compose. */
    private fun AccessibilityNodeInfo.mentions(name: String): List<Mention> {
        val found = mutableListOf<Mention>()
        val queue = ArrayDeque(listOf(this to false))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_NODES) {
            val (node, parentClickable) = queue.removeFirst()
            val clickable = parentClickable || node.isClickable
            val text = (node.text ?: node.contentDescription ?: "").toString()
            if (text.contains(name, ignoreCase = true) && node.isVisibleToUser) {
                found += Mention(text, node.viewIdResourceName, clickable)
            }
            for (i in 0 until node.childCount) node.getChild(i)?.let { queue += it to clickable }
        }
        return found
    }

    /** Cache « Pour toi », Explorer et LIVE sur l'accueil de TikTok. Les onglets et la barre du bas restent utilisables. */
    private fun handleTikTok(tiktok: Pair<AccessibilityWindowInfo, AccessibilityNodeInfo>?, windows: List<AccessibilityWindowInfo>) {
        val root = tiktok?.second
        val screen = root?.bounds()
        val area = screen?.let { TikTokFeed.hidden(root.labels().map { (label, _) -> label }, it.top, it.bottom) }
            ?.let { Rect(screen.left, it.top, screen.right, it.bottom) }
            ?.takeUnless { windows.above(tiktok.first).cover(it.centerX(), it.centerY()) }
        if (root == null) tiktokOpening = true
        if (root == null || area == null) {
            tiktokCover.hide()
            return
        }
        tiktokCover.show(area)
        if (tiktokOpening) tiktokOpening = !openInbox(root)
    }

    private fun openInbox(root: AccessibilityNodeInfo): Boolean {
        val screen = root.bounds()
        val inbox = root.labels().firstOrNull { (label, _) -> TikTokFeed.isInbox(label, screen.top, screen.bottom) }?.second
        return generateSequence(inbox) { it.parent }.take(MAX_PARENTS).firstOrNull { it.isClickable }
            ?.performAction(AccessibilityNodeInfo.ACTION_CLICK) == true
    }

    /** Les textes visibles et leur vue. Un onglet peut être marqué lui-même, sur son parent direct ou sur son contenu. */
    private fun AccessibilityNodeInfo.labels(): List<Pair<ScreenLabel, AccessibilityNodeInfo>> {
        val found = mutableListOf<Pair<ScreenLabel, AccessibilityNodeInfo>>()
        val queue = ArrayDeque(listOf(this to false))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_NODES) {
            val (node, parentSelected) = queue.removeFirst()
            if (!node.isVisibleToUser) continue
            val children = (0 until node.childCount).mapNotNull(node::getChild)
            val text = (node.contentDescription ?: node.text)?.toString()
            if (!text.isNullOrBlank()) {
                val selected = parentSelected || node.isSelected || children.any { it.isSelected }
                found += node.bounds().run { ScreenLabel(text, selected, top, bottom) } to node
            }
            children.forEach { queue += it to node.isSelected }
        }
        return found
    }

    private fun shortsPlayer(root: AccessibilityNodeInfo, above: List<AccessibilityWindowInfo>) =
        SHORTS_IDS.firstNotNullOfOrNull { root.byId(it, YOUTUBE)?.bounds()?.takeIf { area -> area.fills(root) } }
            ?.takeUnless { above.cover(it.centerX(), it.centerY()) }

    /**
     * La page web à cacher si l'adresse affichée est celle d'un réel ou d'un Short. On ne lit que ce qui entoure
     * la page, jamais son contenu, et rien pendant la saisie d'une adresse (les suggestions sont aussi des adresses).
     */
    private fun blockedPage(root: AccessibilityNodeInfo): Rect? {
        var page: Rect? = null
        var blocked = false
        val queue = ArrayDeque(listOf(root))
        var visited = 0
        while (queue.isNotEmpty() && visited++ < MAX_NODES) {
            val node = queue.removeFirst()
            if (!node.isVisibleToUser) continue
            if (node.className == "android.webkit.WebView") {
                page = page ?: node.bounds()
                continue
            }
            if (node.isEditable && node.isFocused) return null
            blocked = blocked || listOf(node.text, node.contentDescription).any { it != null && WebAddress.isBlocked(it.toString(), active) }
            for (i in 0 until node.childCount) node.getChild(i)?.let(queue::add)
        }
        return page.takeIf { blocked }
    }

    /** Renvoie la zone du réel à cacher, s'il y en a un. Tant qu'il reste du temps, les réels sont ouverts et décomptés. */
    private fun handleInstagram(root: AccessibilityNodeInfo, above: List<AccessibilityWindowInfo>): Rect? {
        val screen = root.bounds()
        val tab = root.byId("clips_tab")
        // Pendant un balayage entre onglets, le lecteur n'est visible que par un bord.
        val viewer = root.byId("clips_viewer_view_pager")?.bounds()?.takeIf { it.fills(root) }
        val tabSelected = tab?.isActive() == true
        val shared = !tabSelected && sharedReel.allows(
            viewer = viewer != null,
            inThread = root.byId("thread_view_root") != null || root.byId("direct_thread_header") != null,
            senderShown = viewer != null &&
                (root.byId("sender_username_or_fullname") ?: root.byId("reel_viewer_message_composer")) != null,
            authors = if (viewer == null) emptyList() else root.allById("clips_author_username")
                .mapNotNull { it.text?.toString() }.distinct(),
            now = lastEvaluation,
        )
        // « Retour » irait à ce qui est posé devant, pas à Instagram.
        val reachable = viewer?.takeUnless { above.cover(it.centerX(), it.centerY()) }
        if (reachable != null && shared && Block.REELS in active) shield.show(reachable) else shield.hide()
        val allowed = reelsAllowed()
        val watching = allowed && reachable != null && !shared
        reelOpen = watching
        countReels(watching && Block.REELS in active)
        val blocked = reachable.takeUnless { shared || allowed }
        val onReelsTab = !allowed && tabSelected && !above.cover(screen.centerX(), screen.centerY())
        act(instagramGuard.decide(blocked != null, onReelsTab, lastEvaluation), root.byId("feed_tab"))
        if (watching || Block.EXPLORE !in active) exploreCover.hide() else hideExplore(root, screen, above)
        if (allowed) iconMask.hide() else maskIcon(tab, above)
        return blocked
    }

    /** La grille de suggestions sous la barre de recherche ; chercher un compte reste possible. */
    private fun hideExplore(root: AccessibilityNodeInfo, screen: Rect, above: List<AccessibilityWindowInfo>) {
        val searchBar = root.byId("explore_action_bar_container")
        val tab = root.byId("search_tab")
        val area = if (searchBar == null || tab?.isActive() != true) null
        else Rect(screen.left, searchBar.bounds().bottom, screen.right, tab.bounds().top - dp(8))
        // Si Instagram pose un panneau devant, il couvre aussi la barre d'onglets.
        val covered = tab != null && tab.bounds().let { tab.isCoveredInside(it.centerX(), it.centerY()) }
        if (area == null || area.height() <= 0 || covered || above.cover(area.centerX(), area.centerY())) exploreCover.hide()
        else exploreCover.show(area)
    }

    private fun act(action: Action, homeTab: AccessibilityNodeInfo?) {
        when (action) {
            Action.NONE -> Unit
            Action.BACK -> performGlobalAction(GLOBAL_ACTION_BACK)
            Action.LEAVE_APP -> performGlobalAction(GLOBAL_ACTION_HOME)
            Action.HOME_TAB ->
                if (homeTab?.performAction(AccessibilityNodeInfo.ACTION_CLICK) != true) performGlobalAction(GLOBAL_ACTION_BACK)
        }
    }

    private fun maskIcon(tab: AccessibilityNodeInfo?, above: List<AccessibilityWindowInfo>) {
        val area = tab?.bounds()
        if (area == null || area.isEmpty || above.cover(area.centerX(), area.centerY()) ||
            tab.isCoveredInside(area.centerX(), area.centerY())
        ) {
            iconMask.hide()
            return
        }
        val icon = tab.findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/tab_icon").firstOrNull()?.bounds()
            ?: Rect(area).apply { val d = (height() / 4); inset((width() - 2 * d) / 2, (height() - 2 * d) / 2) }
        if (iconMask.show(area, icon, defaultBarColor())) {
            nextSample = 0
            sampleInterval = MIN_SAMPLE_MS
        }
        sampleColor()
    }

    /** Relève la couleur de la barre de part et d'autre de l'icône, pour que le cache s'y fonde. */
    private fun sampleColor() {
        val now = SystemClock.uptimeMillis()
        val points = iconMask.samplePoints()
        if (now < nextSample || points == null) return
        nextSample = now + sampleInterval
        takeScreenshot(Display.DEFAULT_DISPLAY, background, object : TakeScreenshotCallback {
            override fun onSuccess(screenshot: ScreenshotResult) {
                val colors = screenshot.hardwareBuffer.use { buffer ->
                    val bitmap = Bitmap.wrapHardwareBuffer(buffer, screenshot.colorSpace)
                        ?.copy(Bitmap.Config.ARGB_8888, false) ?: return
                    points.map { (x, y) ->
                        if (x !in 0 until bitmap.width || y !in 0 until bitmap.height) return
                        bitmap.getPixel(x, y)
                    }.also { bitmap.recycle() }
                }
                main.post {
                    if (iconMask.samplePoints() != points) return@post // a bougé ou disparu entre-temps
                    // Barre unie : inutile de reprendre une capture toutes les secondes.
                    sampleInterval = if (iconMask.setColors(colors[0], colors[1])) MIN_SAMPLE_MS
                    else (sampleInterval * 2).coerceAtMost(MAX_SAMPLE_MS)
                }
            }

            override fun onFailure(errorCode: Int) = Unit // on garde la couleur précédente
        })
    }

    private fun defaultBarColor(): Int {
        val night = resources.configuration.uiMode and Configuration.UI_MODE_NIGHT_MASK
        return if (night == Configuration.UI_MODE_NIGHT_YES) Color.BLACK else Color.WHITE
    }

    private fun AccessibilityNodeInfo.allById(id: String, app: String = INSTAGRAM) =
        findAccessibilityNodeInfosByViewId("$app:id/$id").filter { it.isVisibleToUser }

    /** Selon les moments, Instagram marque l'onglet lui-même ou seulement son icône. */
    private fun AccessibilityNodeInfo.isActive() =
        isSelected || findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/tab_icon").any { it.isSelected }

    private fun AccessibilityNodeInfo.anyById(id: String) =
        findAccessibilityNodeInfosByViewId("$INSTAGRAM:id/$id").firstOrNull()

    private fun AccessibilityNodeInfo.byId(id: String, app: String = INSTAGRAM) = allById(id, app).firstOrNull()

    private fun Rect.fills(root: AccessibilityNodeInfo) =
        root.bounds().let { width() >= it.width() / 2 && height() >= it.height() / 2 }

    /** Volet de notifications, clavier, autre app en fenêtre… : ce qui est posé par-dessus [window]. */
    private fun List<AccessibilityWindowInfo>.above(window: AccessibilityWindowInfo) = filter {
        it.layer > window.layer && it.type != AccessibilityWindowInfo.TYPE_ACCESSIBILITY_OVERLAY
    }

    private fun AccessibilityNodeInfo.bounds() = Rect().also(::getBoundsInScreen)

    private fun List<AccessibilityWindowInfo>.cover(x: Int, y: Int) =
        any { window -> Rect().also(window::getBoundsInScreen).contains(x, y) }

    /**
     * Vrai si Instagram a lui-même posé quelque chose devant la barre (panneau de commentaires, menu…).
     * On remonte les parents et on regarde les voisins dessinés après. Un conteneur vide ne compte
     * pas : Instagram en garde en permanence au-dessus de la barre (bottom_sheet_camera_container).
     */
    private fun AccessibilityNodeInfo.isCoveredInside(x: Int, y: Int): Boolean {
        var child = this
        while (true) {
            val parent = child.parent ?: return false
            for (i in 0 until parent.childCount) {
                val sibling = parent.getChild(i) ?: continue
                // Les enfants arrivent triés par position : seul drawingOrder dit qui est devant.
                if (sibling.drawingOrder > child.drawingOrder && sibling.isAt(x, y) &&
                    (0 until sibling.childCount).any { sibling.getChild(it)?.isAt(x, y) == true }
                ) return true
            }
            child = parent
        }
    }

    private fun AccessibilityNodeInfo.isAt(x: Int, y: Int) = isVisibleToUser && bounds().contains(x, y)

    private companion object {
        const val INSTAGRAM = "com.instagram.android"
        const val YOUTUBE = "com.google.android.youtube"
        val SHORTS_IDS = listOf("reel_recycler", "reel_watch_player", "reel_player_page_container")
        val WATCHED = ProtectedPage.PACKAGES + WebAddress.BROWSERS + TikTokFeed.PACKAGES + INSTAGRAM + YOUTUBE
        const val THROTTLE_MS = 100L
        const val RETRIES = 10
        const val RETRY_MS = 300L
        const val MAX_NODES = 1500
        const val MAX_PARENTS = 4
        const val RECHECK_MS = 1_000L
        const val RECHECK_COVER_MS = 200L
        const val MAX_REEL_STEP_MS = 2_000L // au-delà, le service dormait : aucun réel n'était regardé
        const val MENU_WAIT_MS = 3_000L
        const val MENU_OPENING_MS = 8_000L
        const val MIN_SAMPLE_MS = 1_200L // Android refuse plus d'une capture par seconde
        const val MAX_SAMPLE_MS = 10_000L
    }
}
