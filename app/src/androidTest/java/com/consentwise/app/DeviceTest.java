package com.consentwise.app;

import static org.junit.Assert.*;

import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;

import com.consentwise.app.database.*;
import com.consentwise.app.evidence.Intelligence;
import com.consentwise.app.model.*;
import com.consentwise.app.scanner.DeviceScanner;

import org.junit.Test;

import java.util.*;

public class DeviceTest {
    android.content.Context c = InstrumentationRegistry.getInstrumentation().getTargetContext();

    @Test
    public void roomTransaction() {
        var db = Room.inMemoryDatabaseBuilder(c, AppDatabase.class).build();
        try {
            var dao = db.consentWiseDao();
            dao.insertFullScan(
                    new ScanEntity("id", 1, 33, "test", "1", "PARTIAL", 0, 1, true),
                    List.of(new ApplicationEntity("id", "a", "A", 1, "Unknown", 0)),
                    List.of(),
                    List.of(
                            new VisibilityCheckEntity(
                                    "id", "a", "b", "UNKNOWN", "fixture", "test")),
                    List.of(),
                    List.of());
            assertEquals(1, dao.getAllScans().size());
            assertEquals(1, dao.getIncomingChecks("id", "b").size());
            dao.deleteScan("id");
            assertTrue(dao.getAllScans().isEmpty());
            assertTrue(dao.getOutgoingChecks("id", "a").isEmpty());
        } finally {
            db.close();
        }
    }

    @Test
    public void controlledVisibility() {
        var s = new DeviceScanner(c, x -> {});
        var apps = s.scanInstalledApps();
        new com.consentwise.app.manifest.ManifestIndex(c).sync(() -> false, x -> {}, null);
        var engine = new Intelligence(c, s);
        String t = "com.example.cwtarget";
        for (String suffix : List.of("source", "intent", "provider", "baseline")) {
            String p = "com.example.cw" + suffix;
            assertTrue(
                    "Install lab " + suffix,
                    apps.stream().anyMatch(a -> p.equals(a.getPackageName())));
            var rows = s.verifyVisibility("test", p, apps);
            assertEquals(2 * (apps.size() - 1), rows.size());
            var observation =
                    rows.stream()
                            .filter(r -> r.getTargetPackage().equals(t))
                            .findFirst()
                            .orElseThrow();
            if (!suffix.equals("baseline")) {
                assertEquals(VisibilityStatus.VISIBLE, observation.getStatus());
                assertTrue(
                        engine.loadManifestEvidence(apps).stream()
                                .anyMatch(
                                        e ->
                                                p.equals(e.getSourcePackage())
                                                        && t.equals(e.getTargetPackage())));
            }
        }
        s.cancelled = true;
        assertTrue(
                s.verifyVisibility("test", t, apps).stream()
                        .allMatch(r -> r.getStatus() == VisibilityStatus.NOT_CHECKED));
    }
}
