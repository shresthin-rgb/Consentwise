package com.consentwise.app.evidence;

import android.content.*;
import android.content.pm.*;
import android.net.Uri;

import com.consentwise.app.assessment.Classifier;
import com.consentwise.app.assessment.Rules;
import com.consentwise.app.integration.PrivacyIntelligenceEngine;
import com.consentwise.app.model.*;
import com.consentwise.app.model.PermissionInfo;
import com.consentwise.app.scanner.DeviceScanner;

import org.json.*;

import java.util.*;

public final class Intelligence implements PrivacyIntelligenceEngine {
    private final Context context;
    private final PackageManager pm;
    private final DeviceScanner scanner;
    private final Set<String> partial = new HashSet<>();
    private final Set<String> matched = new HashSet<>();

    public Intelligence(Context c, DeviceScanner s) {
        context = c;
        pm = c.getPackageManager();
        scanner = s;
    }

    private final Map<String, Set<String>> declared = new HashMap<>(), queries = new HashMap<>();

    @Override
    public List<AppInfo> classify(List<AppInfo> apps, List<PermissionInfo> permissions) {
        Classifier classifier;
        try {
            classifier = new Classifier(context.getAssets().open("profiles.json"));
        } catch (java.io.IOException | JSONException unavailable) {
            return apps;
        }
        for (var permission : permissions)
            if (permission.isRequested())
                Classifier.addPermission(
                        declared.computeIfAbsent(permission.getPackageName(), k -> new HashSet<>()),
                        permission.getName());
        List<AppInfo> result = new ArrayList<>();
        for (var app : apps) {
            String pkg = app.getPackageName();
            String label =
                    classifier.classify(
                            app,
                            declared.getOrDefault(pkg, Set.of()),
                            queries.getOrDefault(pkg, Set.of()));
            result.add(
                    new AppInfo(
                            pkg,
                            app.getLabel(),
                            app.getVersionCode(),
                            label,
                            app.getLastUpdateTime()));
        }
        declared.clear();
        queries.clear();
        return result;
    }

    public List<ManifestEvidence> loadManifestEvidence(List<AppInfo> apps) {
        declared.clear();
        queries.clear();
        matched.clear();
        partial.clear();
        List<ManifestEvidence> rows = new ArrayList<>();
        Set<String> inventory = new HashSet<>();
        for (var app : apps) inventory.add(app.getPackageName());
        for (var app : apps) {
            if (scanner.cancelled) break;
            String p = app.getPackageName();
            Candidates candidates = new Candidates(app, inventory, rows);
            try {
                candidates.add(
                        pm.getInstallSourceInfo(p).getInstallingPackageName(),
                        "Installer",
                        "Automatic candidate");
            } catch (Exception ignored) {
            }
            if (scanner.broad.contains(p)) {
                if (p.equals(scanner.focus))
                    for (String target : inventory)
                        candidates.add(target, "Broad", "QUERY_ALL_PACKAGES");
                else candidates.add(scanner.focus, "Broad", "QUERY_ALL_PACKAGES");
            }
            try {
                var record =
                        com.consentwise.app.database.AppDatabase.getInstance(context)
                                .manifests()
                                .get(p);
                if (record == null
                        || !record.current(app.getVersionCode(), app.getLastUpdateTime())) continue;
                JSONObject meta = new JSONObject(record.body);
                if (!Rules.matches(app, meta.getString("package"), meta.getLong("version")))
                    continue;
                candidates.hash = meta.getString("sha256");
                candidates.source = "Device manifest · " + record.status + " · " + record.checked;
                matched.add(p);
                if ("Partial".equals(record.status)) partial.add(p);
                if (!partial.contains(p) && "Unknown".equals(app.getCategory())) {
                    Classifier.readManifest(
                            meta,
                            declared.computeIfAbsent(p, k -> new HashSet<>()),
                            queries.computeIfAbsent(p, k -> new HashSet<>()));
                }
                JSONArray packages = meta.getJSONArray("packages");
                for (int i = 0; i < packages.length(); i++)
                    candidates.add(
                            packages.getString(i), "Explicit package", packages.getString(i));
                JSONArray providers = meta.getJSONArray("providers");
                for (int i = 0; i < providers.length(); i++) {
                    String authority = providers.getString(i);
                    ProviderInfo provider = pm.resolveContentProvider(authority, 0);
                    if (provider != null && provider.exported)
                        candidates.add(provider.packageName, "Provider", authority);
                }
                JSONArray intents = meta.getJSONArray("intents");
                for (int i = 0; i < intents.length(); i++) {
                    try {
                        matchIntent(intents.getJSONObject(i), candidates);
                    } catch (Exception ignored) {
                    }
                }
            } catch (Exception ignored) {
                /* Missing metadata leaves visibility observations intact. */
            }
        }
        return rows;
    }

