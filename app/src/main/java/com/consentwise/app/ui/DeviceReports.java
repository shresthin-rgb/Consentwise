package com.consentwise.app.ui;

import android.app.Activity;
import android.content.*;
import android.content.pm.PackageManager;
import android.widget.*;

import androidx.appcompat.app.AlertDialog;

import com.consentwise.app.database.*;
import com.consentwise.app.manifest.*;
import com.consentwise.app.updates.*;

import org.json.*;

import java.util.*;

final class DeviceReports {
    private static String time(long millis) {
        return java.text.DateFormat.getDateTimeInstance(
                        java.text.DateFormat.MEDIUM, java.text.DateFormat.SHORT)
                .format(new Date(millis));
    }

    static void menu(Activity a) {
        new AlertDialog.Builder(a)
                .setTitle("App information")
                .setItems(
                        new String[] {
                            "Installed apps",
                            "Recent changes",
                            "Background checks and alerts",
                            "Example APK reports"
                        },
                        (d, i) -> {
                            switch (i) {
                                case 0 -> show(a, false);
                                case 1 -> show(a, true);
                                case 2 -> settings(a);
                                case 3 -> ManifestLibrary.open(a);
                            }
                        })
                .show();
    }

    private static void settings(Activity a) {
        var prefs = a.getSharedPreferences("monitor", 0);
        var panel = new LinearLayout(a);
        panel.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (20 * a.getResources().getDisplayMetrics().density);
        panel.setPadding(pad, pad / 2, pad, 0);
        CheckBox background = new CheckBox(a), alerts = new CheckBox(a);
        background.setText("Check about every 12 hours");
        alerts.setText("Notify me when app requests change");
        background.setChecked(prefs.getBoolean("background", false));
        alerts.setChecked(
                prefs.getBoolean("alerts", false)
                        && a.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS)
                                == PackageManager.PERMISSION_GRANTED);
        panel.addView(background);
        panel.addView(alerts);
        TextView hint = new TextView(a);
        hint.setText(
                "Opening ConsentWise always checks for updates. Android may delay background work."
                        + " Only visible apps are checked. Reports stay on this device.");
        panel.addView(hint);
        new AlertDialog.Builder(a)
                .setTitle("Update preferences")
                .setView(panel)
                .setNegativeButton("Cancel", null)
                .setPositiveButton(
                        "Save",
                        (d, i) -> {
                            UpdateWorker.schedule(a, background.isChecked());
                            prefs.edit().putBoolean("alerts", alerts.isChecked()).apply();
                            if (alerts.isChecked()
                                    && a.checkSelfPermission(
                                                    android.Manifest.permission.POST_NOTIFICATIONS)
                                            != PackageManager.PERMISSION_GRANTED)
                                a.requestPermissions(
                                        new String[] {
                                            android.Manifest.permission.POST_NOTIFICATIONS
                                        },
                                        407);
                        })
                .show();
    }

    static void show(Activity a, boolean changes) {
        Toast.makeText(a, "Loading local reports…", Toast.LENGTH_SHORT).show();
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    var dao = AppDatabase.getInstance(a).manifests();
                    List<String> labels = new ArrayList<>();
                    List<Runnable> actions = new ArrayList<>();
                    if (changes) {
                        for (var e : dao.changes()) {
                            labels.add(e.summary + "\n" + time(e.occurred));
                            actions.add(
                                    () ->
                                            new AlertDialog.Builder(a)
                                                    .setTitle(e.summary)
                                                    .setMessage(
                                                            e.pkg
                                                                    + "\n"
                                                                    + time(e.occurred)
                                                                    + "\n\n"
                                                                    + e.details
                                                                    + "\n\n"
                                                                    + "Declarations do not"
                                                                    + " establish access or actual"
                                                                    + " use.")
                                                    .setPositiveButton("Close", null)
                                                    .show());
                        }
                    } else {
                        for (var r : dao.all()) {
                            labels.add(r.label + " · " + r.status + "\n" + r.pkg);
                            actions.add(() -> report(a, r));
                        }
                    }
                    a.runOnUiThread(
                            () -> {
                                if (a.isFinishing() || a.isDestroyed()) return;
                                var dialog =
                                        new AlertDialog.Builder(a)
                                                .setTitle(
                                                        changes
                                                                ? "Recent changes"
                                                                : "Installed apps · "
                                                                        + labels.size())
                                                .setPositiveButton("Close", null);
                                if (labels.isEmpty())
                                    dialog.setMessage(
                                            changes
                                                    ? "No changes recorded since the first check."
                                                    : "Refresh apps to collect available"
                                                            + " manifests.");
                                else
                                    dialog.setItems(
                                            labels.toArray(new String[0]),
                                            (d, i) -> actions.get(i).run());
                                dialog.show();
                            });
                });
    }

    private static void report(Activity a, ManifestRow r) {
        StringBuilder text =
                new StringBuilder(
                        r.pkg
                                + " · build "
                                + r.version
                                + "\n"
                                + r.status
                                + " · checked "
                                + time(r.checked)
                                + "\nUpdated "
                                + time(r.updated));
        try {
            if (r.body == null)
                text.append(
                        "\n\n"
                                + "Manifest unavailable. You can still try a live visibility and"
                                + " permission scan.");
            else {
                var m = new JSONObject(r.body);
                text.append("\nAPK files read · ")
                        .append(m.getInt("parts") - m.getInt("missing"))
                        .append("/")
                        .append(m.getInt("parts"));
                text.append("\nBroad visibility declared · ")
                        .append(
                                m.getBoolean("broad")
                                        ? "Yes"
                                        : m.getInt("missing") == 0 ? "No" : "Unknown");
                text.append(
                        "\n\n"
                            + "Declared capabilities only. Use a live scan to check visibility and"
                            + " grant flags.");
                String[] titles = {
                    "Requested permissions",
                    "Package queries",
                    "Provider authorities",
                    "Intent queries"
                };
                int index = 0;
                for (String key : BinaryManifest.FIELDS) {
                    var arr = m.getJSONArray(key);
                    text.append("\n\n").append(titles[index++]).append(" · ").append(arr.length());
                    for (int j = 0; j < arr.length(); j++) {
                        if (key.equals("intents")) {
                            var item = arr.getJSONObject(j);
                            text.append("\n")
                                    .append(item.getJSONArray("actions").optString(0, "Unnamed"));
                            for (String f : new String[] {"categories", "data"})
                                if (item.getJSONArray(f).length() > 0)
                                    text.append(" ").append(item.getJSONArray(f));
                        } else text.append("\n").append(arr.getString(j));
                    }
                }
                text.append("\n\nCombined manifest SHA-256\n").append(m.getString("sha256"));
            }
        } catch (JSONException e) {
            text.append("\nReport unreadable. Refresh the app list.");
        }
        new AlertDialog.Builder(a)
                .setTitle(r.label)
                .setMessage(text)
                .setPositiveButton("Close", null)
                .setNeutralButton("APK fingerprints", (dialog, i) -> fingerprints(a, r))
                .show();
    }

    // Hashing all APKs on every refresh is expensive. Read entire files only by explicit request.
    private static void fingerprints(Activity a, ManifestRow row) {
        Toast.makeText(a, "Reading APK files…", Toast.LENGTH_SHORT).show();
        AppDatabase.DATABASE_EXECUTOR.execute(
                () -> {
                    StringBuilder text = new StringBuilder();
                    try {
                        var pm = a.getPackageManager();
                        var p = pm.getPackageInfo(row.pkg, 0);
                        if (!ManifestIndex.stamp(p).equals(row.stamp))
                            throw new IllegalStateException();
                        List<String> files = new ArrayList<>();
                        files.add(p.applicationInfo.publicSourceDir);
                        if (p.applicationInfo.splitPublicSourceDirs != null)
                            Collections.addAll(files, p.applicationInfo.splitPublicSourceDirs);
                        byte[] buffer = new byte[65536];
                        for (String path : files) {
                            var digest = java.security.MessageDigest.getInstance("SHA-256");
                            try (var stream = new java.io.FileInputStream(path)) {
                                for (int n; (n = stream.read(buffer)) != -1; )
                                    digest.update(buffer, 0, n);
                            }
                            text.append(new java.io.File(path).getName()).append("\n");
                            for (byte b : digest.digest())
                                text.append(String.format(Locale.ROOT, "%02x", b & 255));
                            text.append("\n\n");
                        }
                        if (!ManifestIndex.stamp(pm.getPackageInfo(row.pkg, 0)).equals(row.stamp))
                            throw new IllegalStateException();
                    } catch (Exception e) {
                        text.setLength(0);
                        text.append("APK changed or unavailable. Refresh and try again.");
                    }
                    a.runOnUiThread(
                            () -> {
                                if (!a.isFinishing() && !a.isDestroyed())
                                    new AlertDialog.Builder(a)
                                            .setTitle("APK SHA-256")
                                            .setMessage(text)
                                            .setPositiveButton("Close", null)
                                            .show();
                            });
                });
    }
}
