package com.consentwise.app.assessment;

import static com.consentwise.app.model.VisibilityStatus.*;

import com.consentwise.app.model.*;

import java.util.*;

public final class Rules {
    public static final Map<String, Integer> weights =
            Map.of(
                    "Utility",
                    1,
                    "Navigation",
                    1,
                    "Calculator",
                    1,
                    "Entertainment",
                    2,
                    "Shopping",
                    2,
                    "Social",
                    3,
                    "Communication",
                    3,
                    "Finance",
                    4,
                    "Dating",
                    4,
                    "Health",
                    5);

    public static boolean matches(AppInfo installed, String pkg, long version) {
        return installed.getPackageName().equals(pkg) && installed.getVersionCode() == version;
    }

    public static String category(String p, int androidCategory) {
        return switch (p) {
            case "com.bt.bms" -> "Entertainment";
            case "in.swiggy.android",
                            "com.snapdeal.main",
                            "com.amazon.mShop.android.shopping",
                            "com.flipkart.android" ->
                    "Shopping";
            case "com.google.android.apps.maps" -> "Navigation";
            case "com.google.android.calculator", "com.android.calculator2" -> "Calculator";
            case "com.whatsapp", "org.telegram.messenger", "com.google.android.apps.messaging" ->
                    "Communication";
            case "com.instagram.android", "com.facebook.katana", "com.twitter.android" -> "Social";
            case "com.google.android.apps.nbu.paisa.user", "com.phonepe.app", "net.one97.paytm" ->
                    "Finance";
            case "com.google.android.apps.fitness", "com.sec.android.app.shealth" -> "Health";
            case "com.tinder" -> "Dating";
            default ->
                    switch (androidCategory) {
                        case 0, 1, 2 -> "Entertainment";
                        case 4 -> "Social";
                        case 6 -> "Navigation";
                        case 7 -> "Utility";
                        default -> "Unknown";
                    };
        };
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
            status.put(GraphResult.pairKey(a, b), r.getStatus());
            if (r.getStatus() == VISIBLE) {
                out.computeIfAbsent(a, k -> new HashSet<>()).add(b);
                in.computeIfAbsent(b, k -> new HashSet<>()).add(a);
            }
        }
        return new GraphResult(out, in, status);
    }

    public static AssessmentResult assess(
            AppInfo source, List<AppInfo> apps, GraphResult graph, String manifest) {
        int known = 0, resolved = 0, seen = 0, total = 0, sensitive = 0;
        String pkg = source.getPackageName();
        int eligible = 0;
        for (var target : apps) {
            if (pkg.equals(target.getPackageName())) continue;
            eligible++;
            var status =
                    graph.getObservationStatuses()
                            .get(GraphResult.pairKey(pkg, target.getPackageName()));
            if (status != VISIBLE && status != NOT_VISIBLE) continue;
            resolved++;
            Integer weight = weights.get(target.getCategory());
            if (weight == null) continue;
            known++;
            total += weight;
            if (status == VISIBLE) {
                seen += weight;
                if (weight >= 4) sensitive++;
            }
        }
        return new AssessmentResult(
                pkg,
                total == 0 ? null : 100.0 * seen / total,
                eligible == 0 ? -1 : 100.0 * resolved / eligible,
                resolved,
                eligible,
                weights.getOrDefault(source.getCategory(), 0),
                "Outgoing resolved "
                        + resolved
                        + "/"
                        + eligible
                        + " · classified "
                        + known
                        + "/"
                        + resolved
                        + " · sensitive visible "
                        + sensitive,
                manifest + " · Experimental weights. Usage and transmission unknown.",
                "research-1");
    }
}