    private void matchIntent(JSONObject spec, Candidates candidates) throws JSONException {
        JSONArray cats = spec.getJSONArray("categories"), data = spec.getJSONArray("data");
        Intent intent = new Intent(spec.getJSONArray("actions").getString(0));
        for (int i = 0; i < cats.length(); i++) intent.addCategory(cats.getString(i));
        String scheme = null, host = null, mime = null;
        for (int i = 0; i < data.length(); i++) {
            JSONObject item = data.getJSONObject(i);
            scheme = item.optString("scheme", scheme);
            host = item.optString("host", host);
            mime = item.optString("mimeType", mime);
        }
        if (host != null && scheme == null) return;
        Uri uri =
                scheme == null ? null : Uri.parse(scheme + ":" + (host == null ? "" : "//" + host));
        intent.setDataAndType(uri, mime);
        if (!candidates.app.getPackageName().equals(scanner.focus))
            intent.setPackage(scanner.focus);
        List<ResolveInfo> hits = new ArrayList<>(pm.queryIntentActivities(intent, 0));
        hits.addAll(pm.queryIntentServices(intent, 0));
        hits.addAll(pm.queryBroadcastReceivers(intent, 0));
        for (var r : hits) {
            ComponentInfo component = r.activityInfo != null ? r.activityInfo : r.serviceInfo;
            if (component != null && component.exported)
                candidates.add(
                        component.packageName,
                        "Intent",
                        intent.getAction()
                                + (uri == null ? "" : " " + uri)
                                + (mime == null ? "" : " " + mime)
                                + (cats.length() == 0 ? "" : " " + cats));
        }
    }

    private final class Candidates {
        String source = "PackageManager", hash = "";
        final AppInfo app;
        final Set<String> inventory, seen = new HashSet<>();
        final List<ManifestEvidence> rows;

        Candidates(AppInfo app, Set<String> inventory, List<ManifestEvidence> rows) {
            this.app = app;
            this.inventory = inventory;
            this.rows = rows;
        }

        void add(String target, String kind, String detail) {
            String p = app.getPackageName();
            if (target == null || target.equals(p) || !inventory.contains(target)) return;
            if (!p.equals(scanner.focus) && !target.equals(scanner.focus)) return;
            if (seen.add(target + "|" + kind + "|" + detail))
                rows.add(
                        new ManifestEvidence(
                                UUID.randomUUID().toString(),
                                p,
                                target,
                                app.getVersionCode(),
                                kind,
                                detail,
                                source,
                                hash));
        }
    }

    public GraphResult buildGraph(List<VisibilityObservation> observations) {
        return Rules.build(observations);
    }

    public List<AssessmentResult> assessExposure(
            List<AppInfo> apps,
            List<VisibilityObservation> observations,
            List<ManifestEvidence> evidence,
            GraphResult graph) {
        for (var a : apps)
            if (a.getPackageName().equals(scanner.focus))
                return Collections.singletonList(
                        Rules.assess(
                                a,
                                apps,
                                graph,
                                matched.contains(scanner.focus)
                                        ? (partial.contains(scanner.focus)
                                                ? "Partial device manifest"
                                                : "Device manifest matched")
                                        : "Static manifest unavailable for this version"));
        return Collections.emptyList();
    }
}
