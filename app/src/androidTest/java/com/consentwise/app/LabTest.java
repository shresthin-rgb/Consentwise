package com.consentwise.app;

import static org.junit.Assert.*;
import android.content.Intent;
import androidx.test.platform.app.InstrumentationRegistry;
import com.consentwise.app.assessment.Rules;
import com.consentwise.app.database.AppDatabase;
import com.consentwise.app.scanner.DeviceScanner;
import com.consentwise.app.ui.MainActivity;
import com.consentwise.app.updates.UpdateWorker;
import java.util.List;
import androidx.recyclerview.widget.RecyclerView;
import androidx.lifecycle.ViewModelProvider;
import com.consentwise.app.viewmodel.PrivacyViewModel;
import android.widget.TextView;
import org.junit.Test;

public class LabTest {
    private final android.app.Instrumentation inst = InstrumentationRegistry.getInstrumentation();
    private final android.content.Context c = inst.getTargetContext();
    private static final String BASE = "com.example.cwbaseline";
    private static final String TARGET = "com.example.cwtarget";

    private void report(String s) {
        android.os.Bundle b = new android.os.Bundle();
        b.putString("stream", "\n" + s + "\n");
        inst.sendStatus(0, b);
    }

    @Test public void inspect() throws Exception {
        var args = InstrumentationRegistry.getArguments();
        var db = AppDatabase.getInstance(c);
        var dao = db.manifests();
        var scanner = new DeviceScanner(c, x -> {});
        var apps = scanner.scanInstalledApps();
        report("Inventory=" + apps.size() + " Room=" + dao.names().size()
                + " scans=" + db.consentWiseDao().getAllScans().size());
        for (String suffix : List.of("source","intent","provider","target","baseline")) {
            String pkg = "com.example.cw" + suffix;
            var r = dao.get(pkg);
            assertNotNull(pkg, r);
            report("LAB " + r.checked + " " + r.body);
            assertEquals("Complete", r.status);
        }
        int count = 0;
        for (var event : dao.changes()) if (BASE.equals(event.pkg)) {
            report("Event " + event.id + " " + event.occurred + " " + event.details);
            // Initial discoveries are not version transitions.
            if (event.details.startsWith("Build ")) count++;
        }
        var base = dao.get(BASE);
        if (args.containsKey("version")) {
            int v = Integer.parseInt(args.getString("version"));
            assertEquals(v, base.version);
            assertEquals(v - 1, count);
            if (v > 1) {
                var latest = db.consentWiseDao().getAllScans().get(0);
                assertTrue(latest.scope.endsWith(" / " + BASE));
                assertEquals(String.valueOf(v), latest.comparedVersion);
                report("Saved baseline build " + latest.comparedVersion + " " + latest.completionStatus);
            }
        }
        var src = apps.stream().filter(a -> BASE.equals(a.getPackageName())).findFirst().orElseThrow();
        var rows = scanner.verifyVisibility("qa", BASE, apps);
        var graph = Rules.build(rows);
        int total = 0, seen = 0;
        for (var a : apps) {
            if (BASE.equals(a.getPackageName())) continue;
            boolean visible = c.getPackageManager().canPackageQuery(BASE, a.getPackageName());
            assertEquals(visible, graph.getOutgoingFor(BASE).contains(a.getPackageName()));
            assertEquals(visible, graph.getIncomingFor(a.getPackageName()).contains(BASE));
            total++;
            if (visible) seen++;
        }
        var score = Rules.assess(src, apps, graph, "qa");
        report("Target=" + graph.getOutgoingFor(BASE).contains(TARGET)
                + " visible=" + seen + "/" + total + " score=" + score.getScore());
        if (total > 0) assertEquals(100.0 * seen / total, score.getScore(), 0.00001);
        else assertNull(score.getScore());
        if (base.version % 2 == 0) {
            var camera = scanner.scanPermissions(List.of(src)).stream()
                    .filter(p -> p.getName().equals("android.permission.CAMERA")).findFirst().orElseThrow();
            report("CAMERA requested=" + camera.isRequested() + " grant=" + camera.getGrantStatus());
            assertTrue(camera.isRequested());
            assertEquals(args.getString("grant", "DENIED"), camera.getGrantStatus());
        }
        boolean foundAlert = false;
        for (var n : c.getSystemService(android.app.NotificationManager.class).getActiveNotifications()) {
            if (n.getId() != 50) continue;
            foundAlert = true;
            var notification = n.getNotification();
            assertEquals(android.app.Notification.VISIBILITY_PRIVATE, notification.visibility);
            assertEquals("App declarations changed", notification.extras.getString("android.title"));
            report("Private alert 50 at " + n.getPostTime());
            if (args.containsKey("openAlert")) {
                if ("warm".equals(args.getString("openAlert"))) launch();
                notification.contentIntent.send();
                await(() -> {
                    var root = inst.getUiAutomation().getRootInActiveWindow();
                    return root != null && c.getPackageName().equals(root.getPackageName())
                            && !root.findAccessibilityNodeInfosByText("Recent changes").isEmpty();
                });
                report("Opened updates " + args.getString("openAlert"));
            }
        }
        if (args.containsKey("openAlert")) assertTrue("Missing private alert", foundAlert);
        if (args.containsKey("alerts")) {
            assertTrue(c.getSharedPreferences("monitor",0).edit()
                    .putBoolean("alerts", Boolean.parseBoolean(args.getString("alerts"))).commit());
        }
        if (args.containsKey("worker")) {
            UpdateWorker.schedule(c, Boolean.parseBoolean(args.getString("worker")));
            report("Worker " + androidx.work.WorkManager.getInstance(c)
                    .getWorkInfosForUniqueWork("manifest-sync").get());
        }
    }

