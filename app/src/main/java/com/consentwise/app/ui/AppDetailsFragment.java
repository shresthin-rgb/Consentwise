package com.consentwise.app.ui;

import static com.consentwise.app.ui.Ui.*;

import android.os.Bundle;
import android.view.*;
import android.widget.*;

import androidx.fragment.app.Fragment;
import androidx.lifecycle.ViewModelProvider;
import androidx.recyclerview.widget.*;

import com.consentwise.app.R;
import com.consentwise.app.assessment.Exposure;
import com.consentwise.app.model.*;
import com.consentwise.app.viewmodel.PrivacyViewModel;
import com.google.android.material.button.MaterialButton;
import com.google.android.material.progressindicator.CircularProgressIndicator;

import java.util.*;

public class AppDetailsFragment extends Fragment {
    private PrivacyViewModel model;

    public AppDetailsFragment() {
        super(R.layout.fragment_app_details);
    }

    @Override
    public void onViewCreated(View view, Bundle state) {
        model = new ViewModelProvider(requireActivity()).get(PrivacyViewModel.class);
        RecyclerView list = view.findViewById(R.id.rv_permissions);
        list.setLayoutManager(new LinearLayoutManager(requireContext()));
        PermissionListAdapter adapter = new PermissionListAdapter();
        list.setAdapter(adapter);
        LinearLayout report = view.findViewById(R.id.report);
        Button again = view.findViewById(R.id.rescan);
        var owner = getViewLifecycleOwner();
        model.getUiState()
                .observe(
                        owner,
                        s -> {
                            report.removeAllViews();
                            adapter.submitData(List.of());
                            again.setVisibility(View.VISIBLE);
                            if (s == PrivacyViewModel.UiState.PENDING) {
                                text(report, "Checking your apps…", 24, true);
                                var p = new CircularProgressIndicator(requireContext());
                                p.setTag("scanRing");
                                p.setIndicatorSize(dp(requireContext(), 88));
                                p.setTrackThickness(dp(requireContext(), 6));
                                p.setTrackColor(0xff245043);
                                p.setIndeterminate(true);
                                var lp = new LinearLayout.LayoutParams(-2, -2);
                                lp.gravity = Gravity.CENTER_HORIZONTAL;
                                lp.setMargins(0, 24, 0, 24);
                                report.addView(p, lp);
                                text(report, progress(model.progress.getValue()), 14, false)
                                        .setTag("progress");
                                again.setText("Cancel");
                                again.setOnClickListener(v -> model.cancel());
                                return;
                            }
                            if (s == PrivacyViewModel.UiState.ERROR) {
                                text(report, "We couldn’t finish this check.", 22, true);
                                text(report, "Refresh your apps on Home and try again.", 15, false);
                                home(again);
                                return;
                            }
                            ScanResult scan = model.getCurrentScan().getValue();
                            String pkg = model.getSelectedPackage().getValue();
                            if (scan == null || pkg == null) {
                                text(report, "App details", 25, true);
                                text(
                                        report,
                                        "Choose an app on Home to check what it can discover.",
                                        15,
                                        false);
                                home(again);
                                return;
                            }
                            again.setText("Rescan app");
                            again.setOnClickListener(v -> model.scan(pkg));
                            show(report, scan, pkg, adapter);
                        });
        model.progress.observe(
                owner,
                msg -> {
                    TextView t = report.findViewWithTag("progress");
                    if (t != null) {
                        t.setText(progress(msg));
                        CircularProgressIndicator ring = report.findViewWithTag("scanRing");
                        if (msg != null && msg.matches("[0-9]+ / [0-9]+ checks")) {
                            String[] parts = msg.split(" ");
                            int done = Integer.parseInt(parts[0]),
                                    total = Integer.parseInt(parts[2]);
                            if (total > 0)
                                ring.setProgressCompat((int) (100.0 * done / total), true);
                        }
                    }
                });
    }

    private void home(Button button) {
        button.setText("Choose an app");
        button.setOnClickListener(
                v -> ((MainActivity) requireActivity()).navigateToTab(R.id.nav_dashboard));
    }

