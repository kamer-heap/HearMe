package com.hearme.app.service

import android.annotation.SuppressLint
import android.app.PendingIntent
import android.content.Intent
import android.os.Build
import android.service.quicksettings.Tile
import android.service.quicksettings.TileService
import com.hearme.app.MainActivity

/**
 * Quick Settings tile (heuristic 7: flexibility). Stopping works directly; starting opens
 * HearMe first, because Android only lets a visible app start microphone listening.
 */
class ListeningTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        val on = ListeningState.status.value.let { it == ListeningStatus.On || it == ListeningStatus.Starting || it is ListeningStatus.Paused }
        qsTile?.apply {
            state = if (on) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
            updateTile()
        }
    }

    @SuppressLint("StartActivityAndCollapseDeprecated")
    override fun onClick() {
        super.onClick()
        if (qsTile?.state == Tile.STATE_ACTIVE) {
            SoundMonitorService.send(this, SoundMonitorService.ACTION_STOP)
            qsTile?.apply { state = Tile.STATE_INACTIVE; updateTile() }
            return
        }
        val intent = Intent(this, MainActivity::class.java)
            .setAction(MainActivity.ACTION_START_LISTENING)
            .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK)
        if (Build.VERSION.SDK_INT >= 34) {
            startActivityAndCollapse(
                PendingIntent.getActivity(this, 0, intent, PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT),
            )
        } else {
            @Suppress("DEPRECATION")
            startActivityAndCollapse(intent)
        }
    }
}
