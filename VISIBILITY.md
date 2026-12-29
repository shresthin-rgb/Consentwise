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

1. Normalize package and display names with Unicode NFKC, split camel case and retain Unicode letters, marks and numbers. The 13 profiles include selected Hindi and Spanish aliases. Matching uses whole tokens. Only permissions and query terms in the profile vocabulary enter the calculation. Permission grants have no effect.
2. For recognizable names, collect the set of categories matching any name token. Compute Jaccard similarity (intersection divided by union) against each matching category as a singleton, so adding translations does not dilute the score. Average this with the permission and query Jaccard scores for nonempty inputs. Require supporting permission or query overlap, a mean of at least 0.20 and a lead of at least 0.10 over other eligible candidates.
3. With no name match, require exactly one category with a matching signature in profiles.json. Each signature requires all listed requested permissions and, when specified, at least one query hint. For example, reading steps and heart rate together can suggest Health. Calendar access also needs a calendar query. Apply the 0.20 minimum to the mean of available permission and query similarities. Ambiguous signatures return Unknown. Only Health, Calendar and Communication currently support this route. Query hints describe possible interactions with other apps. Neither the signatures nor the thresholds have been calibrated on a labeled dataset.
4. For Photography, sensor, factory, diagnostic and proxy tokens require a separate gallery, photos or photography token. Hardware components can request camera access for unrelated purposes.
5. Estimated labels are marked in the app and combined with matching category names for aggregation. Unclassified peers count in their own group. No category can alter the headline percentage.

## Category comparison

The category rate is visible divided by resolved in the category. Lift divides this rate by V/R. For example, 8/10 visible health apps and 40/100 visible overall give 2× lift. Read each rate with its counts, especially for small groups. Lift is undefined without a positive baseline or a resolved category member.

Total variation distance (TVD) is half the sum over categories of the absolute difference between each category’s share of visible peers and its share of resolved peers. It is unavailable with zero visible peers. It measures distribution differences, not sensitivity.

## Regression checks

Run `./gradlew :app:testDebugUnitTest :app:assembleDebug` from the repository root with JDK 17 and the Android SDK. On Windows use `gradlew.bat`. The existing 2.0 debug binary will still use the old formula. The Room schema is unchanged. New results carry the rules version `visibility-2`; historic rows retain their own version and score.

On a test device, verify that Details scrolls through the category breakdown to the permission list. Compare the outgoing graph size with V. Repeat with one peer unclassified and check that the headline rate is unchanged. Scan again after a grant change and compare visibility separately from the permission flags.
