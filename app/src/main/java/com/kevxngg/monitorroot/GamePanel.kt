package com.kevxngg.monitorroot

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.Typeface
import android.graphics.drawable.GradientDrawable
import android.os.Build
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.MotionEvent
import android.view.View
import android.view.ViewGroup
import android.view.WindowManager
import android.widget.HorizontalScrollView
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView

/**
 * Panel over the game to change its settings without leaving it. It opens by tapping the floating
 * monitor or from the game mode notification. What is chosen is saved for that game; game mode
 * applies it a couple of seconds later. Resolution and FPS limit need the game to be opened again.
 */
object GamePanel {
    private val main = Handler(Looper.getMainLooper())
    private var view: View? = null
    private var wm: WindowManager? = null
    private var asking = false     // showing the Diablo Mode risks
    private var wait = 0
    private var restart = false    // something was changed that needs the game to be opened again

    private const val ACCENT = 0xFF60CDFF.toInt()
    private const val RED = 0xFFFF7A7A.toInt()
    private const val SUB = 0xFFB8B8C0.toInt()

    /** Only while one of the user's games is being played; false if it cannot be shown. */
    fun show(ctx: Context): Boolean {
        val pkg = GameModeState.playing ?: return false
        if (Build.VERSION.SDK_INT < 26 || !Settings.canDrawOverlays(ctx)) return false
        main.post { if (view == null) { asking = false; restart = false; build(ctx.applicationContext, pkg) } }
        return true
    }

    fun hide() {
        main.post { remove() }
    }

    private fun remove() {
        main.removeCallbacks(countdown)
        view?.let { try { wm?.removeView(it) } catch (_: Exception) {} }
        view = null
        content = null
    }

    private var content: LinearLayout? = null
    private var ctx: Context? = null
    private var game = ""

    private fun dp(v: Int) = (v * (ctx?.resources?.displayMetrics?.density ?: 3f)).toInt()

