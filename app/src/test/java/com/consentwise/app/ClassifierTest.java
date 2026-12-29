package com.consentwise.app;

import static org.junit.Assert.assertEquals;

import com.consentwise.app.assessment.Classifier;
import com.consentwise.app.model.AppInfo;
import java.io.FileInputStream;
import java.util.Set;
import org.junit.Before;
import org.junit.Test;

public class ClassifierTest {
    private Classifier classifier;

    @Before
    public void load() throws Exception {
        classifier = new Classifier(new FileInputStream("src/main/assets/profiles.json"));
    }

    private void check(String expected, String label, Set<String> permissions, String... intents) {
        var app = new AppInfo("org.xyz.qrs", label, 1, "Unknown", 1);
        assertEquals(label, expected.equals("Unknown") ? expected : Classifier.PREFIX + expected,
                classifier.classify(app, permissions, Set.of(intents)));
    }

    @Test
    public void addedCategories() {
        check("Dating", "Matchmaking", Set.of("CAMERA"));
        check("Education", "MyClassroom", Set.of("RECORD_AUDIO"));
        check("Shopping", "Shopping", Set.of("CAMERA", "INTERNET"));
        check("Government services", "Civic services", Set.of("NFC"));
        check("Food delivery", "Food Delivery", Set.of("ACCESS_FINE_LOCATION"));
        check("Security and authentication", "Authenticator", Set.of(), "otpauth");
        check("Travel and transportation", "Railway", Set.of("READ_CALENDAR"));
    }

    @Test
    public void multilingualAndNormalizedNames() {
        check("Education", "शिक्षा", Set.of("CAMERA"));
        check("Finance", "बैंक", Set.of(), "upi");
        check("Education", "Educacio\u0301n", Set.of("RECORD_AUDIO"));
        check("Shopping", "ＣＯＭＰＲＡＳ", Set.of("CAMERA"));
    }

    @Test
    public void opaqueNamesRequireSpecificEvidence() {
        check("Health", "Zyx", Set.of("READ_HEART_RATE", "READ_STEPS", "INTERNET"));
        check("Calendar", "星空", Set.of("READ_CALENDAR", "WRITE_CALENDAR"), "calendar");
        check("Communication", "Qrs", Set.of("CALL_PHONE", "READ_CONTACTS", "RECORD_AUDIO"),
                "android.intent.action.DIAL");
        check("Unknown", "Qrs", Set.of("READ_CALENDAR", "WRITE_CALENDAR"));
        check("Unknown", "Qrs", Set.of("ACCESS_FINE_LOCATION", "ACCESS_COARSE_LOCATION"));
        check("Unknown", "Qrs", Set.of("CAMERA", "USE_BIOMETRIC"), "otpauth");
        check("Unknown", "Qrs", Set.of(), "calendar", "tel");
    }

    @Test
    public void cameraHardwareHelpersAreNotPhotoApps() {
        check("Unknown", "CameraLightSensor", Set.of("CAMERA"));
        check("Unknown", "FactoryCamera", Set.of("CAMERA", "RECORD_AUDIO"), "image_capture");
        check("Photography", "Camera", Set.of("CAMERA"));
        check("Unknown", "Camera Factory", Set.of("CAMERA", "READ_MEDIA_IMAGES"));
        check("Photography", "Photo Factory Gallery", Set.of("READ_MEDIA_IMAGES"));
    }

    @Test
    public void ambiguousOrUnsupported() {
        check("Unknown", "Qrs", Set.of("READ_HEART_RATE", "READ_STEPS",
                "READ_CALENDAR", "WRITE_CALENDAR"), "calendar");
        check("Unknown", "Shopping Dating", Set.of("CAMERA"));
        check("Unknown", "Education", Set.of("INTERNET"));
        check("Unknown", "Education", Set.of("READ_HEART_RATE", "READ_STEPS"));
    }
}
