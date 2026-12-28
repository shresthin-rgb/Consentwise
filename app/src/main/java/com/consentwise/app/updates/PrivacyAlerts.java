package com.consentwise.app.updates;

import android.app.*;
import android.content.*;
import android.content.pm.PackageManager;

import com.consentwise.app.R;
import com.consentwise.app.ui.MainActivity;

public final class PrivacyAlerts {
    private static final String CHANNEL = "declaration_changes";

    public static void send(Context c) {
        if (!c.getSharedPreferences("monitor", 0).getBoolean("alerts", false)
                || c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                        != PackageManager.PERMISSION_GRANTED) return;
        var nm = c.getSystemService(NotificationManager.class);
        nm.createNotificationChannel(
                new NotificationChannel(
                        CHANNEL, "Manifest changes", NotificationManager.IMPORTANCE_DEFAULT));
        Intent open =
                new Intent(c, MainActivity.class)
                        .putExtra("updates", true)
                        .addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        var action =
                PendingIntent.getActivity(
                        c,
                        50,
                        open,
                        PendingIntent.FLAG_UPDATE_CURRENT | PendingIntent.FLAG_IMMUTABLE);
        try {
            nm.notify(
                    50,
                    new Notification.Builder(c, CHANNEL)
                            .setSmallIcon(R.drawable.ic_history)
                            .setContentTitle("App declarations changed")
                            .setContentText(
                                    "Review permission and visibility changes in ConsentWise.")
                            .setVisibility(Notification.VISIBILITY_PRIVATE)
                            .setContentIntent(action)
                            .setAutoCancel(true)
                            .build());
        } catch (SecurityException ignored) {
        }
    }
}
