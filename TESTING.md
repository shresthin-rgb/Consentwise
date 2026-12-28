# Physical update test

Use a spare Android 13+ phone. All lab applications use fictional packages. They only perform a package lookup and show its result. The update adds a camera declaration but never opens the camera or asks for a runtime grant.

## Without a laptop

1. Install ConsentWise 2.0. If the matching 1.1 build is present, choose Update and keep any existing history. Do not uninstall a different build without considering data loss.
2. From the optional update kit install 01-target.apk and 02-baseline.apk. Open ConsentWise and wait for the inventory check.
3. Under Manifests → Installed apps, find com.example.cwbaseline. Verify build 1 has no camera declaration or explicit package query. Tap its dashboard row once to take a live snapshot.
4. Optionally enable alerts under Manifests → Background checks and alerts and allow notifications.
5. Install 03-update.apk over the baseline. Accept the Android update prompt. The two APKs use the same package and signer. Do not uninstall the baseline between steps.
6. Return to ConsentWise. In History → App updates, open the package change. Expect build 1 → 2 with added android.permission.CAMERA and com.example.cwtarget. Confirm that the updated app appears in the manifest reports. Verify no duplicate change after another refresh.
7. Review the graph separately. Android can make the target visible automatically on some phones even before the explicit declaration. A declaration alone is insufficient to claim a new edge. For cleanup, remove only the test target and test baseline from the test phone.

## From Android Studio

Build the lab module and app with the same local debug key. Connect one authorized phone. In PowerShell, from the project root run

    .\gradlew.bat :lab:assembleDebug :app:assembleDebug
    adb devices
    adb install -r app/build/outputs/apk/debug/app-debug.apk
    foreach ($flavor in 'receiverApp','baseline','explicitName','implicit','authority') {
        adb install -r "lab/build/outputs/apk/$flavor/debug/lab-$flavor-debug.apk"
    }
    .\gradlew.bat :app:connectedDebugAndroidTest

Verify package, intent and provider probes against com.example.cwtarget and compare each independent probe lookup with the graph. Complete step 3 above before running the update command.

    adb install -r lab/build/outputs/apk/updated/debug/lab-updated-debug.apk

Then follow steps 6–7. For additional checks, rotate during a scan, cancel, restart, check persistence and clear local data. Disable USB debugging after testing. Avoid mixing separately signed test kits.

## Verification scope

Desktop tests cover binary parsing, rejection of mismatched and truncated input, partial splits, diffing, cache version and time matching, graph direction, unresolved cases, permission rules, history and the 88.24% reference calculation. No physical device was connected for the build. UI, receiver timing, background scheduling and real-device Room upgrades still need verification.
