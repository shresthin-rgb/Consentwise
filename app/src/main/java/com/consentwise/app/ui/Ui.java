package com.consentwise.app.ui;

import android.content.Context;
import android.graphics.drawable.Drawable;
import android.view.*;
import android.widget.*;

import com.consentwise.app.R;
import com.consentwise.app.model.*;
import com.google.android.material.bottomsheet.BottomSheetDialog;

import java.text.DateFormat;
import java.util.*;

final class Ui {
    static int dp(Context c, int n) {
        return Math.round(n * c.getResources().getDisplayMetrics().density);
    }

    static String time(long timestamp) {
        return DateFormat.getDateTimeInstance(DateFormat.MEDIUM, DateFormat.SHORT)
                .format(new Date(timestamp));
    }

    static String label(List<AppInfo> apps, String pkg) {
        if (apps != null)
            for (var a : apps) if (a.getPackageName().equals(pkg)) return a.getLabel();
        return pkg;
    }

    static String status(String state) {
        return switch (state) {
            case "CANCELLED" -> "Scan stopped";
            case "COMPLETE" -> "Checked";
            case "PARTIAL" -> "Some checks incomplete";
            default -> "No results";
        };
    }

    static Drawable icon(Context c, String pkg) {
        try {
            return c.getPackageManager().getApplicationIcon(pkg).mutate();
        } catch (Exception ignored) {
            return c.getDrawable(R.drawable.ic_details);
        }
    }

    static String progress(String msg) {
        if (msg == null) return "Getting ready…";
        if (msg.startsWith("Checking manifests"))
            return msg.replace("Checking manifests", "Reading app information");
        if (msg.endsWith(" checks")) return "Checking connections · " + msg.replace(" checks", "");
        return "Getting apps ready…";
    }

    static TextView text(LinearLayout box, String s, int size, boolean bold) {
        var c = box.getContext();
        var t = new TextView(c);
        t.setText(s);
        t.setTextSize(size);
        t.setTypeface(
                android.graphics.Typeface.create(
                        c.getResources().getFont(R.font.manrope), bold ? 800 : 500, false));
        t.setTextColor(c.getColor(bold ? R.color.text_primary : R.color.text_secondary));
        t.setPadding(0, dp(c, 4), 0, dp(c, 4));
        box.addView(t);
        return t;
    }

    static LinearLayout box(LinearLayout parent, int background, boolean horizontal) {
        var c = parent.getContext();
        var b = new LinearLayout(c);
        b.setOrientation(horizontal ? LinearLayout.HORIZONTAL : LinearLayout.VERTICAL);
        if (horizontal) b.setGravity(Gravity.CENTER_VERTICAL);
        if (background != 0) {
            b.setBackgroundResource(background);
            int p = dp(c, 14);
            b.setPadding(p, p, p, p);
        }
        var lp = new LinearLayout.LayoutParams(-1, -2);
        lp.bottomMargin = dp(c, 10);
        parent.addView(b, lp);
        return b;
    }

    static void sheet(Context c, String title, String body, String technical) {
        var d = new BottomSheetDialog(c);
        var scroll = new ScrollView(c);
        var b = new LinearLayout(c);
        b.setOrientation(LinearLayout.VERTICAL);
        int pad = dp(c, 22);
        b.setPadding(pad, pad, pad, pad);
        text(b, title, 21, true);
        text(b, body, 15, false);
        if (!technical.isEmpty()) {
            var more = text(b, "Technical details  ⌄", 14, true);
            more.setMinHeight(dp(c, 48));
            var t = text(b, technical, 13, false);
            t.setTextIsSelectable(true);
            t.setVisibility(View.GONE);
            more.setOnClickListener(v -> t.setVisibility(t.isShown() ? View.GONE : View.VISIBLE));
        }
        var done = new com.google.android.material.button.MaterialButton(c);
        done.setText("Got it");
        done.setAllCaps(false);
        done.setOnClickListener(v -> d.dismiss());
        b.addView(done);
        scroll.addView(b);
        d.setContentView(scroll);
        d.show();
    }

    static String permission(Context c, String name) {
        if (name.equals("Permission list unavailable")) return "Permission list unavailable";
        try {
            var pm = c.getPackageManager();
            String label = pm.getPermissionInfo(name, 0).loadLabel(pm).toString();
            if (!label.equals(name) && !label.isEmpty())
                return Character.toUpperCase(label.charAt(0)) + label.substring(1);
        } catch (Exception ignored) {
        }
        String words =
                name.substring(name.lastIndexOf('.') + 1)
                        .replace('_', ' ')
                        .toLowerCase(Locale.ROOT);
        return words.isEmpty()
                ? "Other permission"
                : Character.toUpperCase(words.charAt(0)) + words.substring(1);
    }
}
