package com.zac.notifvault;

import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;

/** Wakes the app after a reboot or update so the listener gets re-bound and cleanup runs. */
public class BootReceiver extends BroadcastReceiver {
    @Override
    public void onReceive(Context context, Intent intent) {
        NotifListener.rebind(context);
        Cleanup.runAsync(context);
    }
}
