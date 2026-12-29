## 2.1 source update

See [VISIBILITY.md](VISIBILITY.md) for the new scoring and classification. The remaining handover, QA evidence and binaries describe 2.0.

# ConsentWise 2.0 • Engineering handover

**Current checkpoint** Read section 9 and QA-REPORT.md first. Sections 1 through 8 describe the earlier session. The Samsung is already at lab v4. Do not repeat the fresh installation or downgrade.

Original checkpoint recorded on 28 December 2026 using the Windows host clock. Start with sections 1 and 8. Treat this as a development checkpoint, not physical-device certification.

## 1. Exact stopping point

- Repository [shresthin-rgb/Consentwise](https://github.com/shresthin-rgb/Consentwise), base cba2d6570fe7659b6afffbb0307b75ea9052c97a. The original clone was in a separate workspace. Open the directory containing settings.gradle. This is a fresh clone. No separate pre-existing Studio checkout was updated. No remote push was made.
- The user switched the immediate task to saving a handover during the build. Device work stopped after ADB discovery and package preflight. **No installation, launch, instrumentation, permission grant, data clearing, uninstall, or v1 → v2 update was performed.** ADB listed one authorized Samsung SM-A515W, product a51cs, API 33. The last power check showed Dozing. Earlier package filters for consentwise and com.example.cw returned no matches. Recheck before installing.
- Saved edits relative to the base are lab/build.gradle (two forward-only test upgrades), lab/src/main/java/com/example/lab/Probe.java (Logcat tag CWProbe for the lab lookup), and app/src/androidTest/java/com/consentwise/app/LabTest.java (Room, graph, permission and navigation checks). No production UI or scanner edits. The existing DeviceTest.java remains in place.
- An earlier Gradle invocation started before these edits. Its six lab APKs cannot prove the two new flavors built. Use the checkpoint results below. Logs are beside the working clone in work. Source archives omit generated builds, machine configuration and signing keys. Rebuild on the same machine to retain the local debug signer.
- **Next action** Review section 8, resolve any failed checkpoint task, then do the non-destructive device preflight in section 6. Install the five initial lab apps before ConsentWise first indexes them. Do not install all flavors in a loop.

## 2. Product, objectives and constraints

ConsentWise is a local Android privacy research tool. It inventories packages Android exposes to the caller in the current profile, reads their public APK declarations, checks OS-confirmed package discoverability in both directions for one selected app, and records dated snapshots and changes. It helps explain why one app might see another and which declarations changed across updates. Discoverability cannot establish actual use, access to personal data, network activity, or harm.

The user asked for senior Android development and QA on the physically connected Samsung. Preserve the Java/XML UI, architecture and existing history. Work independently where authorized, explain each stage simply, fix reproducible bugs and rerun affected tests. Report each test individually as PASS, FAIL, BLOCKED or PENDING, with evidence. Require execution for PASS. Distinguish source inspection, host tests, instrumentation and visual evidence. Deliver a detailed test report, corrected APK and updated source after validation.

**Device boundaries** Only operate on ConsentWise, its instrumentation and the controlled package IDs below. Never touch unrelated apps or personal data. Ask before deleting any existing application data, including via uninstall, Clear data, downgrade workarounds or automated test cleanup. Avoid blind taps, global Logcat capture, notification dumps containing other apps, personal inventories in evidence and global connectivity/settings changes. Keep snapshots, databases, keys and device identifiers private. Do not upload or publish without approval. If the phone locks, request a manual unlock. Do not bypass it.

## 3. Stack, architecture and file map

- Gradle Groovy multi-module project. settings.gradle sets repositories and includes :app and :lab. Root build.gradle uses Android Gradle Plugin 8.5.2, wrapper 8.7. Both modules compile/target API 34, minimum 33. app/build.gradle sets Java 17 source/target, application ID com.consentwise.app, versionCode 3 and versionName 2.0-local. Test runner AndroidJUnitRunner. No release signing setup verified.
- AppCompat 1.7.0, Material 1.12.0, ConstraintLayout 2.1.4, RecyclerView 1.3.2, CardView 1.0.0, Lifecycle ViewModel and LiveData 2.8.4, Room 2.6.1 with Java annotation processing, WorkManager 2.9.1. JUnit 4.13.2, AndroidX runner 1.5.2, AndroidX JUnit 1.1.5 and host org.json 20240303.
- app/src/main/AndroidManifest.xml declares notification permission, launcher query and three named packages. app/src/debug/AndroidManifest.xml explicitly queries the five lab IDs. No broad QUERY_ALL_PACKAGES request. Debug inventory results do not prove identical release visibility.
- Java paths below are relative to app/src/main/java/com/consentwise/app. The UI observes viewmodel/PrivacyViewModel.java. It coordinates inventory, progress, cancellation, pending rechecks, selected package, restoration and comparison. A shared serial AppDatabase.DATABASE_EXECUTOR runs database and scan work. UI states include IDLE, PENDING, READY and ERROR.
- integration/ScannerEngine and PrivacyIntelligenceEngine define the boundaries. scanner/DeviceScanner enumerates visible packages except self, reads PackageInfo requested permissions and grant bits, and checks each selected/peer pair in both directions. Android 13 uses individual canPackageQuery calls. API 34+ batches up to 32 outgoing peers with fallback. UNKNOWN and NOT_CHECKED must stay distinct from NOT_VISIBLE.
- manifest/BinaryManifest reads compiled AndroidManifest.xml from base and public splits, handles UTF-8/UTF-16, validates package identity and collects permissions, package names, provider authorities and intent signatures. It hashes readable manifest bytes in order. It never loads third-party code. Unsupported resources, size limits, inaccessible paths and omitted splits can limit results.
- manifest/ManifestIndex caches by version, update/install timestamps and public paths. Unchanged complete rows skip parsing. Partial/unavailable rows normally retry after one hour or on stamp changes. Last complete JSON survives partial reads. ManifestDiff compares complete declarations. Lost visibility can mean removal or filtering. A runtime permission toggle requires a rescan and should not generate a manifest diff.
- evidence/Intelligence resolves installer, broad visibility, explicit package, provider and intent candidates. assessment/Rules classifies packages, labels permission necessity, builds directed edges only from VISIBLE and calculates experimental exposure. Numerator is visible classified outgoing weight, denominator all resolved classified outgoing weight. Multiply by 100. Zero denominator gives null. Coverage separately counts resolved peers. Utility/navigation/calculator weight 1, entertainment/shopping 2, social/communication 3, finance/dating 4 and health 5. Check Rules.java for exact labels.
- repository/LiveScanRepository coordinates the live pipeline and transactional persistence. HistoryComparator compares snapshots. model/ holds data objects. Keep MockScanRepository and example assets separate from real evidence.
- updates/PackageWatcher debounces foreground add/remove/replace broadcasts by 1.2 seconds. MainActivity and the ViewModel reconcile at startup and foreground return. updates/UpdateWorker uses unique periodic work manifest-sync with KEEP, approximately 12 hours and battery-not-low constraint. It can recompute the latest selected graph after changes. PrivacyAlerts posts generic private notification 50 on declaration_changes and opens the updates dialog via the updates extra. SharedPreferences monitor stores independent background and alerts booleans, initially off. Android controls actual timing and delivery.

## 4. UI and UX

Keep res/layout, res/menu, res/values and ui/ consistent with the existing XML and Material design. MainActivity hosts four fragments through bottom_navigation. DashboardFragment lists and filters the inventory. Select a row for a live snapshot. AppDetailsFragment presents permission status and visibility. GraphFragment and VisibilityGraphView show direction, up to six peers and a full scrollable list. HistoryFragment distinguishes dated saved scans from the package change journal. Preserve profile/API boundaries and unavailable states. Avoid implying arrows represent traffic.

DeviceReports provides Manifests → Installed apps, on-demand APK fingerprints, App updates and Background checks and alerts. ManifestLibrary displays three example reports from assets. Distinguish the cached combined manifest digest from individual full APK hashes computed on demand. Confirm cold and warm notification navigation. The new navigation test checks visible fragments only. It does not validate content, rotation, accessibility, notification taps or the rendered graph.

## 5. Database and APIs

Room database consentwise_local.db, version 2. See database/AppDatabase.java, ConsentWiseDao.java, ManifestDao.java and entity classes. Migration UPGRADE adds the two manifest tables to v1 with no destructive fallback. Validate migration on an isolated test fixture. The lab APK version upgrade is a different operation from a database migration.

| Table | Primary key | Remaining columns |
|---|---|---|
| scans | scanId | timestamp, androidApi, scope, comparedVersion, completionStatus, resolvedPairs, eligiblePairs, syntheticDemo |
| applications | scanId, packageName | label, versionCode, category, lastUpdateTime |
| permissions | scanId, packageName, permissionName | requested, grantStatus, necessityLabel |
| visibility_checks | scanId, sourcePackage, targetPackage | status, method, reason |
| evidence | evidenceId | scanId, sourcePackage, targetPackage, versionCode, mechanism, targetCapability, evidenceSource, hash |
| assessments | scanId, sourcePackage | nullable score, coveragePercent, resolvedCount, eligibleCount, sensitivityWeight, evidenceSummary, caveats, rulesVersion |
| manifests | pkg | label, stamp, status, body, baseline, checked, version, updated |
| manifest_changes | id, auto-generated | occurred, pkg, summary, details |

Scan child rows share scanId. ConsentWiseDao inserts full scans transactionally and explicitly deletes dependent rows when deleting a scan. Do not exercise deletion on existing data. ManifestDao trims the journal to the newest 200 events. Inspect only aggregate counts and lab rows via LabTest or Android Studio Database Inspector. Example read-only queries follow.

~~~sql
SELECT count(*) FROM manifests;
SELECT pkg,version,status,checked FROM manifests
WHERE pkg IN ('com.example.cwbaseline','com.example.cwsource','com.example.cwintent','com.example.cwprovider','com.example.cwtarget');
SELECT id,occurred,summary,details FROM manifest_changes
WHERE pkg='com.example.cwbaseline' ORDER BY id DESC;
SELECT sourcePackage,targetPackage,status,method FROM visibility_checks
WHERE sourcePackage='com.example.cwbaseline' AND targetPackage='com.example.cwtarget';
~~~

**API endpoints** No HTTP server, REST routes, API keys or backend configuration. The app uses local Android PackageManager, Room, WorkManager and NotificationManager. The lab target exports a test activity for com.example.lab.TEST and an empty provider with authority com.example.cwtarget.empty. No production network permission is requested. Verify the merged APK separately.

## 6. Reproduce the build and install safely

Windows PowerShell from this project root. The system default is Oracle Java 25.0.2. Use the installed JetBrains JDK 21.0.13.1 for Gradle here, with Java 17 app language level. README also describes JDK 17. The SDK has platform 34, build-tools 34.0.0 and platform-tools 37.0.3 (ADB 1.0.41). Use a short writable temp directory on this machine. Environment changes below apply only to the current shell.

~~~powershell
$env:JAVA_HOME = "$HOME\.jdks\jbr-21.0.13.1"
$env:ANDROID_HOME = "$env:LOCALAPPDATA\Android\Sdk"
$env:JAVA_TOOL_OPTIONS = '-Djdk.net.unixdomain.tmpdir=C:\tmp -Djava.io.tmpdir=C:\tmp'
$adb = "$env:ANDROID_HOME\platform-tools\adb.exe"
$bt = "$env:ANDROID_HOME\build-tools\34.0.0"
& "$env:JAVA_HOME\bin\java.exe" -version
.\gradlew.bat --version
.\gradlew.bat --offline --max-workers=2 :app:assembleDebug :app:assembleDebugAndroidTest :lab:assembleDebug test
if ($LASTEXITCODE) { throw 'Check Gradle errors before installation' }
.\gradlew.bat --max-workers=2 :app:lintDebug
& $adb version
& $adb devices -l
~~~

If dependencies are missing, retry without --offline with network access. Select the authorized Samsung by its current ADB serial. Verify model and API. Stop on a mismatch, unauthorized/offline device, unexpected package ownership, signer conflict, or higher baseline version. Inspect the existing state before choosing an upgrade. Never uninstall to resolve a signing error.

~~~powershell
$serial = Read-Host 'Authorized Samsung serial from adb devices'
function Invoke-ConsentDevice {
    & $adb -s $serial @args
    if ($LASTEXITCODE) { throw 'ADB failed. Inspect output before continuing.' }
}
Invoke-ConsentDevice shell getprop ro.product.model
Invoke-ConsentDevice shell getprop ro.build.version.sdk
Invoke-ConsentDevice shell pm list packages consentwise
Invoke-ConsentDevice shell pm list packages com.example.cw
function Get-LabApk($flavor) {
    "lab/build/outputs/apk/$flavor/debug/lab-$flavor-debug.apk"
}
$appApk = 'app/build/outputs/apk/debug/app-debug.apk'
$testApk = 'app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk'
& "$bt\apksigner.bat" verify --print-certs $appApk
foreach ($flavor in 'baseline','updated','startupTest','workerTest') {
    & "$bt\apksigner.bat" verify --print-certs (Get-LabApk $flavor)
}
~~~

Confirm the four baseline signers match and IDs are expected. For a fresh lab only, run the following. Keep the Samsung awake and unlocked during foreground/UI tests.

~~~powershell
foreach ($flavor in 'receiverApp','baseline','explicitName','implicit','authority') {
    Invoke-ConsentDevice install -r (Get-LabApk $flavor)
}
Invoke-ConsentDevice install -r $appApk
Invoke-ConsentDevice install -r $testApk
$activity = 'com.consentwise.app/.ui.MainActivity'
$runner = 'com.consentwise.app.test/androidx.test.runner.AndroidJUnitRunner'
$inspect = 'com.consentwise.app.LabTest#inspect'
Invoke-ConsentDevice shell am start -W -n $activity
~~~

Wait for the initial automatic index. Record evidence **before** DeviceTest, which explicitly syncs the index. Instrumentation can terminate the target process. Capture foreground/notification state before running it and relaunch as needed. Running am instrument directly avoids a managed test task cleaning up installed APKs. Inspect the runner output for failures even on exit code zero.

~~~powershell
Invoke-ConsentDevice shell am instrument -w -e class $inspect -e version 1 $runner
Invoke-ConsentDevice shell am instrument -w $runner
foreach ($suffix in 'source','intent','provider','baseline') {
    Invoke-ConsentDevice shell am start -W -n "com.example.cw$suffix/com.example.lab.Probe"
}
Invoke-ConsentDevice logcat -d -s CWProbe:I '*:S'
$apk = Get-LabApk 'updated'
& "$bt\aapt.exe" dump xmltree $apk AndroidManifest.xml
Get-FileHash $apk -Algorithm SHA256
python -c "import sys,zipfile,hashlib; print(hashlib.sha256(zipfile.ZipFile(sys.argv[1]).read('AndroidManifest.xml')).hexdigest())" $apk
~~~

Repeat independent decoding for each lab APK. tools/manifest.py accepts the aapt path and APKs, but its CLI writes base JSON to app/src/main/assets. Use it in a scratch copy or invoke decode only. Never mix generated test fixtures into production assets. The Python one-liner is for a single APK. For splits concatenate uncompressed manifest bytes in the same base/split order and account for missing parts.

## 7. Controlled scenarios and remaining work in order

| Flavor | Installed package | Expected fixture |
|---|---|---|
| receiverApp | com.example.cwtarget | TEST action and exported empty provider |
| explicitName | com.example.cwsource | explicit target query |
| implicit | com.example.cwintent | action com.example.lab.TEST |
| authority | com.example.cwprovider | provider query com.example.cwtarget.empty |
| baseline | com.example.cwbaseline | v1 without camera or explicit query |
| updated | com.example.cwbaseline | v2 adds CAMERA and target query |
| startupTest | com.example.cwbaseline | v3 removes both via main manifest |
| workerTest | com.example.cwbaseline | v4 reuses updated manifest and restores both |

1. Run sections 6 and 8 checks. Save build/test logs and timestamps. Verify merged manifests for v3/v4 with aapt. Confirm no unexpected permissions. Keep the same signer and installation throughout. For repeats after v4 create higher version codes or an isolated fixture. Do not downgrade or clear data.
2. Observe first-run dashboard and reports. Compare the five controlled packages to the initial Room rows, including exact package, version, permission names, queries, read status and SHA-256. Repeat refresh and confirm unchanged checked timestamps. Compare on-demand whole APK hashes separately. Verify cache invalidation on the next update.
3. Run all instrumentation at v1. DeviceTest exercises in-memory Room insert/delete and lab visibility, evidence and cancellation. LabTest.inspect reads existing rows, prints only lab metadata and totals, checks graph consistency against Android and uses the production weight map. Independently recompute from a known weighted fixture too. LabTest.navigation opens the four tabs. Check each actual fragment name in the output. Add stronger content assertions if needed. Compare each CWProbe lookup to its outgoing edge and incoming counterpart. The baseline may already be visible on some phones. Never infer an edge from a declaration alone.
4. Take a dashboard snapshot of cwbaseline. Enable alerts via Manifests → Background checks and alerts, allow ConsentWise notifications, leave periodic work off. Record firstInstallTime, versionCode and lastUpdateTime via filtered dumpsys package com.example.cwbaseline. With ConsentWise visibly resumed install **only** v2 using the first command below. Wait for receiver debounce and indexing without leaving the app, refreshing or invoking tests. Verify one journal entry with both additions, new digest, automatic graph recomputation for the selected app, generic notification and tap-through. Check firstInstallTime stayed unchanged. Repeat refresh and check no duplicate. Then inspect.

~~~powershell
Invoke-ConsentDevice install -r (Get-LabApk 'updated')
# Pause here for foreground evidence before instrumentation.
Invoke-ConsentDevice shell am instrument -w -e class $inspect -e version 2 $runner
~~~

5. Confirm requested CAMERA is initially denied against Android package flags. For the controlled baseline only, test a granted state with Android permission controls, compare to the scanner using -e grant GRANTED with version 2, then restore the initial permission. Never open the camera. A toggle alone should not add a declaration event. Keep the initial grant state documented.
6. Isolate cold startup. With background checks disabled, stop only ConsentWise, install v3 while stopped, confirm the app has no running process, then explicitly launch and wait. Verify the removal event, restored history and hash before manual refresh. Inspect using version 3. This is independent of the foreground receiver.

~~~powershell
Invoke-ConsentDevice shell am force-stop com.consentwise.app
Invoke-ConsentDevice install -r (Get-LabApk 'startupTest')
Invoke-ConsentDevice shell am start -W -n $activity
# Wait for automatic startup reconciliation first.
Invoke-ConsentDevice shell am instrument -w -e class $inspect -e version 3 $runner
~~~

7. Isolate scheduled detection. Enable periodic work in ConsentWise, verify unique work and battery constraints, and let any initial run finish on v3. Send the activity to the background normally. Do not force-stop it. Install v4 with Invoke-ConsentDevice install -r (Get-LabApk 'workerTest'). Keep ConsentWise closed. Collect package-filtered JobScheduler and WorkManager timing, notification and Room evidence before reopening the activity. Verify the v4 addition journal entry and time via LabTest.inspect with version 4 after execution. A forced job is a separate diagnostic. It cannot prove natural 12-hour scheduling. Leave that result PENDING until observed. Restore any test-only settings afterward.
8. Validate offline operation without changing unrelated connectivity. Check merged permissions, then use an authorized offline environment to test launch, rescan, history, process recreation, cache and graph persistence. Verify migration with a disposable schema-v1 test database. Check rotation, cancellation, retry, search, direction switching, empty/unknown states, notification denial, warm and cold notification taps. Add UI automation for gaps. API 34+ batching requires a separate authorized environment.
9. Inspect Logcat using the app PID, CWProbe tag and package-specific filters. Save redacted observations. Reproduce defects, add failing regression tests, make narrow fixes and rerun relevant device and unit tests. For every case record ID, exact APK SHA-256, build/version, preconditions, steps, expected versus observed outcome, timestamp, status, evidence location and retest outcome. Finish the QA report, verified APK and source bundle. Keep test installations in place unless cleanup is explicitly authorized.

## 8. Evidence ledger and unresolved issues

The accompanying source ZIP includes a QA-evidence directory with Gradle transcripts, XML results and an APK checksum inventory. In the original clone find XML under app/build/test-results/testDebugUnitTest and testReleaseUnitTest. Build logs are ../build4.log and ../checkpoint.log. Read the individual testcase names in the XML for granular host coverage.

| Check | Status | Evidence or remaining action |
|---|---|---|
| Repository and architecture review | PASS | Git base above, module files, source map and schema inspected. Static scope only. |
| JDK, SDK, wrapper and ADB | PASS | Gradle 8.7 ran on JBR 21, Android 34 compilation succeeded, ADB 1.0.41 listed SM-A515W as device, getprop SDK 33. |
| Initial Java socket attempt | FAIL | Unable to establish loopback connection, UnixDomainSockets Invalid argument: connect. IPv4 preference alone failed. |
| Build after short temp path and two-worker retry | PASS | build4.log BUILD SUCCESSFUL in 3m 6s, 405 tasks. First unrestricted-worker attempt had stopped without a completed log. Cause unconfirmed. |
| Current debug app, instrumentation APK and eight lab flavors | PASS | checkpoint.log BUILD SUCCESSFUL in 1m 4s, 321 tasks. LabTest.class and ten APKs found. Compilation only. |
| HistoryComparatorTest | PASS | 1 debug and 1 release execution, zero failures, errors or skips. |
| ManifestTest | PASS | 10 debug and 10 release executions, zero failures, errors or skips. |
| RulesTest | PASS | 10 debug and 10 release executions, zero failures, errors or skips. |
| Lab module host tests | PENDING | NO-SOURCE. Lab behavior must be checked on a device. |
| Android lint and release APK validation | PENDING | No completed lint or signed release run recorded. |
| Install, device instrumentation and UI navigation | PENDING | APKs built only. |
| Automatic discovery, independent decoding, permissions, hashes and cache | PENDING | Execute steps 2–5. |
| Package, intent, provider, graph and live exposure | PENDING | Compare probes, device rows and independent calculations. |
| In-place v1 → v2 and foreground detection | PENDING | No baseline installed. |
| Cold startup v3 detection | PENDING | Requires v2 evidence first. |
| Scheduled v4 detection | PENDING | Requires independent WorkManager evidence. |
| Notifications, history, persistent Room, offline and lifecycle checks | PENDING | No device observations yet. |
| Android 14+ batch path on this phone | BLOCKED | Samsung is API 33. Test another authorized API 34+ runtime separately. |
| Device Logcat, defect fixes, retests, final report and corrected APK | PENDING | No device defect confirmed or fixed yet. |

**Open engineering risks** No unresolved compilation error at this checkpoint. JDK 21 warns about the lab module's obsolete Java 8 source/target defaults. Consider aligning lab compileOptions with Java 17 and rerun all flavors. The first build and checkpoint overlapped, so use a serial rebuild if artifact provenance matters. The new instrumentation is unexecuted. Its event-count assertion expects exactly version minus one baseline changes, valid only for the clean sequence above. Inspect existing journal entries before applying it. Supplying alerts or worker arguments to LabTest.inspect mutates monitor preferences. Omit these unless deliberately testing settings. The full suite includes an explicit index sync, so it must not be used to prove automatic detection. The bundled tests do not yet prove independent manifest equivalence, notification delivery, natural scheduling, offline behavior or migration. README.md and TESTING.md describe the original six flavors and contain no evidence for this Samsung run. Prioritize the user's data-preservation instructions over optional cleanup steps in those files.

## 9. CW workspace continuation, 28 December 2026

This extracted workspace is the active source. Physical preflight found the expected API 33 Samsung and no matching packages. User approved the scoped lab installs and temporary grants. No data cleanup authorized. QA-evidence/resume.log records the initial rebuild and 42 passing app host test executions across debug and release. Offline lint lacked lint-gradle 31.5.2. Added isolated migration and UI integration coverage, lab Java 17 and tools/verify_apks.py for independent aapt and hash comparisons. The instrumentation manifest omits versionCode, so the host decoder uses Android’s zero default.

QA-evidence/online.log confirms the expanded instrumentation build, Java 17 lab rebuild, lint and unsigned release build. Lint completed with zero errors and 89 warnings. All ten debug APKs passed signer and package checks. The five v1 fixtures and debug app were installed on the authorized Samsung. See installation.log for hashes. No downgrade or uninstall. Check current version before continuing.

First inspection interrupted automatic indexing at 177 of 375. After restart Room reached 375, the five lab rows matched independently decoded manifests, and all six tests passed (resumed.log and suite.log). Found false newly discovered events after interrupted initial indexing, including baseline event 165. Preserve that event. Count actual baseline version transitions separately. The original signed build hashes are in before-fix.json.

Regression-before.log reproduced the false discovery in an isolated database. ManifestIndex now persists an initialization marker before writing the first row, clears it after reconciliation and retains the cache on interruption. Existing completed databases continue without a reset. Final-build.log succeeded and suite-fixed.log passed eight tests on API 33, including the formerly failing regression, migration, activity recreation and dashboard-to-Room integration. Four probe outcomes matched graph edges. Updated TESTING.md for the eight flavors and explicit runner workflow.

V2 and v3 passed. See v1.log, v2.log, granted.log, restored.log, v3.log and installation.log. First install time stayed 15:24:04. The baseline gained and lost the CAMERA declaration and target query, with a COMPLETE saved scan for both updates. Temporary CAMERA grant was revoked. The private notification action opened Recent changes with an existing activity and with no activity started by the test. Tests invoked PendingIntent directly. The alerts preference and permission were temporarily enabled for the sequence.

V4 installed in place while the target probe was foreground. Forced JobScheduler request did not produce an update (v4.log). After cancellation and re-enqueue of the unique periodic work, the initial background execution detected v4 before any ConsentWise UI launch. Event 203, saved v4 COMPLETE scan and private alert verified in v4-retest.log. Natural recurrence remains unobserved. Worker cancelled, alerts turned off and temporary permissions restored (cleanup.log and installation.log). Baseline now v4. Do not reinstall lower versions. Staged-build.json identifies the builds used through this point.


Final device suite at 15:36 passed all ten tests with version 4, testDenial true and apkHash set to the lab-workerTest-debug.apk digest. See ui-retest.log. Earlier UI failures were test assumptions about an existing alert and a misencoded title. The revised checks compare alert timestamps and wait for the report list. Installed hashes of all seven packages matched the final builds. No data removed. The phone retains test scans and the initial false discoveries. Do not interpret them as real installs. No new network service or production UI changes.

Deliverables are the signed debug APK in app/build/outputs/apk/debug, QA-REPORT.md and two archives in deliverables. Source archive excludes build products, local signing material, older superseded build transcripts and machine settings. Open items are natural 12-hour scheduling, physical rotation and accessibility review, a disconnected-network test, actual shade taps, API 34+ runtime coverage and release signing. The forced job did not advance Room. Use a fresh isolated fixture or a higher version for another update. Keep original evidence intact.

## 10. GitHub synchronization

The CW project now tracks main at https://github.com/shresthin-rgb/Consentwise.git from the original cba2d65 commit. The deliverables directory contains the validated debug APK, unsigned release build, matching lab kit, source snapshot and checksums. The source snapshot excludes deliverables to avoid nesting. Personal workspace paths were removed from published evidence. QA-evidence/SHA256SUMS.txt describes the previous checkpoint. Use QA-evidence/apks.json for the current APK set.
