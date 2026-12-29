# ConsentWise 2.2

ConsentWise reads Android app declarations on the phone and checks which installed packages can discover one another. It combines a Java 17 scanner, Android XML views, a Room database and optional WorkManager checks. Android 13 or newer is required.

## Current source and archived builds

Build 2.2 from source to use the emerald interface and the visibility report. The prebuilt files, hashes and device QA below belong to 2.0. A fresh scan uses the new maths. Existing saved reports retain a legacy label.

[Android debug APK](https://github.com/shresthin-rgb/Consentwise/raw/main/deliverables/ConsentWise-debug.apk) | [Source snapshot](https://github.com/shresthin-rgb/Consentwise/raw/main/deliverables/ConsentWise-source.zip) | [Lab and instrumentation kit](https://github.com/shresthin-rgb/Consentwise/raw/main/deliverables/ConsentWise-lab.zip) | [SHA-256 checksums](deliverables/SHA256SUMS.txt)

This development build targets Android 13 and newer. The [unsigned release APK](deliverables/ConsentWise-release-unsigned.apk) requires signing before installation. Preserve existing data and check the signer before installing over another build.

The Samsung API 33 run passed 10 instrumentation tests. The host suite passed 21 tests in each of two variants. See the [QA report](QA-REPORT.md) for failures, retests and unverified scenarios, the [test guide](TESTING.md) for the lab sequence and the [handover](HANDOVER.md) for the latest checkpoint.

## Interface

Home uses installed app icons and the bundled Manrope font ([OFL](app/src/main/assets/Manrope-OFL.txt)). Tap the information icon beside Your apps for app reports. Select an app to scan it. Expand a permission for an explanation or open Technical details for raw measurements. See which apps opens the outgoing connections. Tap an app or a list row to read what that direction means. History compares saved scans and keeps clearing device data behind a confirmation.

## First run

1. Open ConsentWise. Wait for the first inventory to finish. The time depends on the number of visible apps and splits.
2. Choose **App information → Installed apps** and tap a report. Check the version, read status, requested permissions, explicit package names, intent signatures and provider authorities. Tap **APK fingerprints** for full SHA-256 hashes on demand. The report itself fingerprints the combined readable manifest bytes.
3. On Home, search for an app and tap its row. App details shows the current permission flags and check results. Connections shows up to six peers and a complete scrollable list for the selected direction. An arrow means Android confirmed discoverability. Actual queries, data collection and transmission remain unknown.
4. Open **History → App updates** to inspect detected package and declaration changes. **Saved scans** compares a selected app with an earlier scan in the same profile and Android API. Clearing local data removes reports, events and scans. Future checks can rebuild the index.
5. **App information → Background checks and alerts** provides two independent options. Both start off. Enable checks for an approximately 12-hour schedule when the battery is not low. Enable alerts and grant notification permission for a generic local notification when comparable declarations change. Android may delay execution or silence notifications. Tap the notification to open the change log.

## How it works

- DeviceScanner uses the inventory Android exposes in the current profile, excluding ConsentWise. It requests no broad package visibility. Background-only packages, work profile apps and restricted packages can be missing.
- ManifestIndex reads public base and split paths. BinaryManifest opens only AndroidManifest.xml in each ZIP, parses compiled UTF-8 and UTF-16 XML and validates the package name. No code from inspected apps is executed. Permission names, package queries, provider authorities and intent signatures are collected. This is a focused parser, not a full XML viewer. It does not resolve all resource references or infer whether an SDK-specific declaration applies.
- Room schema 2 adds a manifest cache and a journal of the latest 200 events. Existing scan tables are retained. The cache uses version, install/update times and file paths to detect changes. It stores the last complete baseline separately so an inaccessible split cannot produce a false list of removed declarations. Partial and unavailable reports retry after an hour or when package metadata changes. Very large, unsupported or inaccessible manifests can be unavailable. A missing package is marked as no longer visible because removal and filtering can look identical.
- Startup, foreground return, manual refresh and a runtime package receiver reconcile the inventory. Optional WorkManager checks run even when the screen is closed, subject to system scheduling. New and changed packages are parsed. Old snapshots stay dated. When an inventory refresh detects changes, the most recently scanned app is rechecked in both directions if still available. Select another app to refresh its graph. A permission toggle alone does not change a manifest. Rescan to read current grants.
- Intelligence treats installer, package, intent, provider and broad visibility facts as possible explanations. Only Android canPackageQuery results create edges. Unknown and cancelled checks stay separate. Android 14+ supports batched outgoing checks. Results cover the inventoried sample only.
- [Visibility calculations](VISIBILITY.md) include every resolved peer, including unclassified apps. The report shows counts, coverage, bounds, category lift and distribution distance. A permission grant is independent of package discoverability.
- No internet permission, third-party APK copies, backend, root, accessibility service or emulator is required. WorkManager contributes scheduling permissions. Inventory and scan data are sensitive. Use an authorized test phone. Debug builds are intended for development.
- **Example APK reports** contains only the three previously extracted metadata examples. They are separate from installed-app evidence. The optional Python 3.11 helper in tools uses SDK aapt for independent checks. It is not part of normal scanning.

## Build

Open the project root in Android Studio. Install SDK platform 34, Build Tools 34.0.0, Android platform tools and JDK 17. Use the included Gradle 8.7 wrapper and AGP 8.5.2. The first build downloads dependencies.

On Windows PowerShell run

    .\gradlew.bat :app:assembleDebug :app:testDebugUnitTest :app:assembleDebugAndroidTest :app:lintDebug :lab:assembleDebug

On Linux and macOS use ./gradlew. The app is in app/build/outputs/apk/debug/app-debug.apk. A locally built APK may use a different signing key from the distributed debug build. Avoid uninstalling a build with history you want to keep.

## Phone tests

See [TESTING.md](TESTING.md) for a repeatable sample app update and the optional Android test suite. The lab builds eight flavors, including four forward-only versions of the baseline package. See [QA results](QA-REPORT.md) for the tested builds. Never publish signing keys, personal inventories or third-party application archives.

## Attribution

The Java/XML UI, shared models and repository design build on [PurbashaDass/ConsentWise](https://github.com/PurbashaDass/ConsentWise/tree/e5e96e23e93b52c8d9612625470c9a9c4c15c972). This version extends the original demo with device scanning, on-device manifest analysis, local update tracking and controlled test apps.
