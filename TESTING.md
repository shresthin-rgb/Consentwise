# Physical update test

Use a spare Android 13+ phone. All lab applications use fictional packages. They only perform a package lookup and show its result. The update adds a camera declaration but never opens the camera or asks for a runtime grant.

## Without a laptop

1. Install ConsentWise 2.0. If the matching 1.1 build is present, choose Update and keep any existing history. Do not uninstall a different build without considering data loss.
2. From the optional update kit install 01-target.apk and 02-baseline.apk. Open ConsentWise and wait for the inventory check.
3. Under Manifests → Installed apps, find com.example.cwbaseline. Verify build 1 has no camera declaration or explicit package query. Tap its dashboard row once to take a live snapshot.
4. Optionally enable alerts under Manifests → Background checks and alerts and allow notifications.
5. Install 03-update.apk over the baseline. Accept the Android update prompt. The two APKs use the same package and signer. Do not uninstall the baseline between steps.
6. Return to ConsentWise. In History → App updates, open the package change. Expect build 1 → 2 with added android.permission.CAMERA and com.example.cwtarget. Confirm that the updated app appears in the manifest reports. Verify no duplicate change after another refresh.
7. Review the graph separately. Android can make the target visible automatically on some phones even before the explicit declaration. A declaration alone is insufficient to claim a new edge. Leave existing data in place.

## From Android Studio

Build the lab module and app with the same local debug key. Connect one authorized phone. In PowerShell, from the project root run

    .\gradlew.bat :lab:assembleDebug :app:assembleDebug :app:assembleDebugAndroidTest
    python -B tools/verify_apks.py
    adb devices

Use a single authorized USB test phone. Check the five lab IDs and ConsentWise for prior installations. Only use the next block for a fresh lab after verifying signer and version compatibility. Keep the device unlocked. Stop on an install error.

    foreach ($flavor in 'receiverApp','baseline','explicitName','implicit','authority') {
        adb -d install "lab/build/outputs/apk/$flavor/debug/lab-$flavor-debug.apk"
        if ($LASTEXITCODE) { throw 'Lab install failed' }
    }
    adb -d install app/build/outputs/apk/debug/app-debug.apk
    adb -d install app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
    adb -d shell am start -W -n com.consentwise.app/.ui.MainActivity

Wait until the dashboard finishes checking manifests. Instrumentation interrupts the running activity. Read the cache before running tests that trigger a sync. The full suite creates a baseline snapshot on the phone. Migration and cancellation of the first index use isolated fixtures.

    $runner = 'com.consentwise.app.test/androidx.test.runner.AndroidJUnitRunner'
    $inspect = 'com.consentwise.app.LabTest#inspect'
    adb -d shell am instrument -w -e class $inspect -e version 1 $runner | Tee-Object QA-evidence/check-v1.log
    python -B tools/verify_apks.py QA-evidence/check-v1.log
    adb -d shell am instrument -w $runner

Read JUnit output even if ADB returns zero. Compare the four probe launches and CWProbe logs with LAB EDGE results. Match the foreground, stopped and scheduled preconditions in HANDOVER.md before each forward update. Install one update at a time with adb -d install -r and the corresponding APK path.

| Flavor | Build | Expected transition |
|---|---|---|
| baseline | 1 | No CAMERA or target query |
| updated | 2 | Add both while resumed |
| startupTest | 3 | Remove both while stopped, reconcile on cold launch |
| workerTest | 4 | Restore both while backgrounded, observe worker before launch |

Inspect with the matching version argument after automatic reconciliation. The assertion expects a complete sequence from v1 and a saved baseline scan. Use a new isolated target for repeats. Never downgrade or clear history. The worker can be delayed by Android. A forced job proves only the execution path.

See [QA report](QA-REPORT.md) for executed checks and remaining gaps.

## Optional final checks

With lab v4 installed, alerts off and notification permission denied, run the additional fingerprint and denial checks. The full suite creates a new baseline snapshot. Use PowerShell 7 for UTF-8 log capture and Python 3.11+ with ANDROID_HOME set.

    $hash = (Get-FileHash lab/build/outputs/apk/workerTest/debug/lab-workerTest-debug.apk).Hash.ToLowerInvariant()
    adb -d shell am instrument -w -e version 4 -e apkHash $hash -e testDenial true $runner
