package app.sansreels

import android.animation.AnimatorSet
import android.animation.ObjectAnimator
import android.animation.StateListAnimator
import android.animation.ValueAnimator
import android.app.Dialog
import android.content.Context
import android.graphics.Canvas
import android.graphics.LinearGradient
import android.graphics.Paint
import android.graphics.Shader
import android.graphics.Typeface
import android.graphics.text.LineBreaker
import android.graphics.drawable.GradientDrawable
import android.text.InputType
import android.view.Gravity
import android.view.View
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.WindowManager
import android.view.animation.DecelerateInterpolator
import android.view.inputmethod.EditorInfo
import android.widget.Button
import android.widget.EditText
import android.widget.FrameLayout
import android.widget.ImageView
import android.widget.LinearLayout
import android.widget.Switch
import android.widget.TextView

fun Context.dp(value: Int) = (value * resources.displayMetrics.density).toInt()

private fun weight(value: Int) = Typeface.create(Typeface.DEFAULT, value, false)

fun Context.label(value: String, size: Float, color: Int, bold: Int = 400) = TextView(this).apply {
    text = value
    textSize = size
    typeface = weight(bold)
    setTextColor(getColor(color))
    setLineSpacing(0f, 1.1f)
}

fun Context.icon(drawable: Int, color: Int) = ImageView(this).apply {
    setImageResource(drawable)
    setColorFilter(getColor(color))
}

private fun Context.rounded(color: Int, radius: Int) = GradientDrawable().apply {
    setColor(getColor(color))
    cornerRadius = dp(radius).toFloat()
}

/** L'élément se tasse légèrement sous le doigt, au lieu de l'onde d'Android. */
private fun View.pressable(scale: Float) {
    fun to(size: Float, alpha: Float) = AnimatorSet().apply {
        playTogether(
            ObjectAnimator.ofFloat(null, View.SCALE_X, size),
            ObjectAnimator.ofFloat(null, View.SCALE_Y, size),
            ObjectAnimator.ofFloat(null, View.ALPHA, alpha),
        )
        duration = 110
    }
    stateListAnimator = StateListAnimator().apply {
        addState(intArrayOf(android.R.attr.state_pressed), to(scale, 0.7f))
        addState(intArrayOf(-android.R.attr.state_enabled), to(1f, 0.45f))
        addState(intArrayOf(), to(1f, 1f))
    }
}

enum class Look(val fill: Int?, val text: Int) {
    PRIMARY(R.color.primary, android.R.color.white),
    QUIET(R.color.fill, R.color.ink),
    LINK(null, R.color.ink_soft),
}

fun LinearLayout.action(label: String, look: Look, onClick: () -> Unit) = Button(context).also {
    it.text = label
    it.isAllCaps = false
    it.textSize = 15f
    it.typeface = weight(600)
    it.setTextColor(context.getColor(look.text))
    it.background = look.fill?.let { fill -> context.rounded(fill, 12) }
    it.pressable(0.97f)
    it.setOnClickListener { onClick() }
    addView(it, LinearLayout.LayoutParams(MATCH_PARENT, context.dp(48)).apply { topMargin = context.dp(8) })
}

fun LinearLayout.centered(value: String, size: Float, color: Int, bold: Int = 400, top: Int = 0) =
    context.label(value, size, color, bold).also {
        it.gravity = Gravity.CENTER
        it.breakStrategy = LineBreaker.BREAK_STRATEGY_BALANCED // pas de mot seul sur la dernière ligne
        addView(it, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(top) })
    }

fun LinearLayout.section(label: Int) = addView(
    context.label(context.getString(label), 15f, R.color.ink_soft, 600).apply { isAccessibilityHeading = true },
    LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(28); bottomMargin = context.dp(4) },
)

/** Une ligne de liste : icône, libellé, puis une valeur grise ou un chevron si elle se touche. */
fun LinearLayout.row(icon: Int, label: Int, value: String? = null, color: Int = R.color.ink, onClick: (() -> Unit)? = null) {
    val row = LinearLayout(context).apply {
        gravity = Gravity.CENTER_VERTICAL
        minimumHeight = context.dp(52)
        addView(context.icon(icon, color), LinearLayout.LayoutParams(context.dp(24), context.dp(24)))
        addView(
            context.label(context.getString(label), 16f, color),
            LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(14); marginEnd = context.dp(12) },
        )
        value?.let { addView(context.label(it, 15f, R.color.ink_soft)) }
        if (onClick != null) {
            addView(context.icon(R.drawable.ic_chevron, R.color.ink_soft), LinearLayout.LayoutParams(context.dp(18), context.dp(18)))
            pressable(0.98f)
            setOnClickListener { onClick() }
        }
    }
    addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

