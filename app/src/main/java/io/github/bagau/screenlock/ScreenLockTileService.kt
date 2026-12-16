package io.github.bagau.screenlock

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ScreenLockTileService : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        ensureInactiveState()
    }

    override fun onStartListening() {
        super.onStartListening()
        ensureInactiveState()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) return
        ScreenLockManager.lockScreen(this)
        ensureInactiveState()
    }

    private fun ensureInactiveState() {
        val tile = qsTile ?: return
        if (tile.state != Tile.STATE_INACTIVE) {
            tile.state = Tile.STATE_INACTIVE
            tile.updateTile()
        }
    }
}
