# ConsentWise 2.0-local · Samsung QA

28 December 2026 · SM-A515W · Android 13 / API 33 · app version code 3 · debug visibility scope. Local times use UTC+05:30. Evidence paths refer to QA-evidence. Each runner log starts with the host timestamp. Event times are Unix milliseconds. APK identifiers and hashes appear below. The Java/XML UI uses PackageManager, Room and WorkManager locally. No separate server is involved.

## Build and device results

| ID | Status | Procedure and expected result | Observation and evidence |
|---|---|---|---|
| B01 | PASS | Build app, tests, eight debug lab flavors and unsigned release with Gradle 8.7, JBR 21 and SDK 34 | Offline lint dependency failure in resume.log resolved by online.log. Final offline build completed 554 tasks in 76 seconds, final-build.log. Instrumentation additions rebuilt in ui-retest-build.log. |
| B02 | PASS | Check lint for errors | Zero errors and 90 warnings, lint.txt. Most concern strings or styling. Synchronous preferences write in the fix persists indexing state on the serial worker thread. |
| B03 | PASS | Verify debug signatures, lab package/version contracts and merged permissions with apksigner and aapt | Common debug signer. Only baseline v2/v4 request CAMERA. Both app variants lack INTERNET and QUERY_ALL_PACKAGES. WorkManager contributes network-state and scheduling permissions. See apk-check.log and apks.json. |
| B04 | BLOCKED | Validate distribution signing | Only unsigned release produced. No release key configured. |
| D01 | PASS | Install five fresh fixtures before first app launch and preserve package identity across upgrades | First installation 15:24:04 throughout builds 1–4. See installation.log. |
| D02 | FAIL | Inspect first index at 15 seconds expecting five rows | Inspection interrupted processing at 177/375. Missing baseline, initial.log. |
| D03 | PASS | Relaunch and wait for completion, compare cached rows against independent APK decoding | 375/375 and five complete matches in resumed.log. All five checked times identical through repeated v1 scans. compare.log checks names, versions, declarations, split count and manifest hashes. |
| D04 | FAIL | Resume partially indexed database without adding false installations | Baseline discovery event 165 and failed isolated assertion in regression-before.log. Existing events preserved. |
| D05 | PASS | Persist an initialization marker, interrupt after row one, restart index, then add a genuine third app | InterruptedIndexTest passed. No false event, first timestamp retained, genuine addition logged once. See suite-fixed.log. |
| D06 | PASS | Compare each lookup with forward visibility and corresponding incoming graph membership | Source, intent and provider succeeded. Baseline v1 unavailable. Matching VISIBLE, VISIBLE, VISIBLE and NOT_VISIBLE in probes.log and suite-fixed.log. |
| D07 | PASS | Verify exposure against an independent known weighted fixture and live observations | (4+5+3+3)/17 = 88.24% rounded. RulesTest.reference passed. Live sample 13/74 = 17.57%. The unclassified target changed visibility without changing weight. |
| D08 | PASS | While resumed upgrade to v2 and wait before inspecting | Event 201 added CAMERA and target query once. Saved build 2 COMPLETE. Target became visible. Three foreground checks in installation.log, v2.log. |
| D09 | PASS | Grant and revoke CAMERA without using camera hardware | Scanner and OS agree on denied, granted, denied. No new baseline event or changed timestamp in granted.log and restored.log. |
| D10 | PASS | Stop app, install v3, confirm absent process and cold launch | Event 202 removed both declarations. Build 3 COMPLETE and target hidden. See installation.log and v3.log. |
| D11 | PASS | Invoke notification 50 action with and without a running activity | Private title confirmed and Recent changes found in both cases. See v2.log and v3.log. Tests invoked the PendingIntent directly, without interacting with the notification shade. |
| D12 | PASS | Enqueue unique periodic work, check constraints and subsequent schedule | One active request with battery-not-low, no required network and 43,200,000 ms interval. Job finished after initial disconnect and retry. See schedule.log, worker-status.log and work.log. |
| D13 | FAIL | Install v4 while lab target is foreground, request forced job 0 and inspect before reopening | JobScheduler accepted request. No new start observed during check. Room still reported v3, v4.log. |
| D14 | PASS | Cancel and enqueue again with activity closed, allow first execution | Job 1 finished after retry. Event 203 restored both declarations, build 4 COMPLETE, target visible, private alert posted. See worker-requeue.log, work.log and v4-retest.log. |
| D15 | PENDING | Observe a natural 12-hour repeat | Neither a forced request nor the immediate first execution proves recurrence. Test work cancelled after diagnostic. |
| D16 | PASS | Restore test preferences and grants | Work cancelled, alerts off, CAMERA and POST_NOTIFICATIONS denied. See cleanup.log and installation.log. All installations retained. |
| D17 | BLOCKED | Run Android 14+ batch queries | Authorized phone is API 33. |
| D18 | PENDING | Verify a physically disconnected network, physical rotation, rendered graph accessibility and notification shade taps | Connectivity settings unchanged. Activity recreation and graph list checks cover only part of these cases. |

## Evidence interpretation

