package io.github.bagau.screenlock

import android.service.quicksettings.Tile
import android.service.quicksettings.TileService

class ScreenLockTileService : TileService() {
    override fun onTileAdded() {
        super.onTileAdded()
        updateTileState()
    }

    override fun onStartListening() {
        super.onStartListening()
        updateTileState()
    }

    override fun onClick() {
        super.onClick()
        if (isLocked) return
        ScreenLockManager.lockScreen(this)
        updateTileState()
    }

    private fun updateTileState() {
        val tile = qsTile ?: return
        val targetState = if (isLocked) Tile.STATE_UNAVAILABLE else Tile.STATE_INACTIVE
        if (tile.state != targetState) {
            tile.state = targetState
            tile.updateTile()
        }
    }
}
