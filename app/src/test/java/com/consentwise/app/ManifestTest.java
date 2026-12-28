package com.consentwise.app;

import static org.junit.Assert.*;

import com.consentwise.app.database.ManifestRow;
import com.consentwise.app.manifest.*;

import org.json.*;
import org.junit.Test;

import java.io.*;
import java.util.*;
import java.util.zip.*;

public class ManifestTest {
    byte[] sample(String id) throws Exception {
        try (var input = getClass().getResourceAsStream("/" + id + ".axml")) {
            return input.readAllBytes();
        }
    }

    JSONObject decode(String id, String suffix) throws Exception {
        return BinaryManifest.parse(sample(id), "com.example.cw" + suffix);
    }

    @Test
    public void direct() throws Exception {
        assertEquals(
                "com.example.cwtarget",
                decode("explicitName", "source").getJSONArray("packages").getString(0));
    }

    @Test
    public void provider() throws Exception {
        assertEquals(
                "com.example.cwtarget.empty",
                decode("authority", "provider").getJSONArray("providers").getString(0));
    }

    @Test
    public void intent() throws Exception {
        assertEquals(
                "com.example.lab.TEST",
                decode("implicit", "intent")
                        .getJSONArray("intents")
                        .getJSONObject(0)
                        .getJSONArray("actions")
                        .getString(0));
    }

    @Test
    public void skipsLauncherFilter() throws Exception {
        assertEquals(0, decode("baseline", "baseline").getJSONArray("intents").length());
    }

    @Test
    public void wrongPackage() {
        assertThrows(IOException.class, () -> decode("baseline", "other"));
    }

    @Test
    public void truncated() {
        assertThrows(
                IOException.class,
                () ->
                        BinaryManifest.parse(
                                Arrays.copyOf(sample("baseline"), 100), "com.example.cwbaseline"));
    }

    @Test
    public void partialSplit() throws Exception {
        File f = File.createTempFile("controlled", ".zip");
        try {
            try (var out = new ZipOutputStream(new FileOutputStream(f))) {
                out.putNextEntry(new ZipEntry("AndroidManifest.xml"));
                out.write(sample("baseline"));
                out.closeEntry();
            }
            var data =
                    BinaryManifest.extract(
                            "com.example.cwbaseline", 1, List.of(f, new File(f + ".missing")));
            assertEquals(1, data.getInt("missing"));
            assertEquals(64, data.getString("sha256").length());
        } finally {
            f.delete();
        }
    }

    @Test
    public void additionsAndRemovals() throws Exception {
        var a = decode("baseline", "baseline");
        var b = decode("explicitName", "source");
        b.getJSONArray("permissions").put("android.permission.CAMERA");
        assertTrue(
                ManifestDiff.compare(a, b).contains("+ permissions · android.permission.CAMERA"));
        assertTrue(ManifestDiff.compare(b, a).contains("− packages · com.example.cwtarget"));
    }

    @Test
    public void orderIndependent() throws Exception {
        var a = decode("baseline", "baseline");
        var b = decode("baseline", "baseline");
        a.getJSONArray("packages").put("a").put("b");
        b.getJSONArray("packages").put("b").put("a");
        assertEquals("", ManifestDiff.compare(a, b));
    }

    @Test
    public void cacheGate() {
        var row = new ManifestRow();
        row.version = 7;
        row.updated = 100;
        assertFalse(row.current(7, 100));
        row.body = "{}";
        assertTrue(row.current(7, 100));
        assertFalse(row.current(8, 100));
        assertFalse(row.current(7, 101));
    }
}