    private void await(java.util.function.BooleanSupplier ready) throws Exception {
        for (int i = 0; i < 600; i++) {
            inst.waitForIdleSync();
            if (ready.getAsBoolean()) return;
            Thread.sleep(100);
        }
        fail("Timed out waiting for UI");
    }

    private MainActivity launch() {
        var a = (MainActivity) inst.startActivitySync(new Intent(c,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        inst.runOnMainSync(() -> a.getWindow().addFlags(
                android.view.WindowManager.LayoutParams.FLAG_KEEP_SCREEN_ON));
        return a;
    }

    @Test public void dashboardSnapshot() throws Exception {
        var a = launch();
        try {
            var model = new java.util.concurrent.atomic.AtomicReference<PrivacyViewModel>();
            inst.runOnMainSync(() -> model.set(new ViewModelProvider(a).get(PrivacyViewModel.class)));
            var vm = model.get();
            await(() -> vm.getUiState().getValue() == PrivacyViewModel.UiState.READY);
            inst.runOnMainSync(() -> {
                var search = (TextView) a.findViewById(R.id.search);
                var list = (RecyclerView) a.findViewById(R.id.rv_apps);
                search.setText("no.such.cw.fixture");
                assertEquals(0, list.getAdapter().getItemCount());
                search.setText(BASE);
                assertEquals(1, list.getAdapter().getItemCount());
            });
            Thread.sleep(450);
            inst.runOnMainSync(() -> {
                var list = (RecyclerView) a.findViewById(R.id.rv_apps);
                var row = list.findViewHolderForAdapterPosition(0).itemView;
                String name = vm.inventory.getValue().stream().filter(x -> BASE.equals(x.getPackageName())).findFirst().orElseThrow().getLabel();
                assertEquals(name, ((TextView) row.findViewById(R.id.tv_app_label)).getText().toString());
                assertTrue(row.performClick());
            });
            await(() -> vm.getUiState().getValue() == PrivacyViewModel.UiState.READY);
            assertEquals(BASE, vm.getSelectedPackage().getValue());
            int pairs = vm.getCurrentScan().getValue().getObservations().size();
            assertTrue(pairs > 0);
            inst.runOnMainSync(() -> {
                assertFalse(a.findViewById(R.id.tv_detail_meta).isShown());
                a.findViewById(R.id.technical_toggle).performClick();
                assertTrue(a.findViewById(R.id.tv_detail_meta).isShown());
                assertTrue(((TextView) a.findViewById(R.id.tv_detail_meta)).getText().toString().contains(BASE));
                a.navigateToTab(R.id.nav_graph);
                a.getSupportFragmentManager().executePendingTransactions();
                var edges = (RecyclerView) a.findViewById(R.id.rv_edges);
                for (int button : new int[]{R.id.btn_filter_outgoing, R.id.btn_filter_incoming, R.id.btn_filter_all}) {
                    a.findViewById(button).performClick();
                    assertEquals(button == R.id.btn_filter_all ? pairs : pairs / 2, edges.getAdapter().getItemCount());
                }
                a.navigateToTab(R.id.nav_history);
                a.getSupportFragmentManager().executePendingTransactions();
                String name = vm.getCurrentScan().getValue().getApps().stream()
                        .filter(x -> BASE.equals(x.getPackageName())).findFirst().orElseThrow().getLabel();
                assertTrue(((TextView) a.findViewById(R.id.tv_history_summary)).getText().toString().contains(name));
            });
            report("Dashboard search, details, graph filters and history OK, pairs=" + pairs);
        } finally {
            inst.runOnMainSync(a::finish);
        }
    }

    @Test public void recreateDuringRefresh() throws Exception {
        try (var scenario = androidx.test.core.app.ActivityScenario.launch(MainActivity.class)) {
            var model = new java.util.concurrent.atomic.AtomicReference<PrivacyViewModel>();
            scenario.onActivity(a -> {
                model.set(new ViewModelProvider(a).get(PrivacyViewModel.class));
                ((TextView) a.findViewById(R.id.search)).setText(BASE);
                model.get().cancel();
            });
            scenario.recreate();
            await(() -> model.get().getUiState().getValue() == PrivacyViewModel.UiState.READY);
            scenario.onActivity(a -> {
                assertSame(model.get(), new ViewModelProvider(a).get(PrivacyViewModel.class));
                assertEquals(BASE, ((TextView) a.findViewById(R.id.search)).getText().toString());
                a.findViewById(R.id.btn_run_scan).performClick();
            });
            await(() -> model.get().getUiState().getValue() == PrivacyViewModel.UiState.READY);
            scenario.onActivity(a -> assertEquals(1,
                    ((RecyclerView) a.findViewById(R.id.rv_apps)).getAdapter().getItemCount()));
        }
    }

    private android.view.accessibility.AccessibilityNodeInfo find(String label) {
        var root = inst.getUiAutomation().getRootInActiveWindow();
        if (root == null || !c.getPackageName().equals(root.getPackageName())) return null;
        for (var node : root.findAccessibilityNodeInfosByText(label)) {
            if (node.getText() != null && node.getText().toString().toLowerCase(java.util.Locale.ROOT).contains(label.toLowerCase(java.util.Locale.ROOT))) return node;
        }
        return null;
    }

    private void clickLabel(String label) throws Exception {
        await(() -> find(label) != null);
        var node = find(label);
        while (node != null && !node.isClickable()) node = node.getParent();
        assertNotNull(label, node);
        assertTrue(node.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_CLICK));
    }

    @Test public void reportFingerprint() throws Exception {
        var expected = InstrumentationRegistry.getArguments().getString("apkHash");
        org.junit.Assume.assumeTrue(expected != null && expected.matches("[0-9a-f]{64}"));
        var a = launch();
        try {
            inst.runOnMainSync(() -> a.findViewById(R.id.reports).performClick());
            clickLabel("Installed apps");
            await(() -> findList(inst.getUiAutomation().getRootInActiveWindow()) != null);
            for (int i = 0; i < 80 && find(BASE) == null; i++) {
                var root = inst.getUiAutomation().getRootInActiveWindow();
                assertEquals(c.getPackageName(), root.getPackageName());
                var list = findList(root);
                assertNotNull(list);
                assertTrue(list.performAction(android.view.accessibility.AccessibilityNodeInfo.ACTION_SCROLL_FORWARD));
                Thread.sleep(400);
            }
            clickLabel(BASE);
            await(() -> find("Combined manifest SHA-256") != null);
            clickLabel("APK fingerprints");
            await(() -> find(expected) != null);
            report("Displayed APK fingerprint matched " + expected);
            clickLabel("Close");
        } finally {
            inst.runOnMainSync(a::finish);
        }
    }

    private android.view.accessibility.AccessibilityNodeInfo findList(
            android.view.accessibility.AccessibilityNodeInfo node) {
        if (node == null || !c.getPackageName().equals(node.getPackageName())) return null;
        if (node.isScrollable() && node.getClassName().toString().endsWith("ListView")) return node;
        for (int i = 0; i < node.getChildCount(); i++) {
            var list = findList(node.getChild(i));
            if (list != null) return list;
        }
        return null;
    }

    @Test public void deniedNotification() {
        org.junit.Assume.assumeTrue("true".equals(
                InstrumentationRegistry.getArguments().getString("testDenial")));
        assertEquals(android.content.pm.PackageManager.PERMISSION_DENIED,
                c.checkSelfPermission(android.Manifest.permission.POST_NOTIFICATIONS));
        var prefs = c.getSharedPreferences("monitor", 0);
        assertFalse(prefs.getBoolean("alerts", false));
        try {
            assertTrue(prefs.edit().putBoolean("alerts", true).commit());
            // Android may retain the notification posted before permission was revoked.
            var manager = c.getSystemService(android.app.NotificationManager.class);
            long previous = -1;
            for (var n : manager.getActiveNotifications())
                if (n.getId() == 50) previous = n.getPostTime();
            com.consentwise.app.updates.PrivacyAlerts.send(c);
            android.os.SystemClock.sleep(500);
            for (var n : c.getSystemService(android.app.NotificationManager.class).getActiveNotifications())
                if (n.getId() == 50) assertEquals(previous, n.getPostTime());
        } finally {
            assertTrue(prefs.edit().putBoolean("alerts", false).commit());
        }
    }

    @Test public void navigation() {
        var a = (MainActivity) inst.startActivitySync(new Intent(c,MainActivity.class)
                .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK));
        try {
            for (int id : new int[]{R.id.nav_details,R.id.nav_graph,R.id.nav_history,R.id.nav_dashboard}) {
                inst.runOnMainSync(() -> {
                    a.navigateToTab(id);
                    a.getSupportFragmentManager().executePendingTransactions();
                });
                inst.waitForIdleSync();
                inst.runOnMainSync(() -> {
                    var f = a.getSupportFragmentManager().findFragmentById(R.id.fragment_container);
                    assertTrue(f.isVisible());
                    String expected = id == R.id.nav_details ? "AppDetailsFragment"
                            : id == R.id.nav_graph ? "GraphFragment"
                            : id == R.id.nav_history ? "HistoryFragment" : "DashboardFragment";
                    assertEquals(expected, f.getClass().getSimpleName());
                    report("UI " + f.getClass().getSimpleName());
                });
            }
        } finally {
            inst.runOnMainSync(a::finish);
        }
    }
}
