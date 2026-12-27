package app.sansreels

import android.accessibilityservice.AccessibilityServiceInfo
import android.app.Activity
import android.app.admin.DevicePolicyManager
import android.content.Intent
import android.net.Uri
import android.os.Bundle
import android.provider.Settings
import android.view.Gravity
import android.view.ViewGroup.LayoutParams.MATCH_PARENT
import android.view.ViewGroup.LayoutParams.WRAP_CONTENT
import android.view.WindowInsets
import android.view.accessibility.AccessibilityManager
import android.widget.LinearLayout
import android.widget.ScrollView

class MainActivity : Activity() {
    private lateinit var content: LinearLayout
    private lateinit var footer: LinearLayout
    private lateinit var ring: Ring
    private lateinit var lock: Lock
    private lateinit var reelsTime: ReelsTime
    private lateinit var blocks: Blocks
    private val admin by lazy { getSystemService(DevicePolicyManager::class.java) }
    private val guard by lazy { UninstallGuard.component(this) }

    /** Le bon code vient d'être saisi. Oublié dès qu'on quitte l'écran. */
    private var unlocked = false
    private var sheet: Sheet? = null

    /** Textes à durée restante, rafraîchis chaque seconde sans redessiner l'écran. */
    private val countdowns = mutableListOf<() -> Unit>()
    private var expected = emptyList<Boolean>()
    private val tick = object : Runnable {
        override fun run() {
            if (phase() != expected) render() else countdowns.forEach { it() }
            content.postDelayed(this, 1_000)
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        lock = lock()
        reelsTime = reelsTime()
        blocks = blocks()
        ring = Ring(this)
        content = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), 0, dp(20), dp(20)) }
        footer = LinearLayout(this).apply { orientation = LinearLayout.VERTICAL; setPadding(dp(20), dp(4), dp(20), dp(12)) }
        val root = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            addView(
                label(getString(R.string.app_name), 24f, R.color.ink, 800).apply {
                    letterSpacing = -0.02f
                    gravity = Gravity.CENTER_VERTICAL
                    setPadding(dp(20), 0, dp(20), 0)
                },
                LinearLayout.LayoutParams(MATCH_PARENT, dp(56)),
            )
            addView(ScrollView(context).apply { defaultFocusHighlightEnabled = false; addView(content) }, LinearLayout.LayoutParams(MATCH_PARENT, 0, 1f))
            addView(footer, LinearLayout.LayoutParams(MATCH_PARENT, WRAP_CONTENT))
            setOnApplyWindowInsetsListener { view, insets ->
                val bars = insets.getInsets(WindowInsets.Type.systemBars() or WindowInsets.Type.displayCutout())
                view.setPadding(bars.left, bars.top, bars.right, bars.bottom)
                insets
            }
        }
        window.setDecorFitsSystemWindows(false)
        setContentView(root)
    }

    override fun onResume() {
        super.onResume()
        render()
        content.postDelayed(tick, 1_000)
    }

    override fun onPause() {
        content.removeCallbacks(tick)
        super.onPause()
    }

    override fun onStop() {
        unlocked = false
        sheet?.dismiss()
        super.onStop()
    }

    /** Ce qui change tout seul avec le temps et oblige à redessiner. */
    private fun phase() = listOf(serviceOn(), lock.pauseLeft > 0, lock.retryLeft > 0, lock.emergencyLeft == 0L)

    private fun serviceOn() = getSystemService(AccessibilityManager::class.java)
        .getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK)
        .any { it.resolveInfo.serviceInfo.packageName == packageName }

    private fun render() {
        content.removeAllViews()
        footer.removeAllViews()
        countdowns.clear()
        expected = phase()
        val serviceOn = expected.first()
        when {
            !serviceOn && lock.isSet -> stoppedScreen()
            !serviceOn -> setupScreen(1)
            lock.pauseLeft > 0 -> pausedScreen()
            lock.isSet && unlocked -> unlockedScreen()
            lock.isSet -> lockedScreen()
            else -> setupScreen(if (admin.isAdminActive(guard)) 3 else 2)
        }
    }

    // --- Écrans

    private fun setupScreen(step: Int) {
        hero(R.drawable.ic_video_off, step > 1, getString(R.string.setup_title)) { getString(R.string.setup_text) }
        content.step(1, step, R.string.step_service, R.string.step_service_text)
        content.step(2, step, R.string.step_admin, R.string.step_admin_text)
        content.step(3, step, R.string.step_code, R.string.step_code_text)
        if (step > 1) { blockChoices(); pauseRows() }
        when (step) {
            1 -> {
                primary(R.string.open_settings, ::openAccessibility)
                link(R.string.restricted) {
                    ask(R.string.restricted, R.string.restricted_text, emptyList(), R.string.open_app_info) { openAppInfo(); null }
                }
            }
            2 -> primary(R.string.next, ::enableAdmin)
            else -> {
                primary(R.string.choose_code, ::askNewCode)
                link(R.string.prepare_uninstall) { admin.removeActiveAdmin(guard); openAppInfo() }
            }
        }
    }

    private fun stoppedScreen() {
        hero(R.drawable.ic_video, false, getString(R.string.stopped_title)) { getString(R.string.stopped_text) }
        primary(R.string.open_settings, ::openAccessibility)
    }

    private fun pausedScreen() {
        hero(R.drawable.ic_pause, false, getString(R.string.paused_title)) { getString(R.string.paused_text, format(lock.pauseLeft)) }
        primary(R.string.end_pause) { lock.endPause() }
    }

    private fun unlockedScreen() {
        hero(R.drawable.ic_unlock, true, getString(R.string.unlocked_title)) { getString(R.string.unlocked_text) }
        blockChoices()
        pauseRows()
        content.section(R.string.code_section)
        content.row(R.drawable.ic_unlock, R.string.remove_code, color = R.color.danger) { lock.removeCode(); render() }
    }

    private fun lockedScreen() {
        val emergency = lock.emergencyLeft
        hero(R.drawable.ic_lock, true, getString(R.string.locked_title)) {
            when (val left = lock.emergencyLeft) {
                null -> getString(R.string.locked_text)
                0L -> getString(R.string.emergency_ready)
                else -> getString(R.string.wait_emergency, format(left))
            }
        }
        content.section(R.string.what)
        ROWS.forEach { row ->
            content.row(row.icon, row.label, when {
                !blocks[row.block] -> getString(R.string.value_free)
                row.block == Block.REELS && reelsTime.minutes > 0 ->
                    getString(R.string.value_reels, (reelsTime.left + 59_999) / 60_000, reelsTime.minutes)
                else -> getString(row.blocked)
            })
            if (row.block == Block.REELS && blocks[Block.REELS])
                content.row(R.drawable.ic_message, R.string.what_shared, getString(R.string.value_shared))
        }

        if (emergency == 0L) primary(R.string.open_without_code) { lock.cancelEmergency(); unlocked = true }
        else primary(R.string.unlock) { askCode() }.also { button ->
            if (lock.retryLeft > 0) {
                button.isEnabled = false
                countdown { button.text = getString(R.string.wait_retry, format(lock.retryLeft)) }
            }
        }
        if (emergency == null) link(R.string.emergency) {
            ask(R.string.emergency, R.string.emergency_text, emptyList(), R.string.ask_emergency) { lock.askEmergency(); null }
        } else footer.action(getString(R.string.cancel_emergency), Look.QUIET) { lock.cancelEmergency(); render() }
    }

    // --- Panneaux

    private fun askNewCode() = ask(
        R.string.code_title, R.string.code_text, listOf(R.string.code_hint, R.string.code_again_hint), R.string.set_code,
    ) { (code, again) ->
        when {
            !Lock.isValid(code) -> getString(R.string.code_too_short, Lock.MIN_DIGITS)
            code != again -> getString(R.string.code_mismatch)
            else -> { lock.setCode(code); null }
        }
    }

    private fun askCode() = ask(
        R.string.unlock_title, R.string.unlock_text, listOf(R.string.code_hint), R.string.unlock,
    ) { (code) ->
        unlocked = lock.tryCode(code)
        // Trop d'essais : on ferme, l'écran derrière affiche l'attente.
        if (unlocked || lock.retryLeft > 0) null else getString(R.string.wrong_code)
    }

    private fun ask(title: Int, text: Int, hints: List<Int>, button: Int, submit: (List<String>) -> String?) {
        sheet?.dismiss()
        sheet = Sheet(this, title, text, hints, button, submit).also {
            it.setOnDismissListener { if (!isDestroyed) render() }
            it.show()
        }
    }

    // --- Briques

    private fun hero(icon: Int, active: Boolean, title: String, text: () -> String) {
        ring.show(icon, active)
        content.addView(ring, LinearLayout.LayoutParams(dp(112), dp(112)).apply { gravity = Gravity.CENTER_HORIZONTAL; topMargin = dp(20) })
        content.centered(title, 24f, R.color.ink, 700, top = 20).isAccessibilityHeading = true
        val line = content.centered(text(), 15f, R.color.ink_soft, top = 6)
        countdown { text().let { if (it != line.text.toString()) line.text = it } }
    }

    /** Modifiable tant qu'aucun code n'est posé, ou une fois le code saisi. */
    private fun blockChoices() {
        content.section(R.string.what)
        ROWS.forEach { row ->
            content.toggle(row.icon, row.label, blocks[row.block]) {
                blocks[row.block] = it
                if (row.block == Block.REELS) render() // le temps par jour n'a de sens que si les réels sont bloqués
            }
        }
        if (blocks[Block.REELS]) reelsChoices()
    }

    private fun reelsChoices() {
        content.section(R.string.reels_section)
        content.choices(
            ReelsTime.CHOICES.map { if (it == 0) getString(R.string.reels_none) else getString(R.string.reels_minutes, it) },
            ReelsTime.CHOICES.indexOf(reelsTime.minutes),
        ) { reelsTime.minutes = ReelsTime.CHOICES[it]; render() }
    }

    private fun pauseRows() {
        content.section(R.string.pause)
        content.row(R.drawable.ic_clock, R.string.pause_15) { lock.pause(15 * 60_000L); render() }
        content.row(R.drawable.ic_clock, R.string.pause_60) { lock.pause(60 * 60_000L); render() }
    }

    private fun primary(label: Int, onClick: () -> Unit) = footer.action(getString(label), Look.PRIMARY) { onClick(); render() }
    private fun link(label: Int, onClick: () -> Unit) = footer.action(getString(label), Look.LINK, onClick)

    private fun countdown(update: () -> Unit) {
        update()
        countdowns += update
    }

    private fun openAccessibility() = startActivity(Intent(Settings.ACTION_ACCESSIBILITY_SETTINGS))

    private fun openAppInfo() =
        startActivity(Intent(Settings.ACTION_APPLICATION_DETAILS_SETTINGS, Uri.fromParts("package", packageName, null)))

    private fun enableAdmin() = startActivity(
        Intent(DevicePolicyManager.ACTION_ADD_DEVICE_ADMIN)
            .putExtra(DevicePolicyManager.EXTRA_DEVICE_ADMIN, guard)
            .putExtra(DevicePolicyManager.EXTRA_ADD_EXPLANATION, getString(R.string.admin_description)),
    )

    private fun format(ms: Long): String {
        val seconds = (ms + 999) / 1_000
        return when {
            seconds >= 3_600 -> getString(R.string.duration_hours, seconds / 3_600, seconds % 3_600 / 60)
            else -> getString(R.string.duration_minutes, seconds / 60, seconds % 60)
        }
    }

    private class Row(val block: Block, val icon: Int, val label: Int, val blocked: Int)

    private companion object {
        val ROWS = listOf(
            Row(Block.REELS, R.drawable.ic_video_off, R.string.what_reels, R.string.value_blocked),
            Row(Block.FOR_YOU, R.drawable.ic_video_off, R.string.what_for_you, R.string.value_hidden_m),
            Row(Block.EXPLORE, R.drawable.ic_search, R.string.what_explore, R.string.value_hidden),
            Row(Block.SHORTS, R.drawable.ic_phone, R.string.what_shorts, R.string.value_blocked),
            Row(Block.TIKTOK, R.drawable.ic_video_off, R.string.what_tiktok, R.string.value_hidden_m),
            Row(Block.WEB, R.drawable.ic_globe, R.string.what_web, R.string.value_blocked),
        )
    }
}
