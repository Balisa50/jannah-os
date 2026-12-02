package com.jannahos.siraj.layer

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

/** Quick Settings tile: one tap before you stand for prayer. */
class PrayNowTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        refresh()
    }

    override fun onClick() {
        super.onClick()
        if (PrayNow.isActive(applicationContext)) PrayNow.stop(applicationContext)
        else PrayNow.start(applicationContext)
        refresh()
    }

    private fun refresh() {
        val tile = qsTile ?: return
        val active = PrayNow.isActive(applicationContext)
        tile.state = if (active) Tile.STATE_ACTIVE else Tile.STATE_INACTIVE
        tile.label = if (active) "In prayer" else "Pray now"
        tile.updateTile()
    }
}
