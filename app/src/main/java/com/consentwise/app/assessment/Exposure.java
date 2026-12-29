package com.consentwise.app.assessment;

import static com.consentwise.app.model.VisibilityStatus.*;

import com.consentwise.app.model.*;

import java.util.*;

/** One outgoing observation per inventory peer. Missing checks stay unresolved. */
public final class Exposure {
    public static final String VERSION = "visibility-2";

    public record Counts(int visible, int hidden, int unresolved) {
        public int resolved() {
            return visible + hidden;
        }

        public int total() {
            return resolved() + unresolved;
        }

        public Double rate() {
            return percent(visible, resolved());
        }

        public Double coverage() {
            return percent(resolved(), total());
        }

        public Double lower() {
            return percent(visible, total());
        }

        public Double upper() {
            return percent(visible + unresolved, total());
        }

        Counts add(VisibilityStatus s) {
            return new Counts(
                    visible + (s == VISIBLE ? 1 : 0),
                    hidden + (s == NOT_VISIBLE ? 1 : 0),
                    unresolved + (s != VISIBLE && s != NOT_VISIBLE ? 1 : 0));
        }

        private static Double percent(int x, int y) {
            return y == 0 ? null : 100.0 * x / y;
        }
    }

    private static final Counts EMPTY = new Counts(0, 0, 0);
    public final Counts all;
    public final Map<String, Counts> categories;
    public final int inferred;

    public Exposure(String source, List<AppInfo> apps, GraphResult graph) {
        Set<String> peers = new HashSet<>();
        Map<String, Counts> groups = new TreeMap<>();
        Counts total = EMPTY;
        int guesses = 0;
        for (AppInfo app : apps) {
            String pkg = app.getPackageName();
            if (source.equals(pkg) || !peers.add(pkg)) continue;
            var status = graph.getObservationStatuses().get(GraphResult.pairKey(source, pkg));
            total = total.add(status);
            String category = app.getCategory();
            if (category.startsWith(Classifier.PREFIX)) {
                category = category.substring(Classifier.PREFIX.length());
                guesses++;
            }
            if ("Unknown".equalsIgnoreCase(category)) category = "Unclassified";
            groups.put(category, groups.getOrDefault(category, EMPTY).add(status));
        }
        all = total;
        categories = Collections.unmodifiableMap(groups);
        inferred = guesses;
    }

    public Double lift(Counts c) {
        return all.visible() == 0 || c.resolved() == 0 ? null : c.rate() / all.rate();
    }

    public Double distance() {
        if (all.visible() == 0) return null;
        double sum = 0;
        for (Counts c : categories.values())
            sum +=
                    Math.abs(
                            c.visible() / (double) all.visible()
                                    - c.resolved() / (double) all.resolved());
        return sum / 2;
    }

    public static String percent(Double n) {
        if (n == null) return "—";
        if (n >= 99.95 && n < 100) return "<100%";
        if (n > 0 && n < 0.05) return "<0.1%";
        return String.format(Locale.US, "%.1f%%", n);
    }

    public String summary() {
        StringBuilder b = new StringBuilder();
        b.append(all.visible())
                .append(" visible · ")
                .append(all.hidden())
                .append(" not visible · ")
                .append(all.unresolved())
                .append(" unresolved\nCoverage ")
                .append(percent(all.coverage()))
                .append(" (")
                .append(all.resolved())
                .append("/")
                .append(all.total())
                .append(")");
        if (all.total() > 0) {
            // Round outwards so a displayed interval never excludes a feasible value.
            b.append("\nInventory bounds ");
            if (all.unresolved() == 0) b.append(percent(all.rate())).append(" (complete)");
            else
                b.append(
                        String.format(
                                Locale.US,
                                "%.1f%% – %.1f%%",
                                Math.floor(1000.0 * all.visible() / all.total()) / 10,
                                Math.ceil(1000.0 * (all.visible() + all.unresolved()) / all.total())
                                        / 10));
        }
        if (!categories.isEmpty()) {
            b.append("\n\nVisible / resolved · category rate · lift");
            for (var row : categories.entrySet()) {
                Counts c = row.getValue();
                Double l = lift(c);
                b.append("\n")
                        .append(row.getKey())
                        .append("  ")
                        .append(c.visible())
                        .append("/")
                        .append(c.resolved())
                        .append(" · ")
                        .append(percent(c.rate()))
                        .append(" · ")
                        .append(l == null ? "—" : String.format(Locale.US, "%.2f×", l));
            }
            b.append(
                            "\n"
                                + "Lift compares each rate with overall visibility. Small groups"
                                + " can vary widely.")
                    .append("\nEstimated categories: ")
                    .append(inferred)
                    .append(" · Distribution distance (TVD): ")
                    .append(distance() == null ? "—" : percent(100 * distance()));
        }
        return b.toString();
    }
}
