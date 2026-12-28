package com.consentwise.app.updates;

import android.content.*;
import android.os.*;

/** Only registered while the screen is visible. Reconcile on resume and with WorkManager too. */
public final class PackageWatcher extends BroadcastReceiver {
    private final Handler handler = new Handler(Looper.getMainLooper());
    private final Runnable sync;

    public PackageWatcher(Runnable sync) {
        this.sync = sync;
    }

    public void start(Context context) {
        IntentFilter f = new IntentFilter();
        f.addAction(Intent.ACTION_PACKAGE_ADDED);
        f.addAction(Intent.ACTION_PACKAGE_REMOVED);
        f.addAction(Intent.ACTION_PACKAGE_REPLACED);
        f.addDataScheme("package");
        context.registerReceiver(this, f, Context.RECEIVER_NOT_EXPORTED);
    }

    public void stop(Context c) {
        c.unregisterReceiver(this);
        handler.removeCallbacks(sync);
    }

    public void onReceive(Context context, Intent intent) {
        if (intent.getData() == null) return;
        handler.removeCallbacks(sync);
        handler.postDelayed(sync, 1200);
    }
}
