package com.consentwise.app.manifest;

import org.json.*;

import java.util.*;

public final class ManifestDiff {
    private static String canonical(Object obj) throws JSONException {
        if (obj instanceof JSONObject) {
            JSONObject o = (JSONObject) obj;
            TreeMap<String, String> fields = new TreeMap<>();
            var keys = o.keys();
            while (keys.hasNext()) {
                String k = keys.next();
                fields.put(k, canonical(o.get(k)));
            }
            return fields.toString();
        }
        if (obj instanceof JSONArray) {
            return values((JSONArray) obj).toString();
        }
        return String.valueOf(obj);
    }

    private static Set<String> values(JSONArray arr) throws JSONException {
        Set<String> set = new TreeSet<>();
        for (int i = 0; i < arr.length(); i++) set.add(canonical(arr.get(i)));
        return set;
    }

    public static String compare(JSONObject previous, JSONObject now) throws JSONException {
        StringBuilder changes = new StringBuilder();
        for (String key : BinaryManifest.FIELDS) {
            var a = values(previous.getJSONArray(key));
            var b = values(now.getJSONArray(key));
            for (String value : b)
                if (!a.contains(value))
                    changes.append("+ ").append(key).append(" · ").append(value).append("\n");
            for (String value : a)
                if (!b.contains(value))
                    changes.append("− ").append(key).append(" · ").append(value).append("\n");
        }
        return changes.toString();
    }
}
