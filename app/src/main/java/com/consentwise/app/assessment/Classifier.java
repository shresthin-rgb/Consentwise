package com.consentwise.app.assessment;

import com.consentwise.app.model.*;

import org.json.*;

import java.io.*;
import java.util.*;

/** Optional inference for missing OS labels. Never used as a visibility weight. */
public final class Classifier {
    public static final String PREFIX = "Estimated: ";
    private final Map<String, List<Set<String>>> profiles = new TreeMap<>();
    private final double minimum, margin;

    public Classifier(InputStream input) throws IOException, JSONException {
        StringBuilder text = new StringBuilder();
        try (BufferedReader in =
                new BufferedReader(
                        new InputStreamReader(input, java.nio.charset.StandardCharsets.UTF_8))) {
            String line;
            while ((line = in.readLine()) != null) text.append(line);
        }
        JSONObject json = new JSONObject(text.toString());
        minimum = json.getDouble("minimum");
        margin = json.getDouble("margin");
        JSONObject data = json.getJSONObject("profiles");
        for (Iterator<String> it = data.keys(); it.hasNext(); ) {
            String key = it.next();
            JSONArray a = data.getJSONArray(key);
            profiles.put(
                    key,
                    List.of(
                            tokens(a.getString(0)),
                            new HashSet<>(Arrays.asList(a.getString(1).split(" "))),
                            tokens(a.getString(2))));
        }
    }

    static Set<String> tokens(String input) {
        Set<String> terms = new HashSet<>();
        for (String word :
                input.replaceAll("([a-z])([A-Z])", "$1 $2")
                        .toLowerCase(Locale.ROOT)
                        .split("[^a-z0-9_]+")) {
            if (word.length() > 1
                    && !Set.of("com", "org", "net", "android", "app", "action", "intent")
                            .contains(word)) terms.add(word);
        }
        return terms;
    }

    public static double jaccard(Set<String> a, Set<String> b) {
        int common = 0;
        for (String s : a) if (b.contains(s)) common++;
        int union = a.size() + b.size() - common;
        return union == 0 ? 0 : (double) common / union;
    }

    public String classify(AppInfo app, Set<String> permissions, Set<String> intents) {
        if (!app.getCategory().equalsIgnoreCase("Unknown")) return app.getCategory();
        Set<String> names = tokens(app.getLabel() + " " + app.getPackageName());
        Set<String> queries = new HashSet<>();
        for (String intent : intents) queries.addAll(tokens(intent));
        List<Set<String>> features = List.of(names, permissions, queries);
        String best = "Unknown";
        double first = 0, second = 0;
        for (var row : profiles.entrySet()) {
            int used = 0, hits = 0;
            double sum = 0;
            for (int i = 0; i < features.size(); i++) {
                var f = features.get(i);
                if (f.isEmpty()) continue;
                double s = jaccard(f, row.getValue().get(i));
                if (s > 0) hits++;
                sum += s;
                used++;
            }
            // Queries describe other apps' abilities. Require a matching name as well.
            if (hits < 2 || Collections.disjoint(names, row.getValue().get(0))) continue;
            double score = sum / used;
            if (score > first) {
                second = first;
                first = score;
                best = row.getKey();
            } else second = Math.max(second, score);
        }
        return first >= minimum && first - second >= margin ? PREFIX + best : "Unknown";
    }

    public static void addPermission(Set<String> result, String name) {
        if (name.startsWith("android.permission."))
            result.add(name.substring(name.lastIndexOf('.') + 1));
    }

    public static void readManifest(JSONObject meta, Set<String> permissions, Set<String> intents)
            throws JSONException {
        JSONArray declared = meta.getJSONArray("permissions");
        for (int i = 0; i < declared.length(); i++)
            addPermission(permissions, declared.getString(i));
        JSONArray specs = meta.getJSONArray("intents");
        for (int i = 0; i < specs.length(); i++) {
            var spec = specs.getJSONObject(i);
            var actions = spec.getJSONArray("actions");
            for (int j = 0; j < actions.length(); j++) intents.add(actions.getString(j));
            var data = spec.getJSONArray("data");
            for (int j = 0; j < data.length(); j++)
                intents.add(data.getJSONObject(j).optString("scheme", ""));
        }
    }
}
