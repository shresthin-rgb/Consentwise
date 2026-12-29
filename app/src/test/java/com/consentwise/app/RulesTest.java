package com.consentwise.app;

import static com.consentwise.app.model.VisibilityStatus.*;

import static org.junit.Assert.*;

import com.consentwise.app.assessment.Rules;
import com.consentwise.app.model.*;
import com.consentwise.app.repository.HistoryComparator;

import org.junit.Test;

import java.util.*;

public class RulesTest {
    private AppInfo app(String n, String c) {
        return new AppInfo(n, n, 1, c, 10);
    }

    private VisibilityObservation edge(String a, String b, VisibilityStatus s) {
        return new VisibilityObservation("id", a, b, s, "fixture", "");
    }

    private final AppInfo a = app("a", "Unknown");
    private final List<AppInfo> apps =
            List.of(
                    a,
                    app("b", "Finance"),
                    app("c", "Health"),
                    app("d", "Social"),
                    app("e", "Communication"),
                    app("f", "Shopping"));

    private AssessmentResult score(VisibilityStatus last) {
        return Rules.assess(
                a,
                apps,
                Rules.build(
                        List.of(
                                edge("a", "b", VISIBLE),
                                edge("a", "c", VISIBLE),
                                edge("a", "d", VISIBLE),
                                edge("a", "e", VISIBLE),
                                edge("a", "f", last))),
                "");
    }

    @Test
    public void versionGate() {
        assertTrue(Rules.matches(a, "a", 1));
        assertFalse(Rules.matches(a, "a", 2));
        assertFalse(Rules.matches(a, "b", 1));
    }

    @Test
    public void reference() {
        assertEquals(80.0, score(NOT_VISIBLE).getScore(), .005);
    }

    @Test
    public void monotonic() {
        assertTrue(score(VISIBLE).getScore() > score(NOT_VISIBLE).getScore());
    }

    @Test
    public void incomplete() {
        for (var s : List.of(UNKNOWN, NOT_CHECKED)) {
            assertEquals(80, score(s).getCoveragePercent(), 0);
            assertEquals(100, score(s).getScore(), 0);
        }
    }

    @Test
    public void empty() {
        var result = Rules.assess(a, List.of(a), Rules.build(List.of()), "");
        assertNull(result.getScore());
        assertEquals(0, result.getEligibleCount());
    }

    @Test
    public void unknownIncluded() {
        assertEquals(
                100.0,
                Rules.assess(
                                a,
                                List.of(a, app("b", "Unknown")),
                                Rules.build(List.of(edge("a", "b", VISIBLE))),
                                "")
                        .getScore(),
                0);
    }

    @Test
    public void direction() {
        var ab = edge("a", "b", VISIBLE);
        var graph =
                Rules.build(
                        List.of(
                                ab,
                                ab,
                                edge("b", "a", NOT_VISIBLE),
                                edge("a", "a", VISIBLE),
                                edge("a", "c", UNKNOWN),
                                edge("d", "a", NOT_CHECKED)));
        assertEquals(Set.of("b"), graph.getOutgoingFor("a"));
        assertEquals(Set.of("a"), graph.getIncomingFor("b"));
        assertEquals(0, graph.getInDegree("a"));
        assertEquals(4, graph.getObservationStatuses().size());
    }

    @Test
    public void permission() {
        assertTrue(
                Rules.necessity("Calculator", "android.permission.RECORD_AUDIO")
                        .startsWith("Potentially"));
        assertTrue(
                Rules.necessity("Navigation", "android.permission.ACCESS_FINE_LOCATION")
                        .startsWith("Expected"));
    }

    private ScanResult scan(String scope, VisibilityStatus s) {
        return new ScanResult(
                new ScanRecord("id", 12, 33, scope, "1", "PARTIAL", 0, 1, false),
                apps,
                null,
                List.of(edge("a", "b", s)),
                null,
                null,
                null);
    }

    @Test
    public void scope() {
        assertTrue(HistoryComparator.compare(scan("x", VISIBLE), scan("y", NOT_VISIBLE)).isEmpty());
    }

    @Test
    public void cancelled() {
        assertEquals(
                HistoryComparator.ChangeType.NEWLY_RESOLVED,
                HistoryComparator.compare(scan("x", NOT_CHECKED), scan("x", VISIBLE))
                        .get(0)
                        .getChangeType());
    }
}