The first run used before-fix.json. The isolated failing build is recorded in installation.log at 15:27. The corrected app and instrumentation for the staged sequence are in staged-build.json. The final instrumentation adds two UI checks. Graph evidence describes discoverability within the current profile. It cannot establish actual use or data transfer. Raw inventories, databases, device serials and signing keys are excluded.


## Final device suite

The complete v4 run began at 15:36:54 and finished in 26.369 seconds. See ui-retest.log for all ten tests and installed-hashes.log for the seven installed files verified at 15:37. The runner used the built v4 APK hash and testDenial=true. The earlier ui-final.log recorded two failed test assumptions. One looked for a misencoded title. The other expected Android to remove an existing alert after revocation. The retry checked the list itself and compared notification post times.

| Case | Status | Observed result |
|---|---|---|
| roomTransaction | PASS | In-memory insert, incoming lookup and dependent deletion succeeded. |
| upgradePreservesHistory | PASS | Isolated six-table v1 fixture retained its scan and application after migration. Room validated schema 2 and both new tables were empty. No historical user database was used. |
| controlledVisibility | PASS | Four v4 sources reported visible. Source, intent and provider evidence found. Cancelled checks stayed NOT_CHECKED. |
| recreateDuringRefresh | PASS | Cancel and recreate retained the ViewModel and search text. Retry returned one filtered row. |
| deniedNotification | PASS | With OS permission denied the old post time remained unchanged. No new alert was posted. |
| reportFingerprint | PASS | Installed apps report displayed the manifest summary and the on-demand whole APK hash matched the v4 host file. |
| dashboardSnapshot | PASS | Empty search and one-result filter worked. Row selection loaded details and history. Direction filters showed 374 rows each and 748 combined. |
| navigation | PASS | Details, graph, history and dashboard loaded their expected fragments. |
| inspect | PASS | Five complete manifests, three version transitions, saved v4 scan, graph consistency and denied CAMERA confirmed. |
| resumeDoesNotInventInstallEvents | PASS | Restart retained the cached first row and only a subsequent real addition generated a discovery. |

## Host test ledger

Each fixture ran under both variants. Results and UTC timestamps are in testDebugUnitTest and testReleaseUnitTest.

| JUnit case | Debug | Release |
|---|---|---|
| HistoryComparatorTest.comparesVisibilityTransitionsAccurately | PASS | PASS |
| ManifestTest.additionsAndRemovals | PASS | PASS |
| ManifestTest.cacheGate | PASS | PASS |
| ManifestTest.direct | PASS | PASS |
| ManifestTest.intent | PASS | PASS |
| ManifestTest.orderIndependent | PASS | PASS |
| ManifestTest.partialSplit | PASS | PASS |
| ManifestTest.provider | PASS | PASS |
| ManifestTest.skipsLauncherFilter | PASS | PASS |
| ManifestTest.truncated | PASS | PASS |
| ManifestTest.wrongPackage | PASS | PASS |
| RulesTest.cancelled | PASS | PASS |
| RulesTest.direction | PASS | PASS |
| RulesTest.empty | PASS | PASS |
| RulesTest.incomplete | PASS | PASS |
| RulesTest.monotonic | PASS | PASS |
| RulesTest.noWeights | PASS | PASS |
| RulesTest.permission | PASS | PASS |
| RulesTest.reference | PASS | PASS |
| RulesTest.scope | PASS | PASS |
| RulesTest.versionGate | PASS | PASS |

## Final build SHA-256

| APK | SHA-256 |
|---|---|
| app-debug-androidTest.apk | `b02fec7d09b6bd55096388415bcdb42bfea000814a976d7c183d17633249b37b` |
| app-debug.apk | `ab26edb7cad81efb152fefed457ee63bc5aa51201443bef82720f60e8aec8d11` |
| app-release-unsigned.apk | `63d640b8e0dc9a7eeb203411a20f6e1363820d9376616d66d1ed1b133cbc2656` |
| lab-authority-debug.apk | `56378dff5dbbb141858eb7d0763745b1caa1ab190955bd827e39a8e6565e84e1` |
| lab-baseline-debug.apk | `c46ccede34a58977bb3a7aaa6429bb300efbd5ad95e808f58cdbba0841c5f0e7` |
| lab-explicitName-debug.apk | `a76c22ba90fabf2368f3a44ce4e91c99745f96635fe21468663ef9f7bebe0c7a` |
| lab-implicit-debug.apk | `e3d5929f5ed12f6ec667c6a21f2dba6a6eb26f9cc5b31c287478e88d7b832a72` |
| lab-receiverApp-debug.apk | `5ef180fbfc1cd3856d49e554e1761860097d94fe809d52844cadbb3697df09e2` |
| lab-startupTest-debug.apk | `572d22c37b917138e87f33a9d94dd8a00fced3957dbf8d19c02fe48734f8c577` |
| lab-updated-debug.apk | `e092af14b97e462df3fe0660b062bbef61834c5e4979620bbb5c5a817f9b1f1e` |
| lab-workerTest-debug.apk | `0899e49158a0081f4c76983adecd661f3c86f20bc3941f8fe49318bdb8be08d3` |