/** Une ligne de liste avec un interrupteur. Toute la ligne se touche. */
fun LinearLayout.toggle(icon: Int, label: Int, on: Boolean, onChange: (Boolean) -> Unit) {
    val row = Switch(context).apply {
        text = context.getString(label)
        textSize = 16f
        typeface = weight(400)
        setTextColor(context.getColor(R.color.ink))
        minimumHeight = context.dp(52)
        val image = context.getDrawable(icon)!!.mutate().apply {
            setTint(context.getColor(R.color.ink))
            setBounds(0, 0, context.dp(24), context.dp(24))
        }
        setCompoundDrawablesRelative(image, null, null, null)
        compoundDrawablePadding = context.dp(14)
        background = null
        isChecked = on
        setOnCheckedChangeListener { _, checked -> onChange(checked) }
    }
    addView(row, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
}

/** Des choix côte à côte, dont un seul est retenu. */
fun LinearLayout.choices(labels: List<String>, selected: Int, onPick: (Int) -> Unit) {
    val space = context.dp(4)
    val bar = LinearLayout(context).apply {
        background = context.rounded(R.color.fill, 12)
        setPadding(space, space, space, space)
    }
    labels.forEachIndexed { index, text ->
        val chosen = index == selected
        bar.addView(
            context.label(text, 14f, if (chosen) R.color.surface else R.color.ink, if (chosen) 600 else 400).apply {
                gravity = Gravity.CENTER
                isSelected = chosen
                if (chosen) background = context.rounded(R.color.ink, 9)
                pressable(0.97f)
                setOnClickListener { onPick(index) }
            },
            LinearLayout.LayoutParams(0, context.dp(48), 1f),
        )
    }
    addView(bar, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(8) })
}

/** Une étape d'installation : faite (cochée), en cours (avec son explication) ou à venir (grisée). */
fun LinearLayout.step(number: Int, current: Int, title: Int, text: Int) {
    val done = number < current
    val active = number == current
    val badge = if (done) context.icon(R.drawable.ic_check, android.R.color.white).apply {
        val space = context.dp(6)
        setPadding(space, space, space, space)
    } else context.label("$number", 14f, if (active) R.color.surface else R.color.ink_soft, 700).apply { gravity = Gravity.CENTER }
    badge.background = context.rounded(if (done) R.color.primary else if (active) R.color.ink else R.color.fill, 14)
    val words = LinearLayout(context).apply {
        orientation = LinearLayout.VERTICAL
        addView(context.label(context.getString(title), 16f, if (active) R.color.ink else R.color.ink_soft, if (active) 600 else 400))
        if (active) addView(context.label(context.getString(text), 14f, R.color.ink_soft).apply { setPadding(0, context.dp(4), 0, 0) })
    }
    addView(
        LinearLayout(context).apply {
            addView(badge, LinearLayout.LayoutParams(context.dp(28), context.dp(28)))
            addView(words, LinearLayout.LayoutParams(0, WRAP_CONTENT, 1f).apply { marginStart = context.dp(14); topMargin = context.dp(3) })
        },
        LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT).apply { topMargin = context.dp(20) },
    )
}

/** Le rond du haut, cerclé de couleurs comme une story quand le blocage est actif, de gris sinon. */
class Ring(context: Context) : View(context) {
    private val stroke = context.dp(4).toFloat()
    private val paint = Paint(Paint.ANTI_ALIAS_FLAG).apply {
        style = Paint.Style.STROKE
        strokeWidth = stroke
        strokeCap = Paint.Cap.ROUND
    }
    private val disc = Paint(Paint.ANTI_ALIAS_FLAG).apply { color = context.getColor(R.color.fill) }
    private var active: Boolean? = null
    private var icon = 0
    private var sweep = 360f

    fun show(icon: Int, active: Boolean) {
        val animate = active && this.active != true
        this.icon = icon
        this.active = active
        if (animate) ValueAnimator.ofFloat(0f, 360f).apply {
            duration = 800
            interpolator = DecelerateInterpolator(1.5f)
            addUpdateListener { sweep = it.animatedValue as Float; invalidate() }
        }.start()
        invalidate()
    }

    override fun onSizeChanged(width: Int, height: Int, oldWidth: Int, oldHeight: Int) {
        gradient = LinearGradient(0f, height.toFloat(), width.toFloat(), 0f, COLORS, null, Shader.TileMode.CLAMP)
    }

    private var gradient: Shader? = null

