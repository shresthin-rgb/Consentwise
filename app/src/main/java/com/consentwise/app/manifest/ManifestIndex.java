package com.consentwise.app.manifest;

import android.content.*;
import android.content.pm.*;

import com.consentwise.app.database.*;
import com.consentwise.app.updates.PrivacyAlerts;

import org.json.*;

import java.io.*;
import java.util.*;
import java.util.function.*;

/** All callers run on the shared serial database executor. Never load code from a package. */
public final class ManifestIndex {
    private final Context ctx;
    private final AppDatabase db;
    private final ManifestDao dao;
    private final PackageManager pm;

    private final SharedPreferences state;

    public ManifestIndex(Context context) {
        this(context, AppDatabase.getInstance(context), context.getSharedPreferences("index", 0));
    }

    ManifestIndex(Context context, AppDatabase database, SharedPreferences preferences) {
        state = preferences;
        ctx = context.getApplicationContext();
        db = database;
        dao = db.manifests();
        pm = ctx.getPackageManager();
    }

    private static List<File> paths(PackageInfo p) {
        ApplicationInfo a = p.applicationInfo;
        List<File> files = new ArrayList<>();
        files.add(new File(a.publicSourceDir));
        if (a.splitPublicSourceDirs != null)
            for (String s : a.splitPublicSourceDirs) files.add(new File(s));
        return files;
    }

    public static String stamp(PackageInfo p) {
        var a = p.applicationInfo;
        return p.getLongVersionCode()
                + "|"
                + p.lastUpdateTime
                + "|"
                + p.firstInstallTime
                + "|"
                + a.publicSourceDir
                + "|"
                + Arrays.toString(a.splitPublicSourceDirs);
    }

    private UpdateRow event(String pkg, String title, String body) {
        var e = new UpdateRow();
        e.pkg = pkg;
        e.occurred = System.currentTimeMillis();
        e.summary = title;
        e.details = body.length() > 60000 ? body.substring(0, 60000) + "…" : body;
        return e;
    }

    private boolean inspect(PackageInfo p, boolean initial, boolean force) {
        String name = p.packageName;
        ManifestRow old = dao.get(name);
        long time = System.currentTimeMillis();
        boolean same = old != null && stamp(p).equals(old.stamp);
        if (same && !force && ("Complete".equals(old.status) || time - old.checked < 3600000))
            return false;
        ManifestRow r = new ManifestRow();
        r.pkg = name;
        r.label = name;
        r.version = p.getLongVersionCode();
        r.updated = p.lastUpdateTime;
        r.stamp = stamp(p);
        r.checked = time;
        r.baseline = old == null ? null : old.baseline;
        try {
            r.label = p.applicationInfo.loadLabel(pm).toString();
        } catch (RuntimeException ignored) {
        }
        String detail = null;
        try {
            JSONObject fresh = BinaryManifest.extract(name, r.version, paths(p));
            if (!stamp(pm.getPackageInfo(name, 0)).equals(r.stamp)) return false;
            if (p.applicationInfo.splitSourceDirs != null
                    && (p.applicationInfo.splitPublicSourceDirs == null
                            || p.applicationInfo.splitPublicSourceDirs.length
                                    < p.applicationInfo.splitSourceDirs.length)) {
                int omitted =
                        p.applicationInfo.splitSourceDirs.length
                                - (p.applicationInfo.splitPublicSourceDirs == null
                                        ? 0
                                        : p.applicationInfo.splitPublicSourceDirs.length);
                fresh.put("missing", fresh.getInt("missing") + omitted)
                        .put("parts", fresh.getInt("parts") + omitted);
            }
            String payload = fresh.toString();
            if (payload.length() > 180000) throw new IOException("Oversized report");
            r.body = payload;
            if (fresh.getInt("missing") == 0) {
                r.status = "Complete";
                if (r.baseline != null)
                    detail = ManifestDiff.compare(new JSONObject(r.baseline), fresh);
                r.baseline = payload;
            } else r.status = "Partial";
        } catch (Exception inaccessible) {
            r.status = "Unavailable";
            r.body = null;
        }
        boolean changed = !initial && (old == null || !same || !r.status.equals(old.status));
        boolean alert = detail != null && !detail.isEmpty();
        String title =
                old == null ? "Newly discovered" : same ? "Analysis refreshed" : "Package changed";
        String explanation =
                detail == null
                        ? "No comparable complete manifests."
                        : alert ? detail : "No change in tracked declarations.";
        UpdateRow entry =
                event(
                        name,
                        title + " · " + r.label,
                        (old == null ? "" : "Build " + old.version + " → ")
                                + r.version
                                + " · "
                                + r.status
                                + "\n"
                                + explanation);
        db.runInTransaction(
                () -> {
                    dao.save(r);
                    if (changed || alert) dao.log(entry);
                });
        if (alert) PrivacyAlerts.send(ctx);
        return changed || alert;
    }

    public Set<String> sync(BooleanSupplier stop, Consumer<String> progress, String force) {
        var packages = pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0));
        return reconcile(packages, stop, progress, force);
    }

    Set<String> reconcile(List<PackageInfo> packages, BooleanSupplier stop,
            Consumer<String> progress, String force) {
        Set<String> missing = new HashSet<>(dao.names()), changed = new LinkedHashSet<>();
        // Persist before the first row. Cancellation or process death can leave a
        // partially populated cache, which is still the initial inventory.
        boolean initial = missing.isEmpty() || state.getBoolean("initializing", false);
        if (missing.isEmpty() && !state.edit().putBoolean("initializing", true).commit())
            throw new IllegalStateException("Could not record initial indexing state");
        int i = 0;
        for (var p : packages) {
            if (stop.getAsBoolean()) return changed;
            missing.remove(p.packageName);
            if (p.packageName.equals(ctx.getPackageName()) || p.applicationInfo == null) continue;
            if (++i % 10 == 1)
                progress.accept("Checking manifests · " + i + " / " + packages.size());
            if (inspect(p, initial, p.packageName.equals(force))) changed.add(p.packageName);
        }
        if (!stop.getAsBoolean() && !packages.isEmpty())
            for (String pkg : missing) {
                db.runInTransaction(
                        () -> {
                            dao.remove(pkg);
                            dao.log(
                                    event(
                                            pkg,
                                            "No longer visible",
                                            "Removed or outside the current Android profile or"
                                                + " visibility scope."));
                        });
                changed.add(pkg);
            }
        if (initial && !stop.getAsBoolean() && !packages.isEmpty())
            state.edit().remove("initializing").commit();
        dao.trim();
        return changed;
    }
}
