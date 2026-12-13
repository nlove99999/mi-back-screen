package com.backscreen.wallpaper.mirror

import android.app.Activity
import android.app.Presentation
import android.content.Context
import android.content.Intent
import android.graphics.Color
import android.graphics.PixelFormat
import android.graphics.drawable.GradientDrawable
import android.hardware.display.DisplayManager
import android.net.Uri
import android.os.Handler
import android.os.Looper
import android.provider.Settings
import android.view.Gravity
import android.view.View
import android.view.WindowManager
import android.widget.Button
import android.widget.LinearLayout
import android.widget.Toast
import com.backscreen.wallpaper.core.BackScreen
import com.backscreen.wallpaper.core.RearCommands
import com.backscreen.wallpaper.core.RearState
import com.backscreen.wallpaper.core.LendReason
import java.util.concurrent.Executors

object RearKeyboard {
    private val worker = Executors.newSingleThreadExecutor()
    private val handler = Handler(Looper.getMainLooper())
    private var closeCurrent: (() -> Unit)? = null

    fun open(activity: Activity) {
        BackScreen.log("Rear keyboard open requested")
        closeCurrent?.invoke()
        val app = activity.applicationContext
        val lend = RearState.lendFor(app, LendReason.QUICK_SWITCH) ?: return
        val id = BackScreen.rearIdOrLastKnown(app) ?: return
        if (id <= 0) return
        BackScreen.log("Rear keyboard overlay permission: " + Settings.canDrawOverlays(app))
        if (!Settings.canDrawOverlays(app)) {
            Toast.makeText(app, "Consenti la visualizzazione sopra altre app, poi tocca di nuovo il nome dell'app.", Toast.LENGTH_LONG).show()
            activity.startActivity(Intent(Settings.ACTION_MANAGE_OVERLAY_PERMISSION, Uri.parse("package:" + app.packageName)))
            return
        }
        val display = app.getSystemService(DisplayManager::class.java).getDisplay(id) ?: return
        val presentation = Presentation(app, display)
        val context = presentation.context
        val panel = LinearLayout(context).apply {
            orientation = LinearLayout.VERTICAL
            background = GradientDrawable().apply {
                setColor(Color.rgb(38, 29, 34))
                cornerRadius = 12f
            }
        }
        var active = true
        var upper = false
        var numeric = false
        var collapsed = false
        var menu = false
        fun close() {
            if (!active) return
            active = false
            runCatching { presentation.dismiss() }
            closeCurrent = null
        }
        fun send(key: String) {
            worker.execute {
                if (active && RearState.lendFor(app, LendReason.QUICK_SWITCH) == lend) {
                    val result = RearCommands.rearKeyboardKey(id, key)
                    if (result != "ok") {
                        BackScreen.log("Errore tastiera posteriore: " + result)
                        handler.post { if (active) Toast.makeText(app, "Tasto non inviato: " + result, Toast.LENGTH_SHORT).show() }
                    }
                }
            }
        }
        fun draw() {
            panel.removeAllViews()
            fun row(keys: List<Pair<String, () -> Unit>>) {
                val line = LinearLayout(context).apply { orientation = LinearLayout.HORIZONTAL }
                for ((label, action) in keys) {
                    val button = Button(context).apply {
                        text = label
                        isAllCaps = false
                        textSize = 12f
                        minWidth = 0
                        minimumWidth = 0
                        minHeight = 0
                        minimumHeight = 0
                        setPadding(0, 0, 0, 0)
                        setTextColor(Color.WHITE)
                        background = GradientDrawable().apply {
                            setColor(Color.rgb(105, 68, 84))
                            cornerRadius = 8f
                        }
                        setOnClickListener { action() }
                    }
                    val lp = LinearLayout.LayoutParams(0, (display.height * 0.095f).toInt().coerceAtLeast(32), 1f)
                    lp.setMargins(2, 2, 2, 2)
                    line.addView(button, lp)
                }
                panel.addView(line)
            }
            row(listOf((if (collapsed) "Tastiera" else "Riduci") to { collapsed = !collapsed; draw() }, "Indietro" to { send("BACK") }, "Chiudi" to { close() }))
            row(listOf("App preferite" to { menu = !menu; draw() }))
            if (menu) {
                val pm = app.packageManager
                val favorites = app.getSharedPreferences("rear_app_favorites", Context.MODE_PRIVATE)
                    .getStringSet("packages", emptySet()).orEmpty()
                val apps = favorites.mapNotNull { pkg ->
                    runCatching { pkg to pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString() }.getOrNull()
                }.sortedBy { it.second }
                for (group in apps.chunked(3)) row(group.map { (pkg, label) ->
                    label to {
                        if (pkg != lend.packageName) {
                            close()
                            com.backscreen.wallpaper.core.KeeperService.start(app, com.backscreen.wallpaper.core.KeeperService.ACTION_BRING_BACK)
                            Toast.makeText(app, "Seleziona " + label + " da App posteriori.", Toast.LENGTH_LONG).show()
                        }
                    }
                })
                return
            }
            if (collapsed) return
            val rows = if (numeric) listOf("1234567890", ".,!?'-") else listOf("qwertyuiop", "asdfghjkl", "zxcvbnm")
            for (letters in rows) row(letters.map { ch ->
                val key = if (upper) ch.uppercaseChar().toString() else ch.toString()
                key to { send(key) }
            })
            row(listOf("↑" to { upper = !upper; draw() }, "123/ABC" to { numeric = !numeric; draw() }, "Spazio" to { send("SPACE") }, "⌫" to { send("DEL") }, "Invio" to { send("ENTER") }))
        }
        draw()
        try {
            presentation.setContentView(panel)
            val window = presentation.window ?: error("Finestra non disponibile")
            window.addFlags(WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL)
            window.clearFlags(WindowManager.LayoutParams.FLAG_DIM_BEHIND)
            window.setBackgroundDrawableResource(android.R.color.transparent)
            window.setGravity(Gravity.BOTTOM)
            presentation.show()
            window.setLayout(WindowManager.LayoutParams.MATCH_PARENT, WindowManager.LayoutParams.WRAP_CONTENT)
            panel.post {
                BackScreen.log("Tastiera: display=" + panel.display?.displayId + ", visibile=" + panel.isShown + ", dimensioni=" + panel.width + "x" + panel.height)
            }
            closeCurrent = { close() }
            BackScreen.log("Finestra tastiera dedicata aperta sul display " + id)
            handler.post(object : Runnable {
                override fun run() {
                    if (!active) return
                    if (RearState.lendFor(app, LendReason.QUICK_SWITCH) != lend || !RearCommands.isReady()) close()
                    else handler.postDelayed(this, 500)
                }
            })
        } catch (e: Exception) {
            active = false
            runCatching { presentation.dismiss() }
            BackScreen.log("Errore finestra tastiera dedicata: " + e.message)
            Toast.makeText(app, "HyperOS non ha aperto la tastiera posteriore.", Toast.LENGTH_LONG).show()
        }
    }
}