    private void show(
            LinearLayout report, ScanResult scan, String pkg, PermissionListAdapter adapter) {
        var c = requireContext();
        var record = scan.getScanRecord();
        String name = label(scan.getApps(), pkg);
        var title = box(report, 0, true);
        var image = new ImageView(c);
        image.setImageDrawable(icon(c, pkg));
        int dim = dp(c, 54);
        title.addView(image, dim, dim);
        var head = new LinearLayout(c);
        head.setOrientation(LinearLayout.VERTICAL);
        head.setPadding(dp(c, 12), 0, 0, 0);
        title.addView(head);
        text(head, name, 22, true);
        text(
                head,
                status(record.getCompletionStatus()) + " · " + time(record.getTimestamp()),
                12,
                false);
        String meta = pkg;
        for (var app : scan.getApps())
            if (pkg.equals(app.getPackageName())) {
                meta += " · v" + app.getVersionCode();
                text(
                        head,
                        app.getCategory().equalsIgnoreCase("Unknown")
                                ? "Other apps"
                                : app.getCategory(),
                        12,
                        false);
            }
        var assessment =
                scan.getAssessments().stream()
                        .filter(a -> pkg.equals(a.getSourcePackage()))
                        .findFirst()
                        .orElse(null);
        if (scan.getGraphResult() != null
                && assessment != null
                && Exposure.VERSION.equals(assessment.getRulesVersion())) {
            var reportData = new Exposure(pkg, scan.getApps(), scan.getGraphResult());
            var counts = reportData.all;
            var card = box(report, R.drawable.cw_map, false);
            var line = box(card, 0, c.getResources().getConfiguration().fontScale < 1.4f);
            int size = dp(c, 100);
            var circle = new FrameLayout(c);
            var ring = new CircularProgressIndicator(c);
            ring.setIndicatorSize(size);
            ring.setIndicatorInset(0);
            ring.setTrackThickness(dp(c, 7));
            ring.setTrackColor(0xff245043);
            ring.setIndicatorColor(0xff43e7bf);
            ring.setIndeterminate(false);
            ring.setMax(1000);
            circle.addView(ring, size, size);
            var value = new TextView(c);
            value.setGravity(Gravity.CENTER);
            value.setTextSize(19);
            value.setTextColor(0xfff4faf8);
            value.setMaxLines(1);
            value.setText(Exposure.percent(counts.rate()));
            value.setAutoSizeTextTypeUniformWithConfiguration(
                    10, 21, 1, android.util.TypedValue.COMPLEX_UNIT_SP);
            value.setPadding(dp(c, 10), 0, dp(c, 10), 0);
            circle.addView(value, size, size);
            line.addView(circle, size, size);
            if (counts.rate() != null)
                ring.post(
                        () ->
                                ring.setProgressCompat(
                                        (int) Math.round(counts.rate() * 10),
                                        android.animation.ValueAnimator.areAnimatorsEnabled()));
            String sentence =
                    counts.resolved() == 0
                            ? "No visibility checks completed."
                            : name
                                    + " can discover "
                                    + counts.visible()
                                    + " of "
                                    + counts.resolved()
                                    + " other apps checked.";
            var body = text(line, sentence, 16, true);
            body.setPadding(dp(c, 12), 0, 0, 0);
            var metrics = box(card, 0, true);
            String[] labels = {"Visible", "Not visible", "Unverified"};
            int[] values = {counts.visible(), counts.hidden(), counts.unresolved()};
            for (int i = 0; i < 3; i++) {
                var b = new LinearLayout(c);
                b.setOrientation(LinearLayout.VERTICAL);
                b.setGravity(Gravity.CENTER);
                metrics.addView(b, new LinearLayout.LayoutParams(0, -2, 1));
                text(b, "" + values[i], 20, true)
                        .setTextColor(new int[] {0xff58e6c2, 0xffcbddd7, 0xffffcd84}[i]);
                text(b, labels[i], 11, false).setGravity(Gravity.CENTER);
            }
            if (counts.unresolved() > 0)
                text(card, "Only completed checks count toward this percentage.", 13, false);
            text(
                    card,
                    "Android limits which apps we can check. Finding an app on your phone doesn’t"
                        + " mean "
                            + name
                            + " can read its contents.",
                    13,
                    false);
            MaterialButton open = new MaterialButton(c);
            open.setText("See which apps  →");
            open.setAllCaps(false);
            open.setOnClickListener(v -> ((MainActivity) requireActivity()).showOutgoing());
            card.addView(open);
            if (!reportData.categories.isEmpty()) {
                text(report, "What types of apps?", 19, true);
                var groups = box(report, R.drawable.cw_panel, false);
                for (var entry : reportData.categories.entrySet()) {
                    var g = entry.getValue();
                    String category =
                            entry.getKey().equals("Unclassified") ? "Other apps" : entry.getKey();
                    var row = box(groups, 0, true);
                    text(row, category, 13, true)
                            .setLayoutParams(new LinearLayout.LayoutParams(0, -2, 1));
                    text(
                            row,
                            g.resolved() == 0
                                    ? "Couldn’t check"
                                    : g.visible()
                                            + " of "
                                            + g.resolved()
                                            + " · "
                                            + Exposure.percent(g.rate()),
                            12,
                            false);
                    if (g.rate() != null) {
                        var bar =
                                new ProgressBar(c, null, android.R.attr.progressBarStyleHorizontal);
                        bar.setMax(1000);
                        bar.setProgressTintList(
                                android.content.res.ColorStateList.valueOf(0xff48dfba));
                        groups.addView(bar, -1, dp(c, 6));
                        bar.setProgress((int) Math.round(g.rate() * 10), true);
                    }
                }
                if (reportData.inferred > 0)
                    text(groups, "Some app categories are estimates.", 12, false);
            }
        } else
            text(
                    report,
                    "This saved scan uses an earlier report format. Rescan for current visibility.",
                    14,
                    false);
        var toggle = text(report, "Technical details  ⌄", 14, true);
        toggle.setId(R.id.technical_toggle);
        toggle.setMinHeight(dp(c, 48));
        var extra =
                text(
                        report,
                        meta
                                + (assessment == null
                                        ? ""
                                        : "\n"
                                                + assessment.getEvidenceSummary()
                                                + "\n"
                                                + assessment.getCaveats()),
                        13,
                        false);
        extra.setId(R.id.tv_detail_meta);
        extra.setTextIsSelectable(true);
        extra.setVisibility(View.GONE);
        toggle.setOnClickListener(
                v -> {
                    boolean expand = extra.getVisibility() == View.GONE;
                    extra.setVisibility(expand ? View.VISIBLE : View.GONE);
                    toggle.setText(expand ? "Technical details  ⌃" : "Technical details  ⌄");
                });
        text(report, "What can " + name + " access?", 19, true);
        var permissions = new ArrayList<PermissionInfo>();
        for (var p : scan.getPermissions()) if (pkg.equals(p.getPackageName())) permissions.add(p);
        text(
                report,
                permissions.isEmpty()
                        ? "No permissions to show for this scan."
                        : "Tap a permission to see what it means. Android may limit access"
                              + " further.",
                13,
                false);
        adapter.submitData(permissions);
    }
}
