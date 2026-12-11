package com.backscreen.wallpaper.mirror

import android.app.ActivityOptions
import android.content.Context
import android.content.Intent
import android.graphics.PixelFormat
import android.hardware.display.DisplayManager
import android.provider.Settings
import android.view.Gravity
import android.view.WindowManager
import android.widget.Button
import com.backscreen.wallpaper.core.BackScreen

object RearMenuButton {
    private var remove: (() -> Unit)? = null

    fun hide() {
        remove?.invoke()
        remove = null
    }

    fun show(context: Context, rear: Int) {
        hide()
        if (!Settings.canDrawOverlays(context)) return
        try {
            val display = context.getSystemService(DisplayManager::class.java).getDisplay(rear) ?: return
            val ctx = context.createDisplayContext(display).createWindowContext(WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY, null)
            val wm = ctx.getSystemService(WindowManager::class.java)
            val button = Button(ctx).apply {
                text = "← App"
                textSize = 11f
                isAllCaps = false
                setOnClickListener {
                    try {
                        context.startActivity(Intent(context, RearLauncherActivity::class.java)
                            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                            ActivityOptions.makeBasic().setLaunchDisplayId(rear).toBundle())
                        hide()
                    } catch (e: Exception) {
                        BackScreen.log("Rear menu return failed: " + e.message)
                    }
                }
            }
            val params = WindowManager.LayoutParams(-2, -2,
                WindowManager.LayoutParams.TYPE_APPLICATION_OVERLAY,
                WindowManager.LayoutParams.FLAG_NOT_FOCUSABLE or WindowManager.LayoutParams.FLAG_NOT_TOUCH_MODAL,
                PixelFormat.TRANSLUCENT).apply { gravity = Gravity.TOP or Gravity.END }
            wm.addView(button, params)
            remove = { runCatching { wm.removeViewImmediate(button) }; Unit }
            BackScreen.log("Rear menu return button added")
        } catch (e: Exception) {
            BackScreen.log("Rear menu return button failed: " + e.message)
        }
    }
}
