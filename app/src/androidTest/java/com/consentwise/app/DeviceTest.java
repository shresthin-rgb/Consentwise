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
    public void upgradePreservesHistory() {
        String name = "fixture-" + UUID.randomUUID() + ".db";
        try {
            // Frozen six-table v1 fixture, independent of the production database.
            try (var legacy = c.openOrCreateDatabase(name, 0, null)) {
                legacy.execSQL("CREATE TABLE `scans` (`scanId` TEXT NOT NULL, `timestamp` INTEGER NOT NULL, `androidApi` INTEGER NOT NULL, `scope` TEXT, `comparedVersion` TEXT, `completionStatus` TEXT, `resolvedPairs` INTEGER NOT NULL, `eligiblePairs` INTEGER NOT NULL, `syntheticDemo` INTEGER NOT NULL, PRIMARY KEY(`scanId`))");
                legacy.execSQL("CREATE TABLE `applications` (`scanId` TEXT NOT NULL, `packageName` TEXT NOT NULL, `label` TEXT, `versionCode` INTEGER NOT NULL, `category` TEXT, `lastUpdateTime` INTEGER NOT NULL, PRIMARY KEY(`scanId`, `packageName`))");
                legacy.execSQL("CREATE TABLE `permissions` (`scanId` TEXT NOT NULL, `packageName` TEXT NOT NULL, `permissionName` TEXT NOT NULL, `requested` INTEGER NOT NULL, `grantStatus` TEXT, `necessityLabel` TEXT, PRIMARY KEY(`scanId`, `packageName`, `permissionName`))");
                legacy.execSQL("CREATE TABLE `visibility_checks` (`scanId` TEXT NOT NULL, `sourcePackage` TEXT NOT NULL, `targetPackage` TEXT NOT NULL, `status` TEXT, `method` TEXT, `reason` TEXT, PRIMARY KEY(`scanId`, `sourcePackage`, `targetPackage`))");
                legacy.execSQL("CREATE TABLE `evidence` (`evidenceId` TEXT NOT NULL, `scanId` TEXT, `sourcePackage` TEXT, `targetPackage` TEXT, `versionCode` INTEGER NOT NULL, `mechanism` TEXT, `targetCapability` TEXT, `evidenceSource` TEXT, `hash` TEXT, PRIMARY KEY(`evidenceId`))");
                legacy.execSQL("CREATE TABLE `assessments` (`scanId` TEXT NOT NULL, `sourcePackage` TEXT NOT NULL, `score` REAL, `coveragePercent` REAL NOT NULL, `resolvedCount` INTEGER NOT NULL, `eligibleCount` INTEGER NOT NULL, `sensitivityWeight` INTEGER NOT NULL, `evidenceSummary` TEXT, `caveats` TEXT, `rulesVersion` TEXT, PRIMARY KEY(`scanId`, `sourcePackage`))");
                legacy.execSQL("INSERT INTO scans VALUES ('old',1,33,'fixture','1','COMPLETE',1,1,1)");
                legacy.execSQL("INSERT INTO applications VALUES ('old','a','A',1,'Unknown',0)");
                legacy.setVersion(1);
            }
            var db = Room.databaseBuilder(c, AppDatabase.class, name)
                    .addMigrations(AppDatabase.UPGRADE).build();
            try {
                assertEquals("old", db.consentWiseDao().getAllScans().get(0).scanId);
                try (var rows = db.query("SELECT label FROM applications WHERE scanId='old'", null)) {
                    assertTrue(rows.moveToFirst());
                    assertEquals("A", rows.getString(0));
                }
                assertTrue(db.manifests().names().isEmpty());
                assertTrue(db.manifests().changes().isEmpty());
                assertEquals(2, db.getOpenHelper().getReadableDatabase().getVersion());
            } finally {
                db.close();
            }
        } finally {
            c.deleteDatabase(name);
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
            var graph = com.consentwise.app.assessment.Rules.build(rows);
            boolean visible = observation.getStatus() == VisibilityStatus.VISIBLE;
            assertEquals(visible, graph.getOutgoingFor(p).contains(t));
            assertEquals(visible, graph.getIncomingFor(t).contains(p));
            var status = new android.os.Bundle();
            status.putString("stream", "\nLAB EDGE " + suffix + " " + observation.getStatus() + "\n");
            InstrumentationRegistry.getInstrumentation().sendStatus(0, status);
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
