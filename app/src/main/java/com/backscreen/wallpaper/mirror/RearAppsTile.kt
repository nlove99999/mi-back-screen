package com.backscreen.wallpaper.mirror

import android.app.ActivityOptions
import android.app.PendingIntent
import android.content.Intent
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.backscreen.wallpaper.core.BackScreen

class RearAppsTile : TileService() {
    override fun onStartListening() {
        qsTile?.apply {
            label = "App posteriori"
            state = Tile.STATE_INACTIVE
            updateTile()
        }
    }

    override fun onClick() {
        if (isLocked) unlockAndRun { openMenu() } else openMenu()
    }

    private fun openMenu() {
        val rear = BackScreen.rearIdOrLastKnown(this) ?: return
        if (rear <= 0) return
        try {
            val intent = Intent(this, RearLauncherActivity::class.java)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
            val options = ActivityOptions.makeBasic().setLaunchDisplayId(rear).toBundle()
            val pending = PendingIntent.getActivity(this, 47, intent,
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT, options)
            startActivityAndCollapse(pending)
            BackScreen.log("Rear apps tile requested display " + rear)
        } catch (e: Exception) {
            BackScreen.log("Rear apps tile failed: " + e.message)
        }
    }
}
