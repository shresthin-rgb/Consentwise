package com.consentwise.app.integration;

import com.consentwise.app.model.AppInfo;
import com.consentwise.app.model.AssessmentResult;
import com.consentwise.app.model.GraphResult;
import com.consentwise.app.model.ManifestEvidence;
import com.consentwise.app.model.VisibilityObservation;

import java.util.List;

/**
 * Plug-in contract for Member 2 (Privacy Intelligence). Correlates Member 1 observations with
 * static manifest evidence, builds the directed graph, and computes visibility assessments.
 */
public interface PrivacyIntelligenceEngine {
    List<ManifestEvidence> loadManifestEvidence(List<AppInfo> apps);

    default List<AppInfo> classify(
            List<AppInfo> apps, List<com.consentwise.app.model.PermissionInfo> permissions) {
        return apps;
    }

    GraphResult buildGraph(List<VisibilityObservation> observations);

    List<AssessmentResult> assessExposure(
            List<AppInfo> apps,
            List<VisibilityObservation> observations,
            List<ManifestEvidence> evidence,
            GraphResult graphResult);
}
