package com.consentwise.app.assessment;

import com.consentwise.app.model.*;

import org.json.*;

import java.io.*;
import java.util.*;

/** Optional inference for missing OS labels. Never used as a visibility weight. */
public final class Classifier {
    public static final String PREFIX = "Estimated: ";
    private final Map<String, List<Set<String>>> profiles = new TreeMap<>();
    private record Signature(Set<String> required, Set<String> hints) {
        boolean matches(Set<String> permissions, Set<String> queries) {
            return permissions.containsAll(required)
                    && (hints.isEmpty() || !Collections.disjoint(hints, queries));
        }
    }

    private final Map<String, List<Signature>> signatures = new HashMap<>();
    private final Set<String> permissionTerms = new HashSet<>(), queryTerms = new HashSet<>();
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
            permissionTerms.addAll(profiles.get(key).get(1));
            queryTerms.addAll(profiles.get(key).get(2));
            JSONObject rules = json.optJSONObject("signatures");
            if (rules == null || !rules.has(key)) continue;
            JSONArray alternatives = rules.getJSONArray(key);
            for (int i = 0; i < alternatives.length(); i++) {
                JSONArray rule = alternatives.getJSONArray(i);
                Set<String> required = Set.of(rule.getString(0).split(" "));
                Set<String> hints = tokens(rule.getString(1));
                if (required.size() < 2 || !profiles.get(key).get(1).containsAll(required)
                        || !profiles.get(key).get(2).containsAll(hints))
                    throw new JSONException("Invalid category signature for " + key);
                signatures.computeIfAbsent(key, ignored -> new ArrayList<>())
                        .add(new Signature(required, hints));
            }
        }
    }

    static Set<String> tokens(String input) {
        Set<String> terms = new HashSet<>();
        for (String word :
                java.text.Normalizer.normalize(input, java.text.Normalizer.Form.NFKC)
                        .replaceAll("([\\p{Ll}])([\\p{Lu}])", "$1 $2")
                        .toLowerCase(Locale.ROOT)
                        .split("[^\\p{L}\\p{M}\\p{N}_]+")) {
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
        Set<String> relevant = new HashSet<>(permissions);
        relevant.retainAll(permissionTerms);
        queries.retainAll(queryTerms);

        // Synonyms vote once per category, regardless of the number of translations.
        Set<String> named = new HashSet<>();
        for (var row : profiles.entrySet())
            if (!Collections.disjoint(names, row.getValue().get(0))) named.add(row.getKey());

        if (named.isEmpty()) {
            Set<String> supported = new HashSet<>();
            // A query alone describes another app. Require a specific permission bundle.
            for (var row : signatures.entrySet()) {
                if (row.getValue().stream().anyMatch(rule -> rule.matches(relevant, queries)))
                    supported.add(row.getKey());
            }
            if (supported.size() != 1) return "Unknown";
            String candidate = supported.iterator().next();
            var profile = profiles.get(candidate);
            double score = jaccard(relevant, profile.get(1));
            if (!queries.isEmpty()) score = (score + jaccard(queries, profile.get(2))) / 2;
            return score >= minimum ? PREFIX + candidate : "Unknown";
        }

        String best = "Unknown";
        double first = 0, second = 0;
        for (String key : named) {
            // Hardware helpers use the camera without offering a photography feature.
            if (key.equals("Photography")
                    && !Collections.disjoint(names, Set.of("sensor", "factory", "diagnostic", "proxy"))
                    && Collections.disjoint(names, Set.of("gallery", "photos", "photography")))
                continue;
            var profile = profiles.get(key);
            double permissionScore = jaccard(relevant, profile.get(1));
            double queryScore = jaccard(queries, profile.get(2));
            if (permissionScore == 0 && queryScore == 0) continue;
            int used = 1 + (relevant.isEmpty() ? 0 : 1) + (queries.isEmpty() ? 0 : 1);
            double score = (jaccard(named, Set.of(key)) + permissionScore + queryScore) / used;
            if (score > first) {
                second = first;
                first = score;
                best = key;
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
