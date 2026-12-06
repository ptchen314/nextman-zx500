package dev.walkman.zx507.modes;

import android.os.Handler;
import android.os.Looper;
import android.service.quicksettings.Tile;
import android.service.quicksettings.TileService;
import android.text.TextUtils;

/**
 * A tile whose state lives in system properties that init and its services change. Nothing
 * notifies an app of those, so the tile reads them twice a second while the panel shows it,
 * and tells SystemUI only when its state or subtitle changed: every updateTile() hands
 * SystemUI a new icon object, and the tile view sets it again and redraws the whole panel.
 * Subtitles are kept short enough to fit the tile; a longer one marquees, and the marquee
 * redraws the panel on every frame while it is open (devlog 2026-12-07).
 */
abstract class PollingTile extends TileService {
    private final Handler mHandler = new Handler(Looper.getMainLooper());
    private final Runnable mTick = new Runnable() {
        @Override
        public void run() {
            update();
            mHandler.postDelayed(this, 500);
        }
    };

    @Override
    public void onStartListening() {
        AudioRoute.applyOnce(this);
        mHandler.removeCallbacks(mTick);
        mTick.run();
    }

    @Override
    public void onStopListening() {
        mHandler.removeCallbacks(mTick);
    }

    final void update() {
        Tile tile = getQsTile();
        if (tile == null) {
            return;
        }
        int state = tile.getState();
        CharSequence subtitle = tile.getSubtitle();
        refresh(tile);
        if (state != tile.getState() || !TextUtils.equals(subtitle, tile.getSubtitle())) {
            tile.updateTile();
        }
    }

    abstract void refresh(Tile tile);
}
