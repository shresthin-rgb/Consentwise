package com.consentwise.app.repository;

import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.ScanResult;
import com.consentwise.app.model.VisibilityObservation;
import com.consentwise.app.model.VisibilityStatus;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Compares two ScanResults across comparable package pairs. Clearly distinguishes newly resolved
 * pairs (UNKNOWN -> VISIBLE) from genuinely new relationships (NOT_VISIBLE -> VISIBLE).
 */
public class HistoryComparator {

    public enum ChangeType {
        REMOVED_VISIBILITY, // VISIBLE -> NOT_VISIBLE
        NEWLY_VISIBLE, // NOT_VISIBLE -> VISIBLE
        NEWLY_RESOLVED, // UNKNOWN/NOT_CHECKED -> VISIBLE or NOT_VISIBLE
        BECAME_UNKNOWN, // VISIBLE/NOT_VISIBLE -> UNKNOWN
        PERMISSION_CHANGED,
        VERSION_CHANGED // Same package, different versionCode
    }

    public static class HistoryChange {
        private final String sourcePackage;
        private final String targetPackage;
        private final ChangeType changeType;
        private final String detail;

        public HistoryChange(
                String sourcePackage, String targetPackage, ChangeType changeType, String detail) {
            this.sourcePackage = sourcePackage;
            this.targetPackage = targetPackage;
            this.changeType = changeType;
            this.detail = detail;
        }

        public String getSourcePackage() {
            return sourcePackage;
        }

        public String getTargetPackage() {
            return targetPackage;
        }

        public ChangeType getChangeType() {
            return changeType;
        }

        public String getDetail() {
            return detail;
        }
    }

    public static List<HistoryChange> compare(ScanResult previous, ScanResult current) {
        List<HistoryChange> changes = new ArrayList<>();
        if (previous == null || current == null) {
            return changes;
        }

        if (!previous.getScanRecord().getScope().equals(current.getScanRecord().getScope())
                || previous.getScanRecord().getAndroidApi()
                        != current.getScanRecord().getAndroidApi()) return changes;
        Map<String, VisibilityStatus> prevMap = new HashMap<>();
        for (VisibilityObservation obs : previous.getObservations()) {
            prevMap.put(key(obs.getSourcePackage(), obs.getTargetPackage()), obs.getStatus());
        }

        for (VisibilityObservation curr : current.getObservations()) {
            String k = key(curr.getSourcePackage(), curr.getTargetPackage());
            VisibilityStatus oldStatus = prevMap.get(k);
            VisibilityStatus newStatus = curr.getStatus();
            if (oldStatus == null || oldStatus == newStatus) {
                continue;
            }

            if (oldStatus == VisibilityStatus.VISIBLE
                    && newStatus == VisibilityStatus.NOT_VISIBLE) {
                changes.add(
                        new HistoryChange(
                                curr.getSourcePackage(),
                                curr.getTargetPackage(),
                                ChangeType.REMOVED_VISIBILITY,
                                "VISIBLE -> NOT_VISIBLE (removed visibility)"));
            } else if (oldStatus == VisibilityStatus.NOT_VISIBLE
                    && newStatus == VisibilityStatus.VISIBLE) {
                changes.add(
                        new HistoryChange(
                                curr.getSourcePackage(),
                                curr.getTargetPackage(),
                                ChangeType.NEWLY_VISIBLE,
                                "NOT_VISIBLE -> VISIBLE (newly visible)"));
            } else if ((oldStatus == VisibilityStatus.UNKNOWN
                            || oldStatus == VisibilityStatus.NOT_CHECKED)
                    && (newStatus == VisibilityStatus.VISIBLE
                            || newStatus == VisibilityStatus.NOT_VISIBLE)) {
                changes.add(
                        new HistoryChange(
                                curr.getSourcePackage(),
                                curr.getTargetPackage(),
                                ChangeType.NEWLY_RESOLVED,
                                oldStatus.name()
                                        + " -> "
                                        + newStatus.name()
                                        + " (newly resolved, not a new relationship)"));
            } else if (newStatus == VisibilityStatus.UNKNOWN) {
                changes.add(
                        new HistoryChange(
                                curr.getSourcePackage(),
                                curr.getTargetPackage(),
                                ChangeType.BECAME_UNKNOWN,
                                oldStatus.name() + " -> UNKNOWN (observation inconclusive)"));
            }
        }

        Map<String, Long> prevVersions = new HashMap<>();
        for (AppInfo app : previous.getApps()) {
            prevVersions.put(app.getPackageName(), app.getVersionCode());
        }
        for (AppInfo app : current.getApps()) {
            Long oldVer = prevVersions.get(app.getPackageName());
            if (oldVer != null && oldVer != app.getVersionCode()) {
                changes.add(
                        new HistoryChange(
                                app.getPackageName(),
                                "",
                                ChangeType.VERSION_CHANGED,
                                "Version changed: "
                                        + oldVer
                                        + " -> "
                                        + app.getVersionCode()
                                        + " (no causation assumed)"));
            }
        }

        String selected = current.getScanRecord().getScope().replaceFirst("^.* / ", "");
        Map<String, String> before = new HashMap<>();
        if (!"CANCELLED".equals(previous.getScanRecord().getCompletionStatus())
                && !"CANCELLED".equals(current.getScanRecord().getCompletionStatus())) {
            for (var row : previous.getPermissions())
                if (row.getPackageName().equals(selected))
                    before.put(row.getName(), row.getGrantStatus());
            if (!before.containsKey("Permission list unavailable"))
                for (var row : current.getPermissions())
                    if (row.isRequested() && row.getPackageName().equals(selected)) {
                        String old = before.get(row.getName());
                        if (old == null || !old.equals(row.getGrantStatus()))
                            changes.add(
                                    new HistoryChange(
                                            selected,
                                            "",
                                            ChangeType.PERMISSION_CHANGED,
                                            row.getName()
                                                    + " · "
                                                    + (old == null ? "New request" : old)
                                                    + " → "
                                                    + row.getGrantStatus()));
                    }
        }
        return changes;
    }

    private static String key(String source, String target) {
        return source + "->" + target;
    }
}
