package fauxinsta

import android.app.Activity
import android.graphics.Color
import android.graphics.drawable.GradientDrawable
import android.os.Bundle
import android.util.Log
import android.view.Gravity
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.View
import android.widget.Button
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.PopupWindow
import android.widget.ScrollView
import android.widget.TextView
import com.instagram.android.R

/** Reproduit la disposition relevée sur Instagram 459 : barre en pastille flottante, lecteur, panneau. */
class FakeActivity : Activity() {
    private val tabs = linkedMapOf(
        R.id.feed_tab to "Home", R.id.clips_tab to "Reels", R.id.direct_tab to "Messages",
        R.id.search_tab to "Rechercher", R.id.profile_tab to "Profil",
    )
    private lateinit var root: FrameLayout
    private lateinit var title: TextView
    private lateinit var sheets: FrameLayout
    private lateinit var bar: LinearLayout
    private lateinit var home: View
    private var following: View? = null
    private var viewer: View? = null
    private var thread: View? = null
    private var explore: View? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        if (packageName == "com.zhiliaoapp.musically") return openTikTok()
        root = FrameLayout(this)
        title = TextView(this).apply { textSize = 22f; setPadding(40, 160, 40, 40) }
        val feed = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(title)
            addView(action("Ouvrir un reel du fil") { openViewer(false) })
            addView(action("Ouvrir un short") { openShort() })
            addView(action("Ouvrir une story") { openStory() })
            addView(action("Ouvrir les commentaires") { openSheet() })
            repeat(12) { i ->
                addView(View(context).apply { setBackgroundColor(Color.HSVToColor(floatArrayOf(i * 30f, .3f, .95f))) }, -1, 500)
            }
        }
        // Fil d'accueil « Pour vous » : stories, publications, puis la barre du titre par-dessus.
        home = FrameLayout(this).apply {
            val posts = LinearLayout(context).apply {
                orientation = LinearLayout.VERTICAL
                setPadding(0, 266, 0, 0)
                addView(action("Story") { openStory() }.apply { id = R.id.reels_tray_container }, -1, 389)
                addView(feed)
            }
            addView(ScrollView(context).apply { id = R.id.sticky_header_list; addView(posts) }, FrameLayout.LayoutParams(-1, -1).apply { topMargin = 98 })
            addView(FrameLayout(context).apply {
                id = R.id.main_feed_action_bar; setBackgroundColor(Color.WHITE)
                addView(FrameLayout(context).apply {
                    id = R.id.action_bar_title_view
                    setOnClickListener { openTitleMenu(this) }
                    addView(TextView(context).apply { id = R.id.title_text; text = "Pour vous"; textSize = 22f })
                }, FrameLayout.LayoutParams(-2, -1, Gravity.CENTER))
            }, FrameLayout.LayoutParams(-1, 168).apply { topMargin = 98 })
        }
        root.addView(home)
        bar = LinearLayout(this).apply {
            id = R.id.tab_bar
            background = GradientDrawable().apply { cornerRadius = 72f; setColor(0xE6F3F4F6.toInt()) }
        }
        tabs.forEach { (tabId, name) ->
            bar.addView(FrameLayout(this).apply {
                id = tabId
                contentDescription = name
                setOnClickListener { select(tabId) }
                addView(ImageView(context).apply {
                    id = R.id.tab_icon
                    setBackgroundColor(if (tabId == R.id.clips_tab) Color.RED else Color.DKGRAY)
                }, FrameLayout.LayoutParams(72, 72, Gravity.CENTER))
            }, LinearLayout.LayoutParams(0, 144, 1f))
        }
        root.addView(bar, FrameLayout.LayoutParams(-1, 144, Gravity.BOTTOM).apply { setMargins(60, 0, 60, 144) })
        sheets = FrameLayout(this).apply { id = R.id.bottom_sheet_camera_container }
        root.addView(sheets)
        setContentView(root)
        select(R.id.feed_tab)
    }

    /** Faux TikTok : onglets en haut sur l'accueil seulement, barre en bas, aucun identifiant utile. */
    private fun openTikTok() {
        val page = FrameLayout(this)
        fun tab(name: String, chosen: Boolean, open: () -> Unit) = TextView(this).apply {
            text = name; textSize = 16f; gravity = Gravity.CENTER; isSelected = chosen; setTextColor(Color.WHITE)
            setOnClickListener { open() }
        }
        fun feed(chosen: String) {
            Log.i("FauxInsta", "tiktok $chosen")
            page.removeAllViews()
            page.setBackgroundColor(if (chosen == "Suivis") Color.BLUE else Color.MAGENTA)
            page.addView(action("Vidéo $chosen") { Log.i("FauxInsta", "vidéo touchée") }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            page.addView(LinearLayout(this).apply {
                listOf("Explorer", "Suivis", "Pour toi").forEach { addView(tab(it, it == chosen) { feed(it) }, LinearLayout.LayoutParams(0, -1, 1f)) }
            }, FrameLayout.LayoutParams(-1, 130).apply { topMargin = 100 })
        }
        fun other(name: String) {
            Log.i("FauxInsta", "tiktok $name")
            page.removeAllViews(); page.setBackgroundColor(Color.DKGRAY)
            page.addView(TextView(this).apply { text = name; textSize = 30f; setTextColor(Color.WHITE) }, FrameLayout.LayoutParams(-2, -2).apply { topMargin = 140 })
        }
        setContentView(LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(page, LinearLayout.LayoutParams(-1, 0, 1f))
            addView(LinearLayout(context).apply {
                setBackgroundColor(Color.BLACK)
                listOf("Accueil", "Boîte de réception", "Profil").forEach { name ->
                    addView(FrameLayout(context).apply {
                        contentDescription = if (name.startsWith("Bo")) "$name, 3 nouvelles notifications" else name
                        setOnClickListener { if (name == "Accueil") feed("Pour toi") else other(name) }
                        addView(TextView(context).apply { text = name; setTextColor(Color.WHITE) }, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
                    }, LinearLayout.LayoutParams(0, 150, 1f))
                }
            }, LinearLayout.LayoutParams(-1, -2).apply { bottomMargin = 130 })
        })
        feed("Pour toi")
    }

    private fun action(label: String, block: () -> Unit) = Button(this).apply { text = label; setOnClickListener { block() } }

    private fun select(tabId: Int) {
        Log.i("FauxInsta", "onglet ${tabs[tabId]}")
        // Comme sur le vrai : pour l'accueil, seule l'icône est parfois marquée.
        tabs.keys.forEach {
            findViewById<View>(it).isSelected = it == tabId && it != R.id.feed_tab
            findViewById<View>(it).findViewById<View>(R.id.tab_icon).isSelected = it == tabId
        }
        home.visibility = if (tabId == R.id.feed_tab || tabId == R.id.clips_tab) View.VISIBLE else View.GONE
        title.text = "Onglet : ${tabs[tabId]}"
        closeViewer()
        thread?.let(root::removeView); thread = null
        explore?.let(root::removeView); explore = null
        if (tabId == R.id.clips_tab) openViewer(true)
        if (tabId == R.id.direct_tab) openThread()
        if (tabId == R.id.search_tab) openExplore()
    }

    /** Petite fenêtre séparée, comme sur le vrai. */
    private fun openTitleMenu(anchor: View) {
        val menu = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.LTGRAY) }
        val popup = PopupWindow(menu, 481, 336, true)
        listOf("Suivi(e)", "Favoris").forEach { name ->
            menu.addView(FrameLayout(this).apply {
                id = R.id.context_menu_item; contentDescription = name
                addView(TextView(context).apply { id = R.id.context_menu_item_label; text = name; textSize = 20f })
                setOnClickListener { popup.dismiss(); openFollowing(name) }
            }, -1, 168)
        }
        Log.i("FauxInsta", "menu ouvert")
        popup.showAsDropDown(anchor)
    }

    private fun openFollowing(name: String) {
        Log.i("FauxInsta", "fil $name ouvert")
        bar.visibility = View.GONE
        home.visibility = View.GONE
        following = FrameLayout(this).apply {
            setBackgroundColor(Color.WHITE)
            addView(ScrollView(context).apply {
                id = R.id.sticky_header_list
                addView(LinearLayout(context).apply {
                    orientation = LinearLayout.VERTICAL; setPadding(0, 266, 0, 0)
                    addView(action("Ouvrir un reel suivi") { openViewer(false) })
                    repeat(12) { i -> addView(View(context).apply { setBackgroundColor(Color.HSVToColor(floatArrayOf(i * 30f, .6f, .8f))) }, -1, 500) }
                })
            }, FrameLayout.LayoutParams(-1, -1).apply { topMargin = 98 })
            addView(LinearLayout(context).apply {
                id = R.id.action_bar_container; setBackgroundColor(Color.WHITE)
                addView(Button(context).apply { id = R.id.action_bar_button_back; text = "<"; setOnClickListener { closeFollowing() } }, 168, 168)
                addView(TextView(context).apply { id = R.id.action_bar_title; text = name; textSize = 22f })
            }, FrameLayout.LayoutParams(-1, 168).apply { topMargin = 98 })
        }
        root.addView(following, 1)
    }

    private fun closeFollowing() {
        following?.let(root::removeView); following = null
        home.visibility = View.VISIBLE; bar.visibility = View.VISIBLE
    }

    private fun openViewer(inTab: Boolean) {
        Log.i("FauxInsta", "reel ouvert")
        viewer = TextView(this).apply {
            id = R.id.clips_viewer_view_pager
            text = "REEL"; textSize = 60f; gravity = Gravity.CENTER
            setTextColor(Color.WHITE); setBackgroundColor(Color.MAGENTA)
        }
        bar.visibility = if (inTab) View.VISIBLE else View.GONE
        root.addView(viewer, if (following != null) 2 else 1, FrameLayout.LayoutParams(-1, -1).apply { bottomMargin = 288 })
    }

    private fun openShort() {
        viewer = TextView(this).apply {
            id = R.id.reel_recycler; text = "SHORT"; textSize = 60f; gravity = Gravity.CENTER; setBackgroundColor(Color.RED)
        }
        Log.i("FauxInsta", "short ouvert")
        root.addView(viewer)
    }

    private fun openThread() {
        thread = LinearLayout(this).apply {
            id = R.id.thread_view_root; orientation = LinearLayout.VERTICAL; setBackgroundColor(Color.WHITE)
            addView(TextView(context).apply { id = R.id.direct_thread_header; text = "Conversation"; textSize = 26f; setPadding(40, 160, 40, 40) })
            addView(action("Voir le reel reçu") { openShared() })
        }
        root.addView(thread, 1, FrameLayout.LayoutParams(-1, -1))
    }

    /** Lecteur ouvert depuis un message : balayer vers le haut passe au réel suivant, d'un autre auteur. */
    private fun openShared() {
        Log.i("FauxInsta", "reel reçu ouvert")
        bar.visibility = View.GONE
        val author = TextView(this).apply { id = R.id.clips_author_username; text = "auteur1"; textSize = 26f; setTextColor(Color.WHITE) }
        val pager = FrameLayout(this).apply {
            id = R.id.clips_viewer_view_pager; setBackgroundColor(Color.BLUE)
            addView(author, FrameLayout.LayoutParams(-2, -2, Gravity.CENTER))
            var from = 0f
            setOnTouchListener { _, e ->
                if (e.action == MotionEvent.ACTION_DOWN) from = e.y
                if (e.action == MotionEvent.ACTION_UP && from - e.y > 200) next(author)
                true
            }
        }
        viewer = FrameLayout(this).apply {
            addView(pager, FrameLayout.LayoutParams(-1, -1).apply { topMargin = 98; bottomMargin = 288 })
            addView(TextView(context).apply { id = R.id.sender_username_or_fullname; text = "ami"; textSize = 20f }, FrameLayout.LayoutParams(-2, -2).apply { setMargins(286, 134, 0, 0) })
            addView(Button(context).apply { id = R.id.reel_viewer_message_composer; text = "Répondre"; setOnClickListener { Log.i("FauxInsta", "répondre touché") } }, FrameLayout.LayoutParams(-1, 150, Gravity.BOTTOM).apply { bottomMargin = 130 })
        }
        root.addView(viewer)
        // Touche N du clavier : le réel suivant arrive sans qu'on balaye.
        nextReel = { next(author) }
    }

    private var nextReel: (() -> Unit)? = null
    private fun next(author: TextView) { author.text = "auteur2"; Log.i("FauxInsta", "reel suivant") }
    override fun onKeyUp(keyCode: Int, event: KeyEvent) =
        if (keyCode == KeyEvent.KEYCODE_N) { nextReel?.invoke(); true } else super.onKeyUp(keyCode, event)

    private fun openExplore() {
        explore = FrameLayout(this).apply {
            setBackgroundColor(Color.GREEN)
            addView(Button(context).apply {
                id = R.id.explore_action_bar_container; text = "Rechercher"
                setOnClickListener { Log.i("FauxInsta", "recherche touchée") }
            }, FrameLayout.LayoutParams(-1, 120).apply { topMargin = 98 })
            setOnClickListener { Log.i("FauxInsta", "grille touchée") }
        }
        root.addView(explore, 1, FrameLayout.LayoutParams(-1, -1))
    }

    private fun closeViewer() {
        viewer?.let(root::removeView)
        viewer = null
        bar.visibility = View.VISIBLE
    }

    private fun openStory() {
        bar.visibility = View.GONE
        sheets.addView(TextView(this).apply {
            id = R.id.reel_viewer_root; text = "STORY"; textSize = 60f; gravity = Gravity.CENTER; setBackgroundColor(Color.CYAN)
        })
    }

    private fun openSheet() {
        sheets.addView(TextView(this).apply {
            text = "COMMENTAIRES"; textSize = 30f; gravity = Gravity.CENTER; setBackgroundColor(Color.YELLOW)
        }, FrameLayout.LayoutParams(-1, 1300, Gravity.BOTTOM))
    }

    @Deprecated("Suffisant pour un banc d'essai")
    override fun onBackPressed() {
        when {
            sheets.childCount > 0 -> { sheets.removeAllViews(); bar.visibility = View.VISIBLE }
            viewer != null -> { Log.i("FauxInsta", "reel fermé par Retour"); closeViewer(); if (following != null) bar.visibility = View.GONE }
            following != null -> closeFollowing()
            else -> finish()
        }
    }
}
