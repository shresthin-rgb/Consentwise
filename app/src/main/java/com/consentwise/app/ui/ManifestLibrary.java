package com.consentwise.app.ui;

import android.content.Context;

import androidx.appcompat.app.AlertDialog;

import org.json.*;

import java.util.*;

final class ManifestLibrary {
    static void open(Context c) {
        try {
            List<String> titles = new ArrayList<>();
            List<String> reports = new ArrayList<>();
            for (String file : c.getAssets().list("")) {
                if (!file.endsWith("-base.json") || file.startsWith("com.example.cw")) continue;
                try (var input = c.getAssets().open(file)) {
                    JSONObject m =
                            new JSONObject(
                                    new String(
                                            input.readAllBytes(),
                                            java.nio.charset.StandardCharsets.UTF_8));
                    String pkg = m.getString("package");
                    String title =
                            switch (pkg) {
                                case "in.swiggy.android" -> "Swiggy";
                                case "com.snapdeal.main" -> "Snapdeal";
                                case "com.bt.bms" -> "BookMyShow";
                                default -> pkg;
                            };
                    StringBuilder body =
                            new StringBuilder(
                                    pkg
                                            + " · build "
                                            + m.getLong("version")
                                            + "\n"
                                            + "Static declarations only. Grants, effective"
                                            + " visibility and data use are unknown.\n\n"
                                            + "Broad visibility requested · "
                                            + (m.getBoolean("broad") ? "Yes" : "No"));
                    for (String key :
                            new String[] {"packages", "intents", "providers", "permissions"}) {
                        JSONArray rows = m.getJSONArray(key);
                        body.append("\n\n")
                                .append(rows.length())
                                .append(" ")
                                .append(key)
                                .append("\n");
                        for (int i = 0; i < rows.length(); i++) {
                            if (key.equals("intents")) {
                                JSONObject entry = rows.getJSONObject(i);
                                body.append(entry.getJSONArray("actions").optString(0));
                                for (String field : new String[] {"categories", "data"})
                                    if (entry.getJSONArray(field).length() > 0)
                                        body.append(" ").append(entry.get(field));
                            } else body.append(rows.getString(i));
                            body.append("\n");
                        }
                    }
                    titles.add(title + " " + m.getString("versionName"));
                    reports.add(body + "\nBase APK SHA-256\n" + m.getString("sha256"));
                }
            }
            new AlertDialog.Builder(c)
                    .setTitle("Examples · offline APK reports")
                    .setItems(
                            titles.toArray(new String[0]),
                            (d, i) ->
                                    new AlertDialog.Builder(c)
                                            .setTitle(titles.get(i))
                                            .setMessage(reports.get(i))
                                            .setPositiveButton("Close", null)
                                            .show())
                    .show();
        } catch (Exception e) {
            android.widget.Toast.makeText(
                            c, "Reports unavailable", android.widget.Toast.LENGTH_SHORT)
                    .show();
        }
    }
}
