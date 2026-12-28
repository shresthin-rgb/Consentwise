package com.consentwise.app.manifest;

import static org.junit.Assert.*;

import androidx.room.Room;
import androidx.test.platform.app.InstrumentationRegistry;
import com.consentwise.app.database.AppDatabase;
import java.util.List;
import java.util.UUID;
import org.junit.Test;

public class InterruptedIndexTest {
    @Test public void resumeDoesNotInventInstallEvents() throws Exception {
        var c = InstrumentationRegistry.getInstrumentation().getTargetContext();
        var pm = c.getPackageManager();
        var first = pm.getPackageInfo("com.example.cwsource", 0);
        var second = pm.getPackageInfo("com.example.cwtarget", 0);
        var third = pm.getPackageInfo("com.example.cwbaseline", 0);
        String key = "fixture-" + UUID.randomUUID();
        var state = c.getSharedPreferences(key, 0);
        var db = Room.inMemoryDatabaseBuilder(c, AppDatabase.class).build();
        try {
            var pair = List.of(first, second);
            new ManifestIndex(c, db, state).reconcile(pair,
                    () -> !db.manifests().names().isEmpty(), x -> {}, null);
            assertEquals(1, db.manifests().names().size());
            long checked = db.manifests().get(first.packageName).checked;
            var restarted = new ManifestIndex(c, db, state);
            restarted.reconcile(pair, () -> false, x -> {}, null);
            assertEquals(2, db.manifests().names().size());
            assertEquals(checked, db.manifests().get(first.packageName).checked);
            assertTrue("False discovery on resume", db.manifests().changes().isEmpty());
            restarted.reconcile(List.of(first, second, third), () -> false, x -> {}, null);
            assertEquals(1, db.manifests().changes().size());
            assertEquals(third.packageName, db.manifests().changes().get(0).pkg);
        } finally {
            db.close();
            c.deleteSharedPreferences(key);
        }
    }
}
