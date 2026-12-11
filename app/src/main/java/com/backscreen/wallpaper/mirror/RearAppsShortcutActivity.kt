package com.backscreen.wallpaper.mirror

import android.app.Activity
import android.app.ActivityOptions
import android.content.Intent
import android.os.Bundle
import android.widget.Toast
import com.backscreen.wallpaper.core.BackScreen

class RearAppsShortcutActivity : Activity() {
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val rear = BackScreen.rearIdOrLastKnown(this)
        if (rear != null && rear > 0 && !getSystemService(android.app.KeyguardManager::class.java).isDeviceLocked) {
            try {
                startActivity(Intent(this, RearLauncherActivity::class.java)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK),
                    ActivityOptions.makeBasic().setLaunchDisplayId(rear).toBundle())
            } catch (e: Exception) {
                BackScreen.log("Rear apps shortcut failed: " + e.message)
            }
        } else {
            Toast.makeText(this, "Sblocca il telefono e riprova.", Toast.LENGTH_SHORT).show()
        }
        finish()
    }
}
