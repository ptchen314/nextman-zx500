package dev.walkman.zx507.modes;

import android.content.BroadcastReceiver;
import android.content.ComponentName;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.content.ServiceConnection;
import android.os.IBinder;
import android.os.Parcel;
import android.os.RemoteException;

/**
 * Reads the Walkman's volume step (0-120) from Sony's MasterVolumeService
 * (VolumeCtrlPanelApp), the one the volume keys set. Transaction 4 is getMasterVolume, from
 * the service's generated stub (LowGainTile also sets it).
 *
 * While bound it also passes on each change as it happens: MasterVolumeController sends
 * MASTER_VOLUME_CHANGED with the new step after a change, protected by PERM_MASTER_VOLUME, a
 * normal permission (the volume dial follows the same broadcast), and the step is read once
 * the service connects. A page's own polling stays as the fallback.
 */
final class MasterVolume implements ServiceConnection {
    /** Called on the main thread with the new step, or -1 if it is not known. */
    interface Listener {
        void onVolume(int step);
    }

    private static final String PANEL = "com.sony.walkman.volumectrlpanel";
    private static final String DESCRIPTOR = PANEL + ".IMasterVolumeService";
    private static final String PERM = PANEL + ".PERM_MASTER_VOLUME";
    private static final String ACTION_CHANGED =
            "com.sony.walkman.intent.action.MASTER_VOLUME_CHANGED";
    private static final int TX_GET_MASTER_VOLUME = 4;

    private final Context mContext;
    private final Listener mListener;
    private IBinder mService;
    private boolean mBound;
    private boolean mListening;

    private final BroadcastReceiver mChanged = new BroadcastReceiver() {
        @Override
        public void onReceive(Context context, Intent intent) {
            int v = intent.getIntExtra("volume", -1);
            mListener.onVolume(v >= 0 && v <= VolumeRing.MAX ? v : get());
        }
    };

    MasterVolume(Context c, Listener listener) {
        mContext = c;
        mListener = listener;
    }

    void bind() {
        if (!mBound) {
            Intent i = new Intent(PANEL + ".MasterVolumeService")
                    .setComponent(new ComponentName(PANEL, PANEL + ".MasterVolumeService"));
            mBound = mContext.bindService(i, this, Context.BIND_AUTO_CREATE);
        }
        if (!mListening) {
            mContext.registerReceiver(mChanged, new IntentFilter(ACTION_CHANGED), PERM, null,
                    Context.RECEIVER_EXPORTED);
            mListening = true;
        }
    }

    void unbind() {
        if (mListening) {
            mContext.unregisterReceiver(mChanged);
            mListening = false;
        }
        if (mBound) {
            mContext.unbindService(this);
            mBound = false;
            mService = null;
        }
    }

    /** Whether the service is connected, so that get() can answer. */
    boolean connected() {
        return mService != null;
    }

    /** The step, or -1. */
    int get() {
        IBinder s = mService;
        if (s == null) {
            return -1;
        }
        Parcel data = Parcel.obtain();
        Parcel reply = Parcel.obtain();
        try {
            data.writeInterfaceToken(DESCRIPTOR);
            s.transact(TX_GET_MASTER_VOLUME, data, reply, 0);
            reply.readException();
            int v = reply.readInt();
            return v >= 0 && v <= VolumeRing.MAX ? v : -1;
        } catch (RemoteException | RuntimeException e) {
            return -1;
        } finally {
            reply.recycle();
            data.recycle();
        }
    }

    @Override
    public void onServiceConnected(ComponentName name, IBinder service) {
        mService = service;
        mListener.onVolume(get());
    }

    @Override
    public void onServiceDisconnected(ComponentName name) {
        mService = null;
    }
}
