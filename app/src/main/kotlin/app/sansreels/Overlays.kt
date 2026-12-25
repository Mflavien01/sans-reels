package app.sansreels

import android.content.Context
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Rect
import android.graphics.drawable.GradientDrawable
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.WindowManager
import android.view.WindowManager.LayoutParams
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout

/** Fenêtre posée par-dessus Instagram, en coordonnées écran. Elle avale les touches sur sa surface. */
open class Overlay(protected val context: Context, private val view: View) {
    private val windowManager = context.getSystemService(WindowManager::class.java)
    protected var area: Rect? = null
        private set
    private var last: Rect? = null
    val shown get() = area != null

    protected fun place(target: Rect) {
        if (target == area) return
        val params = LayoutParams(
            target.width(), target.height(), target.left, target.top,
            LayoutParams.TYPE_ACCESSIBILITY_OVERLAY,
            LayoutParams.FLAG_NOT_FOCUSABLE or LayoutParams.FLAG_NOT_TOUCH_MODAL or
                LayoutParams.FLAG_LAYOUT_IN_SCREEN or LayoutParams.FLAG_LAYOUT_NO_LIMITS,
            PixelFormat.TRANSLUCENT,
        ).apply {
            gravity = Gravity.TOP or Gravity.LEFT
            fitInsetsTypes = 0
            layoutInDisplayCutoutMode = LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_ALWAYS
            windowAnimations = 0
        }
        if (shown) windowManager.updateViewLayout(view, params) else windowManager.addView(view, params)
        area = Rect(target)
        last = area
    }

    /** Se remet là où il était, sans recouvrir ce qui se trouve au-dessus de [below]. */
    fun restore(below: Int = 0) {
        last?.let { place(Rect(it.left, maxOf(it.top, below).coerceAtMost(it.bottom - 1), it.right, it.bottom)) }
    }

    fun hide() {
        if (!shown) return
        windowManager.removeViewImmediate(view)
        area = null
    }

    protected fun dp(value: Int) = context.dp(value)
}

/** Rend tout l'onglet intouchable, mais ne repeint que l'icône : la barre d'Instagram est une pastille flottante. */
class IconMask private constructor(context: Context, frame: FrameLayout) : Overlay(context, frame) {
    constructor(context: Context) : this(context, FrameLayout(context))

    private val patch = View(context).also { frame.addView(it) }
    private var icon: Rect? = null
    private var colors: Pair<Int, Int>? = null

    /** Renvoie vrai si le cache vient d'apparaître ou de changer de place. */
    fun show(tab: Rect, iconBounds: Rect, defaultColor: Int): Boolean {
        val padded = Rect(iconBounds).apply { inset(-dp(3), -dp(3)) }
        if (tab == area && padded == icon) return false
        icon = padded
        patch.layoutParams = FrameLayout.LayoutParams(padded.width(), padded.height()).apply {
            leftMargin = padded.left - tab.left
            topMargin = padded.top - tab.top
        }
        if (colors == null) paint(defaultColor, defaultColor)
        place(tab)
        return true
    }

    /** Un point de chaque côté de l'icône, hors du cache lui-même. */
    fun samplePoints(): List<Pair<Int, Int>>? {
        val tab = area ?: return null
        val icon = icon ?: return null
        val y = icon.centerY()
        return listOf((tab.left + icon.left) / 2 to y, (icon.right + tab.right) / 2 to y)
    }

    /** Renvoie vrai si la couleur a changé. */
    fun setColors(left: Int, right: Int): Boolean {
        if (colors == left to right) return false
        colors = left to right
        paint(left, right)
        return true
    }

    private fun paint(left: Int, right: Int) {
        patch.background = GradientDrawable(GradientDrawable.Orientation.LEFT_RIGHT, intArrayOf(left, right))
    }
}

/** Panneau opaque : une icône et une phrase. [dark] = toujours noir, comme le lecteur vidéo qu'il remplace. */
class TextCover private constructor(context: Context, private val message: Message, private val dark: Boolean) :
    Overlay(context, message) {
    constructor(context: Context, icon: Int, text: Int, dark: Boolean) : this(context, Message(context, icon, text), dark)

    fun show(target: Rect) {
        // À chaque apparition : le téléphone a pu passer en mode sombre entre-temps.
        if (!shown) message.paint(if (dark) Color.BLACK else context.getColor(R.color.surface), if (dark) Color.WHITE else context.getColor(R.color.ink))
        place(target)
    }

    /** Remplace la phrase ; [button] à null retire le bouton. */
    fun say(text: String, button: String?) = message.say(text, button)
    fun onButton(action: () -> Unit) { message.onButton = action }

    private class Message(context: Context, icon: Int, text: Int) : LinearLayout(context) {
        var onButton: () -> Unit = {}
        private val image = ImageView(context).apply { setImageResource(icon) }
        private val label = context.label(context.getString(text), 16f, R.color.ink).apply { gravity = Gravity.CENTER }

        init {
            orientation = VERTICAL
            gravity = Gravity.CENTER
            setPadding(context.dp(40), 0, context.dp(40), 0)
            addView(image, LayoutParams(context.dp(48), context.dp(48)))
            addView(label, LayoutParams(LayoutParams.WRAP_CONTENT, LayoutParams.WRAP_CONTENT).apply { topMargin = context.dp(16) })
        }

        private val button = action("", Look.PRIMARY) { onButton() }.apply {
            visibility = GONE
            (layoutParams as LayoutParams).topMargin = context.dp(24)
        }

        fun say(text: String, label: String?) {
            if (this.label.text.toString() != text) this.label.text = text
            if (button.text.toString() != label.orEmpty()) button.text = label.orEmpty()
            val visibility = if (label == null) GONE else VISIBLE
            if (button.visibility != visibility) button.visibility = visibility
        }

        fun paint(background: Int, foreground: Int) {
            setBackgroundColor(background)
            image.setColorFilter(foreground)
            label.setTextColor(foreground)
        }
    }
}

/**
 * Vitre posée sur un réel reçu en message : on voit la vidéo, mais on ne peut pas balayer vers la suivante.
 * Le bouton Retour d'Instagram est dessous : un appui dans ce coin fait donc « Retour ».
 */
class ReelShield private constructor(context: Context, glass: View, onBack: () -> Unit) : Overlay(context, glass) {
    constructor(context: Context, onBack: () -> Unit) : this(context, View(context), onBack)

    init {
        glass.setOnTouchListener { view, event ->
            if (event.action == MotionEvent.ACTION_UP) {
                view.performClick()
                if (event.x < dp(BACK_DP) && event.y < dp(BACK_DP)) onBack()
            }
            true
        }
    }

    fun show(viewer: Rect) = place(viewer)

    private companion object {
        const val BACK_DP = 60
    }
}