    @SuppressLint("ClickableViewAccessibility")
    private fun build(app: Context, pkg: String) {
        ctx = app; game = pkg
        val manager = app.getSystemService(WindowManager::class.java); wm = manager
        val m = app.resources.displayMetrics
        val box = LinearLayout(app).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(dp(16), dp(12), dp(16), dp(14))
        }
        content = box
        val scroll = ScrollView(app).apply {
            background = shape(0xF21C1C22.toInt(), 0x40FFFFFF, 14)
            addView(box)
            setOnTouchListener { _, e -> if (e.action == MotionEvent.ACTION_OUTSIDE) { remove(); true } else false }
        }
        fill()
        val lp = WindowManager.LayoutParams(
            minOf(dp(380), m.widthPixels - dp(24)), WindowManager.LayoutParams.WRAP_CONTENT,
            WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
            WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL or WindowManager.LayoutParams.FLAG_WATCH_OUTSIDE_TOUCH,
            PixelFormat.TRANSLUCENT,
        ).apply { gravity = Gravity.CENTER }
        try {
            manager.addView(scroll, lp)
            view = scroll
        } catch (e: Exception) {
            Diag.log("overlay", "game panel: ${e.javaClass.simpleName}: ${e.message}")
            content = null
        }
    }

    private fun shape(fill: Int, stroke: Int, radius: Int) = GradientDrawable().apply {
        setColor(fill); cornerRadius = dp(radius).toFloat(); setStroke(dp(1), stroke)
    }

    private fun text(s: String, size: Float, color: Int = Color.WHITE, bold: Boolean = false) = TextView(ctx).apply {
        text = s; textSize = size; setTextColor(color); if (bold) typeface = Typeface.DEFAULT_BOLD
    }

    private fun LinearLayout.put(v: View, top: Int = 0) =
        addView(v, LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT).apply { topMargin = dp(top) })

    private fun button(s: String, on: Boolean, color: Int = ACCENT, enabled: Boolean = true, click: () -> Unit) =
        text(s, 13f, if (!enabled) 0xFF77777F.toInt() else if (on) 0xFF10141A.toInt() else if (color == RED) RED else Color.WHITE, on).apply {
            background = shape(if (on) color else 0x22FFFFFF, if (on) color else 0x33FFFFFF, 20)
            gravity = Gravity.CENTER
            minHeight = dp(40)
            setPadding(dp(13), 0, dp(13), 0)
            isEnabled = enabled
            isSelected = on
            setOnClickListener { click() }
        }

    /** A title and its choices in a row that can be scrolled sideways. */
    private fun choices(title: String, options: List<String>, selected: Int, redAt: Int = -1, pick: (Int) -> Unit) {
        val box = content ?: return
        box.put(text(title, 12f, SUB), 10)
        val row = LinearLayout(ctx)
        options.forEachIndexed { i, o ->
            row.addView(button(o, i == selected, if (i == redAt) RED else ACCENT) { if (i != selected) pick(i) },
                LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)).apply { marginEnd = dp(6) })
        }
        val scroll = HorizontalScrollView(ctx).apply { isHorizontalScrollBarEnabled = false; addView(row) }
        box.put(scroll, 4)
        // The chosen one is always in view
        scroll.post { row.getChildAt(selected)?.let { scroll.scrollTo((it.left - dp(40)).coerceAtLeast(0), 0) } }
    }

    private fun change(p: GameProfile) {
        val old = Prefs.profile(game)
        if (p.scale != old.scale || p.fps != old.fps) restart = true
        Prefs.setProfile(game, p)
        fill()
    }

    private fun fill() {
        val box = content ?: return
        val c = ctx ?: return
        box.removeAllViews()
        if (asking) { risks(box); return }
        val p = Prefs.profile(game)
        val head = LinearLayout(c).apply { gravity = Gravity.CENTER_VERTICAL }
        head.addView(text(Apps.meta(game)?.label ?: game, 16f, bold = true).apply { maxLines = 1; ellipsize = android.text.TextUtils.TruncateAt.END },
            LinearLayout.LayoutParams(0, ViewGroup.LayoutParams.WRAP_CONTENT, 1f))
        head.addView(button(tr("Cerrar"), false) { remove() }, LinearLayout.LayoutParams(ViewGroup.LayoutParams.WRAP_CONTENT, dp(40)))
        box.put(head)

        if (!RootShell.noRoot) {
            val powers = listOf(0, 3, 2, 1, 4)
            choices(tr("Rendimiento"), powers.map(::profileName), powers.indexOf(Prefs.powerFor(game)), redAt = 4) { i ->
                if (powers[i] == 4) ask() else change(p.copy(power = powers[i]))
            }
            val rates = screenRates(c)
            if (rates.size > 1) {
                val hz = listOf(0) + rates
                choices(tr("Frecuencia de pantalla"), hz.map { if (it == 0) tr("Sin cambios") else "$it Hz" }, hz.indexOf(Prefs.hzFor(game)).coerceAtLeast(0)) { change(p.copy(hz = hz[it])) }
            }
        }
        val (w, h) = ScreenFormat.screen(c)
        val formats = listOf("") + ScreenFormat.options(w, h)
        choices(tr("Formato de pantalla"), formats.map { it.ifEmpty { tr("Pantalla completa") } }, formats.indexOf(p.format).coerceAtLeast(0)) { change(p.copy(format = formats[it])) }
        if (GameScaling.supported) {
            val scales = listOf(100) + (90 downTo GameProfile.MIN_SCALE step 5)
            choices(tr("Resolución"), scales.map { "$it %" }, scales.indexOf(p.scale).coerceAtLeast(0)) { change(p.copy(scale = scales[it])) }
        }
        if (GameScaling.fpsSupported) {
            val fps = listOf(0) + GameProfile.FPS.filter { it <= (screenRates(c).firstOrNull() ?: 60) }
            choices(tr("Límite de FPS"), fps.map { if (it == 0) tr("Sin límite") else "$it FPS" }, fps.indexOf(p.fps).coerceAtLeast(0)) { change(p.copy(fps = fps[it])) }
        }
        if (restart) {
            box.put(text(tr("La resolución y el límite de FPS se notan al volver a abrir el juego. Si estás en una partida, termínala antes."), 12f, SUB), 12)
            box.put(button(tr("Cerrar y volver a abrir el juego"), true) { reopen() }, 8)
        }
    }

    private fun reopen() {
        val c = ctx ?: return
        val pkg = game
        remove()
        Thread {
            RootShell.run("am force-stop ${Actions.q(pkg)}")
            GameScaling.sync(c)
            try {
                c.packageManager.getLaunchIntentForPackage(pkg)?.let { c.startActivity(it.addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)) }
            } catch (e: Exception) {
                Diag.log("overlay", "game not opened again: ${e.message}")
            }
        }.start()
    }

    // ---- Risks of Diablo Mode, the same as on the Games page ----
    private val countdown = object : Runnable {
        override fun run() {
            if (!asking || wait <= 0) return
            wait--
            fill()
            if (wait > 0) main.postDelayed(this, 1000)
        }
    }

    private fun ask() {
        asking = true
        wait = if (Prefs.diabloAccepted) 5 else 10
        fill()
        main.postDelayed(countdown, 1000)
    }

    private fun risks(box: LinearLayout) {
        box.put(text(tr("Activar Modo Diablo"), 16f, RED, bold = true))
        for (s in listOf(
            tr("Todo el chip al máximo: CPU y GPU fijas arriba y sin límites de calor, de batería ni del fabricante."),
            tr("El teléfono se calentará mucho más de lo normal. El calor sostenido degrada la batería, puede hacer que se hinche y, en casos extremos, dañar componentes."),
            tr("Úsalo con un cooler para teléfono y sin funda. Si juegas cargando, usa el cargador original."),
            tr("El creador de Monitor no se hace responsable de los daños que pueda sufrir el teléfono."),
        )) box.put(text(s, 13f), 8)
        box.put(button(tr("Entiendo los riesgos: activar") + if (wait > 0) " ($wait)" else "", wait == 0, RED, enabled = wait == 0) {
            asking = false
            Prefs.diabloAccepted = true
            change(Prefs.profile(game).copy(power = 4))
        }, 14)
        box.put(button(tr("Cancelar"), false) { asking = false; main.removeCallbacks(countdown); fill() }, 8)
    }
}
