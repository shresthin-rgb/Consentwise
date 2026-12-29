package com.consentwise.app;

import static com.consentwise.app.model.VisibilityStatus.*;

import static org.junit.Assert.*;

import com.consentwise.app.assessment.*;
import com.consentwise.app.model.*;

import org.json.JSONObject;
import org.junit.Test;

import java.util.*;

public class ExposureTest {
    private AppInfo app(String id, String category) {
        return new AppInfo(id, id, 1, category, 1);
    }

    private VisibilityObservation edge(String a, String b, VisibilityStatus s) {
        return new VisibilityObservation("id", a, b, s, "test", "");
    }

    @Test
    public void graphWithRepeatedChecks() {
        var g =
                Rules.build(
                        List.of(
                                edge("a", "b", VISIBLE),
                                edge("b", "a", VISIBLE),
                                edge("a", "b", NOT_VISIBLE),
                                edge("a", "a", VISIBLE)));
        var b = app("b", "Unknown");
        var r = new Exposure("a", List.of(app("a", "Social"), b, b), g);
        assertEquals(0, g.getOutDegree("a"));
        assertEquals(1, g.getInDegree("a"));
        assertEquals(1, r.all.hidden());
        assertEquals(0, r.all.rate(), 0);
        assertNull(r.distance());
        assertNull(r.lift(r.all));
    }

    @Test
    public void unclassifiedHiddenReducesScore() {
        var g = Rules.build(List.of(edge("a", "b", VISIBLE), edge("a", "c", NOT_VISIBLE)));
        var r =
                new Exposure(
                        "a",
                        List.of(
                                app("b", "Estimated: Health"),
                                app("c", "Unknown"),
                                app("d", "Social")),
                        g);
        assertEquals(50, r.all.rate(), 0);
        assertEquals(2, r.lift(r.categories.get("Health")), 0);
        assertEquals(0, r.lift(r.categories.get("Unclassified")), 0);
        assertNull(r.lift(r.categories.get("Social")));
        assertEquals(.5, r.distance(), 0);
        assertEquals(1, r.inferred);
        assertTrue(r.summary().contains("33.3% – 66.7%"));
    }

    @Test
    public void checkEverySmallPartition() {
        for (int v = 0; v <= 12; v++)
            for (int h = 0; h <= 12; h++)
                for (int u = 0; u <= 12; u++) {
                    var a = new Exposure.Counts(v, h, u);
                    if (a.total() == 0) {
                        assertNull(a.lower());
                        assertNull(a.upper());
                        assertNull(a.coverage());
                        continue;
                    }
                    assertEquals(100.0 * (v + h) / a.total(), a.coverage(), 1e-9);
                    if (v + h == 0) assertNull(a.rate());
                    else assertEquals(100.0 * v / (v + h), a.rate(), 1e-9);
                    for (int j = 0; j <= u; j++) {
                        double possible = 100.0 * (v + j) / a.total();
                        assertTrue(a.lower() <= possible && possible <= a.upper());
                    }
                }
    }

    @Test
    public void example() {
        var a = new Exposure.Counts(60, 80, 10);
        assertEquals(42.857, a.rate(), .001);
        assertEquals(40, a.lower(), 0);
        assertEquals(46.667, a.upper(), .001);
        assertEquals(93.333, a.coverage(), .001);
        assertFalse(Exposure.percent(99.99).equals("100.0%"));
    }

    @Test
    public void similarityAndAbstention() throws Exception {
        var c = new Classifier(new java.io.FileInputStream("src/main/assets/profiles.json"));
        assertEquals(0.5, Classifier.jaccard(Set.of("a", "b"), Set.of("a")), 0);
        assertEquals(0, Classifier.jaccard(Set.of(), Set.of()), 0);
        var a = app("chat", "Unknown");
        assertEquals("Unknown", c.classify(a, Set.of(), Set.of()));
        assertEquals(
                "Unknown", c.classify(app("xyz", "Unknown"), Set.of("CAMERA"), Set.of("dial")));
        assertEquals("Social", c.classify(app("chat", "Social"), Set.of("CAMERA"), Set.of("dial")));
        assertEquals(
                "Unknown", c.classify(app("fitness", "Unknown"), Set.of("CAMERA"), Set.of("dial")));
        Set<String> p = new HashSet<>(), q = new HashSet<>();
        Classifier.readManifest(
                new JSONObject(
                        "{permissions:['android.permission.CAMERA','android.permission.RECORD_AUDIO'],intents:[{actions:['android.intent.action.DIAL'],data:[{scheme:'tel'}]}]}"),
                p,
                q);
        assertEquals("Estimated: Communication", c.classify(a, p, q));
    }

    @Test
    public void equalScoresAbstain() throws Exception {
        String json =
                "{minimum:0.1,margin:0.1,profiles:{A:['chat','CAMERA','dial'],B:['chat','CAMERA','dial']}}";
        var c =
                new Classifier(
                        new java.io.ByteArrayInputStream(
                                json.getBytes(java.nio.charset.StandardCharsets.UTF_8)));
        assertEquals(
                "Unknown", c.classify(app("chat", "Unknown"), Set.of("CAMERA"), Set.of("dial")));
    }

    @Test
    public void categoryChangesNeverMoveHeadline() {
        var graph =
                Rules.build(
                        List.of(
                                edge("a", "b", VISIBLE),
                                edge("a", "c", NOT_VISIBLE),
                                edge("d", "a", VISIBLE)));
        for (String category : List.of("Health", "Unknown", "Estimated: Finance")) {
            var r =
                    new Exposure(
                            "a",
                            List.of(app("b", "Social"), app("c", category), app("d", "Health")),
                            graph);
            assertEquals(50, r.all.rate(), 0);
            assertEquals(1, r.all.unresolved());
            assertEquals(2, r.all.resolved());
        }
    }

    @Test
    public void exactCategoryExample() {
        var peers = new ArrayList<AppInfo>();
        var checks = new ArrayList<VisibilityObservation>();
        for (int i = 0; i < 100; i++) {
            String id = "peer" + i;
            peers.add(app(id, i < 10 ? "Health" : "Unknown"));
            checks.add(edge("focus", id, i < 8 || (i >= 10 && i < 42) ? VISIBLE : NOT_VISIBLE));
        }
        var r = new Exposure("focus", peers, Rules.build(checks));
        assertEquals(40, r.all.rate(), 0);
        assertEquals(2, r.lift(r.categories.get("Health")), 0);
        assertEquals(0.10, r.distance(), 1e-8);
        assertEquals(90, r.categories.get("Unclassified").resolved());
    }
}
