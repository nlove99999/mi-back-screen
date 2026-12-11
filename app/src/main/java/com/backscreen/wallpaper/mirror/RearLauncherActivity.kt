package com.backscreen.wallpaper.mirror

import android.app.Activity
import android.app.ActivityOptions
import android.content.Context
import android.os.Bundle
import android.view.Gravity
import android.widget.Button
import android.widget.LinearLayout
import android.widget.ScrollView
import android.widget.TextView
import android.widget.Toast
import com.backscreen.wallpaper.core.BackScreen

class RearLauncherActivity : Activity() {
    private var launching = false

    private fun buttonLaunch(rear: Int, component: String) {
        if (launching) return
        launching = true
        val pkg = component.substringBefore("/")
        val app = applicationContext
        kotlin.concurrent.thread {
            val result = com.backscreen.wallpaper.core.RearCommands.launchRearAppOnMain(component)
            BackScreen.log("Rear menu main launch: " + pkg + ": " + result)
            runOnUiThread {
                if (result != "ok") {
                    launching = false
                    Toast.makeText(this, "Apertura non riuscita: " + result, Toast.LENGTH_LONG).show()
                } else {
                    finish()
                    BackScreen.mainHandler.postDelayed({
                        com.backscreen.wallpaper.core.KeeperService.start(app,
                            com.backscreen.wallpaper.core.KeeperService.ACTION_SEND_SELECTED, pkg)
                    }, 1800L)
                }
            }
        }
    }

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rear = BackScreen.rearIdOrLastKnown(this)
        if (rear == null || rear == 0 || display?.displayId != rear) {
            BackScreen.log("Rear launcher did not reach rear display")
            finish()
            return
        }
        BackScreen.log("Rear launcher visible activity on display " + rear)
        val list = LinearLayout(this).apply {
            orientation = LinearLayout.VERTICAL
            setPadding(12, 8, 12, 8)
        }
        val header = TextView(this).apply { text = "App preferite"; textSize = 20f; gravity = Gravity.CENTER }
        list.addView(header)
        val pm = packageManager
        val favorites = getSharedPreferences("rear_app_favorites", Context.MODE_PRIVATE).getStringSet("packages", emptySet()).orEmpty()
        val apps = favorites.mapNotNull { pkg ->
            runCatching { Triple(pkg, pm.getApplicationLabel(pm.getApplicationInfo(pkg, 0)).toString(), pm.getApplicationIcon(pkg)) }.getOrNull()
        }.sortedBy { it.second }
        if (apps.isEmpty()) list.addView(TextView(this).apply { text = "Aggiungi preferiti nella sezione Mirror." })
        for (group in apps.chunked(3)) {
            val row = LinearLayout(this)
            for ((pkg, label, icon) in group) {
                val button = Button(this).apply {
                    text = label
                    isAllCaps = false
                    icon.setBounds(0, 0, 48, 48)
                    setCompoundDrawables(null, icon, null, null)
                    setOnClickListener {
                        val launch = pm.getLaunchIntentForPackage(pkg)
                        if (launch != null) {
                            val component = launch.component
                            if (component != null) {
                                buttonLaunch(rear, component.flattenToShortString())
                            }
                        }
                    }
                }
                row.addView(button, LinearLayout.LayoutParams(0, -2, 1f))
            }
            list.addView(row)
        }
        list.addView(Button(this).apply { text = "Chiudi menu"; setOnClickListener { finish() } })
        setContentView(ScrollView(this).apply { addView(list) })
    }
}
