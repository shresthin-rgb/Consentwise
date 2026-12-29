package com.consentwise.app.scanner;

import static com.consentwise.app.model.VisibilityStatus.*;

import android.content.Context;
import android.content.pm.PackageInfo;
import android.content.pm.ApplicationInfo;
import android.content.pm.PackageManager;
import android.os.Build;

import com.consentwise.app.assessment.Rules;
import com.consentwise.app.integration.ScannerEngine;
import com.consentwise.app.model.*;

import java.util.*;
import java.util.function.Consumer;

public final class DeviceScanner implements ScannerEngine {
    private final PackageManager pm;
    private final String own;
    private final Consumer<String> progress;
    public volatile boolean cancelled;
    public String focus;
    public final Set<String> broad = new HashSet<>();

    public DeviceScanner(Context c, Consumer<String> progress) {
        pm = c.getPackageManager();
        own = c.getPackageName();
        this.progress = progress;
    }

    private static String category(int category) {
        return switch (category) {
            case ApplicationInfo.CATEGORY_GAME -> "Games";
            case ApplicationInfo.CATEGORY_AUDIO -> "Audio";
            case ApplicationInfo.CATEGORY_VIDEO -> "Video";
            case ApplicationInfo.CATEGORY_IMAGE -> "Photography";
            case ApplicationInfo.CATEGORY_SOCIAL -> "Social";
            case ApplicationInfo.CATEGORY_NEWS -> "News";
            case ApplicationInfo.CATEGORY_MAPS -> "Navigation";
            case ApplicationInfo.CATEGORY_PRODUCTIVITY -> "Productivity";
            case ApplicationInfo.CATEGORY_ACCESSIBILITY -> "Accessibility";
            default -> "Unknown";
        };
    }

    public List<AppInfo> scanInstalledApps() {
        List<AppInfo> list = new ArrayList<>();
        for (PackageInfo p : pm.getInstalledPackages(PackageManager.PackageInfoFlags.of(0))) {
            if (own.equals(p.packageName) || p.applicationInfo == null) continue;
            String label = p.packageName;
            try {
                label = p.applicationInfo.loadLabel(pm).toString();
            } catch (RuntimeException ignored) {
            }
            list.add(
                    new AppInfo(
                            p.packageName,
                            label,
                            p.getLongVersionCode(),
                            category(p.applicationInfo.category),
                            p.lastUpdateTime));
        }
        list.sort(Comparator.comparing(AppInfo::getLabel, String.CASE_INSENSITIVE_ORDER));
        return list;
    }

    public List<PermissionInfo> scanPermissions(List<AppInfo> apps) {
        broad.clear();
        List<PermissionInfo> rows = new ArrayList<>();
        for (var a : apps) {
            String pkg = a.getPackageName();
            if (cancelled) break;
            try {
                var p =
                        pm.getPackageInfo(
                                pkg,
                                PackageManager.PackageInfoFlags.of(PackageManager.GET_PERMISSIONS));
                if (p.getLongVersionCode() != a.getVersionCode()) throw new IllegalStateException();
                if (p.requestedPermissions == null) continue;
                for (int i = 0; i < p.requestedPermissions.length; i++) {
                    String name = p.requestedPermissions[i];
                    if ("android.permission.QUERY_ALL_PACKAGES".equals(name)) broad.add(pkg);
                    int[] flags = p.requestedPermissionsFlags;
                    String grant =
                            flags == null || flags.length <= i
                                    ? "UNKNOWN"
                                    : (flags[i] & PackageInfo.REQUESTED_PERMISSION_GRANTED) != 0
                                            ? "GRANTED"
                                            : "DENIED";
                    rows.add(
                            new PermissionInfo(
                                    pkg,
                                    name,
                                    true,
                                    grant,
                                    Rules.necessity(a.getCategory(), name)));
                }
            } catch (PackageManager.NameNotFoundException | RuntimeException ex) {
                rows.add(
                        new PermissionInfo(
                                pkg,
                                "Permission list unavailable",
                                false,
                                "UNKNOWN",
                                "Refresh the scan"));
            }
        }
        return rows;
    }

    public List<VisibilityObservation> verifyVisibility(
            String id, String selected, List<AppInfo> apps) {
        focus = Objects.requireNonNull(selected);
        List<VisibilityObservation> result = new ArrayList<>();
        List<String> peers = new ArrayList<>();
        for (var a : apps) if (!selected.equals(a.getPackageName())) peers.add(a.getPackageName());
        for (int start = 0; start < peers.size(); start += 32) {
            String[] batch =
                    peers.subList(start, Math.min(start + 32, peers.size())).toArray(new String[0]);
            boolean[] answers = null;
            if (!cancelled && Build.VERSION.SDK_INT >= 34) {
                try {
                    answers = pm.canPackageQuery(selected, batch);
                } catch (PackageManager.NameNotFoundException | RuntimeException ignored) {
                    /* Retry individually. */
                }
            }
            for (int i = 0; i < batch.length; i++) {
                result.add(
                        check(
                                id,
                                selected,
                                batch[i],
                                answers != null && i < answers.length ? answers[i] : null));
                result.add(check(id, batch[i], selected, null));
            }
            if (!cancelled) progress.accept(result.size() + " / " + (2 * peers.size()) + " checks");
        }
        return result;
    }

    private VisibilityObservation check(String id, String a, String b, Boolean answer) {
        VisibilityStatus status;
        String reason;
        try {
            if (cancelled && answer == null) {
                status = NOT_CHECKED;
                reason = "Cancelled";
            } else {
                status =
                        (answer != null ? answer : pm.canPackageQuery(a, b))
                                ? VISIBLE
                                : NOT_VISIBLE;
                reason =
                        status == VISIBLE
                                ? "Discoverable · actual use unknown"
                                : "Not discoverable at scan time";
            }
        } catch (PackageManager.NameNotFoundException | RuntimeException e) {
            status = UNKNOWN;
            reason = "Unavailable · " + e.getClass().getSimpleName();
        }
        return new VisibilityObservation(
                id, a, b, status, answer == null ? "canPackageQuery" : "Batch", reason);
    }
}
