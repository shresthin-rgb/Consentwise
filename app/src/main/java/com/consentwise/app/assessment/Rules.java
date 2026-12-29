package com.consentwise.app.assessment;

import static com.consentwise.app.model.VisibilityStatus.*;

import com.consentwise.app.model.*;

import java.util.*;

public final class Rules {
    public static boolean matches(AppInfo installed, String pkg, long version) {
        return installed.getPackageName().equals(pkg) && installed.getVersionCode() == version;
    }

    public static String necessity(String category, String permission) {
        if (!permission.startsWith("android.permission.")) return "Unknown";
        return switch (permission.substring(19)) {
            case "ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION" ->
                    category.equals("Navigation")
                            ? "Expected for maps"
                            : "Review location features";
            case "RECORD_AUDIO" ->
                    category.equals("Calculator")
                            ? "Potentially unnecessary · check voice input"
                            : category.equals("Communication")
                                    ? "Expected for voice calls"
                                    : "Review voice features";
            case "QUERY_ALL_PACKAGES" -> "Review broad app discovery";
            case "READ_CONTACTS",
                            "CAMERA",
                            "ACCESS_BACKGROUND_LOCATION",
                            "READ_SMS",
                            "READ_MEDIA_IMAGES" ->
                    "Review in Android Settings";
            default -> "Unknown";
        };
    }

    public static GraphResult build(List<VisibilityObservation> rows) {
        Map<String, Set<String>> out = new HashMap<>(), in = new HashMap<>();
        Map<String, VisibilityStatus> status = new HashMap<>();
        for (var r : rows) {
            String a = r.getSourcePackage(), b = r.getTargetPackage();
            if (a.equals(b)) continue;
            var previous = status.put(GraphResult.pairKey(a, b), r.getStatus());
            if (previous == VISIBLE && r.getStatus() != VISIBLE) {
                out.get(a).remove(b);
                in.get(b).remove(a);
            }
            if (r.getStatus() == VISIBLE) {
                out.computeIfAbsent(a, k -> new HashSet<>()).add(b);
                in.computeIfAbsent(b, k -> new HashSet<>()).add(a);
            }
        }
        return new GraphResult(out, in, status);
    }

    public static AssessmentResult assess(
            AppInfo source, List<AppInfo> apps, GraphResult graph, String manifest) {
        var report = new Exposure(source.getPackageName(), apps, graph);
        var counts = report.all;
        return new AssessmentResult(
                source.getPackageName(),
                counts.rate(),
                counts.coverage() == null ? -1 : counts.coverage(),
                counts.resolved(),
                counts.total(),
                0,
                report.summary(),
                manifest + " · Inventory only. Discoverability does not prove use or data access.",
                Exposure.VERSION);
    }
}
