# Interpreting a scan

Tap an app and open Details after a fresh scan. The percentage describes outgoing package discoverability in the current Android profile. The scanner can miss apps that Android filters from its own inventory. The report cannot establish data access, intent, transmission or harm.

## Visibility and coverage

Each distinct package other than the selected app contributes one outgoing observation. The reverse direction contributes to the separate incoming graph only. Self-edges are ignored. When observations repeat, the latest status for a directed pair wins.

- V counts visible peers. H counts peers explicitly reported as not visible.
- U counts unavailable, cancelled and missing checks. R = V + H and T = R + U.
- Outgoing visibility is V/R. Coverage is R/T. Percentages use 100 times the ratio.
- Inventory bounds run from V/T to (V+U)/T. Both extremes are possible given the unresolved checks. Bounds refer only to this inventory and are rounded outwards for incomplete checks.
- With 60 visible, 80 hidden and 10 unresolved, Details shows 42.9% visibility, 93.3% coverage and bounds of 40.0% to 46.7%.
- A zero denominator yields an unavailable metric. With peers but no answers, the range is 0–100%. When every answered check is positive, a partial scan can legitimately show 100% alongside incomplete coverage.

## Category estimates

DeviceScanner uses named Android category constants. Only peers with an unknown Android category need estimation. The local profiles in [profiles.json](app/src/main/assets/profiles.json) describe generic features, with no app identity lookup, fitted model or network call. Each profile lists name tokens, permission names and intent tokens in order.

1. Split package and display names into tokens. Collect requested Android permissions, deduplicating declarations from the current complete manifest. Permission grants never affect classification. Query actions and URI schemes describe possible interactions, so they are supporting evidence only.
2. For each nonempty feature family calculate Jaccard similarity as intersection size divided by union size. Average the available families equally. Empty families supply no evidence.
3. Require a name match and at least one other matching family. Accept the strongest eligible profile only at a mean of at least 0.20 and a lead of at least 0.10 over the runner-up. These are provisional configuration choices, not calibrated probabilities. Otherwise keep Unknown. Generic names, other languages, incomplete data and multifunction apps can lead to mistakes or abstentions.
4. Estimated labels are marked in the app and combined with matching category names for aggregation. Unclassified peers count in their own group. No category can alter the headline percentage.

## Category comparison

The category rate is visible divided by resolved in the category. Lift divides this rate by V/R. For example, 8/10 visible health apps and 40/100 visible overall give 2× lift. Read each rate with its counts, especially for small groups. Lift is undefined without a positive baseline or a resolved category member.

Total variation distance (TVD) is half the sum over categories of the absolute difference between each category’s share of visible peers and its share of resolved peers. It is unavailable with zero visible peers. It measures distribution differences, not sensitivity.

## Regression checks

Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` from the repository root with JDK 17 and the Android SDK. On Windows use `gradlew.bat`. The existing 2.0 debug binary will still use the old formula. The Room schema is unchanged. New results carry the rules version `visibility-2`; historic rows retain their own version and score.

On a test device, verify that Details scrolls through the category breakdown to the permission list. Compare the outgoing graph size with V. Repeat with one peer unclassified and check that the headline rate is unchanged. Scan again after a grant change and compare visibility separately from the permission flags.
