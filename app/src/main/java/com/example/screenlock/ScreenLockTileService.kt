package com.example.screenlock

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ScreenLockTileService : TileService() {
    override fun onStartListening() {
        super.onStartListening()
        setInactiveState()
    }

    override fun onClick() {
        super.onClick()
        ScreenLockManager.lockScreen(this)
        setInactiveState()
    }

    private fun setInactiveState() {
        qsTile?.let { tile ->
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