    override fun onDraw(canvas: Canvas) {
        val center = width / 2f
        val radius = center - stroke / 2
        if (active == true) {
            paint.shader = gradient
            canvas.drawArc(center - radius, center - radius, center + radius, center + radius, -90f, sweep, false, paint)
        } else {
            paint.shader = null
            paint.color = context.getColor(R.color.line)
            canvas.drawCircle(center, center, radius, paint)
        }
        canvas.drawCircle(center, center, radius - stroke * 2, disc)
        if (icon == 0) return
        val half = (width * 0.19f).toInt()
        val middle = center.toInt()
        context.getDrawable(icon)?.mutate()?.apply {
            setTint(context.getColor(R.color.ink))
            setBounds(middle - half, middle - half, middle + half, middle + half)
            draw(canvas)
        }
    }

    private companion object {
        val COLORS = intArrayOf(0xFFFDB44B.toInt(), 0xFFFA6B2E.toInt(), 0xFFD62976.toInt(), 0xFF962FBF.toInt())
    }
}

/**
 * Panneau qui monte du bas de l'écran. [submit] reçoit les saisies et renvoie une erreur à afficher, ou null
 * pour fermer.
 */
class Sheet(
    context: Context, title: Int, text: Int, hints: List<Int>, button: Int, submit: (List<String>) -> String?,
) : Dialog(context, R.style.Sheet) {
    init {
        val side = context.dp(20)
        val fields = hints.map { context.codeField(it) }
        val body = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(context.getColor(R.color.sheet))
                val r = context.dp(22).toFloat()
                cornerRadii = floatArrayOf(r, r, r, r, 0f, 0f, 0f, 0f)
            }
        }
        val handle = View(context).apply { background = context.rounded(R.color.line, 2) }
        body.addView(handle, LinearLayout.LayoutParams(context.dp(40), context.dp(4)).apply { gravity = Gravity.CENTER_HORIZONTAL })
        body.centered(context.getString(title), 20f, R.color.ink, 700, top = 20)
        body.centered(context.getString(text), 15f, R.color.ink_soft, top = 8)
        fields.forEachIndexed { index, field ->
            body.addView(field, LinearLayout.LayoutParams(MATCH_PARENT, context.dp(52)).apply { topMargin = context.dp(if (index == 0) 20 else 10) })
        }
        val error = body.centered("", 14f, R.color.danger, 500, top = 10).apply {
            visibility = View.GONE
            accessibilityLiveRegion = View.ACCESSIBILITY_LIVE_REGION_POLITE
        }
        body.addView(View(context), LinearLayout.LayoutParams(1, context.dp(8)))
        val confirm = body.action(context.getString(button), Look.PRIMARY) {
            val problem = submit(fields.map { it.text.toString() })
            if (problem == null) dismiss()
            else {
                error.text = problem
                error.visibility = View.VISIBLE
                fields.forEach { it.text.clear() }
                fields.firstOrNull()?.requestFocus()
            }
        }
        // La touche « Terminé » du clavier vaut le bouton.
        fields.lastOrNull()?.setOnEditorActionListener { _, action, _ ->
            (action == EditorInfo.IME_ACTION_DONE).also { if (it) confirm.performClick() }
        }
        // Fenêtre plein écran, panneau en bas : une fenêtre à la taille du panneau ne reçoit pas la hauteur du clavier.
        val screen = FrameLayout(context).apply {
            setOnClickListener { cancel() }
            addView(body.apply { isClickable = true }, FrameLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT, Gravity.BOTTOM))
            setOnApplyWindowInsetsListener { _, insets ->
                val below = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.ime()).bottom
                body.setPadding(side, context.dp(10), side, below + context.dp(16))
                insets
            }
        }
        setContentView(screen)
        window?.apply {
            setDecorFitsSystemWindows(false)
            setLayout(MATCH_PARENT, MATCH_PARENT)
            setSoftInputMode(
                WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE or
                    if (fields.isEmpty()) 0 else WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE,
            )
        }
        fields.firstOrNull()?.requestFocus()
    }
}

private fun Context.codeField(label: Int) = EditText(this).apply {
    inputType = InputType.TYPE_CLASS_NUMBER or InputType.TYPE_NUMBER_VARIATION_PASSWORD
    typeface = Typeface.DEFAULT // le champ mot de passe impose sinon une police à chasse fixe
    setHint(label)
    textSize = 16f
    setTextColor(getColor(R.color.ink))
    setHintTextColor(getColor(R.color.ink_soft))
    background = rounded(R.color.fill, 12)
    setPadding(dp(16), 0, dp(16), 0)
    importantForAutofill = View.IMPORTANT_FOR_AUTOFILL_NO // sinon le téléphone proposerait de le retenir
}
