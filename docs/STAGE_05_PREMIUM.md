# Stage 05: SPY Premium — Remove Ads

**Status:** implementation plan, not a released entitlement. Baseline: draft PR #1 at `93448fe249b7c445fb0570703b81f906e4990c24`. Stage 04’s offline smoke is green; a genuine online test-ad run is a separate gate.

## Product contract

- Offer one Google Play **non-consumable**, proposed product ID `spy_remove_ads`. No subscription, trial, ads-for-rewards, or paywall during a round. Both modes, all 23 existing packs, custom words, player settings and offline play stay free.
- Put **Remove Ads** and **Restore purchases** in Settings. Display the Play-provided formatted price and currency for the selected eligible one-time offer, never a hard-coded price. Hide buying on web or show unavailable when Play/product lookup is unavailable; do not claim purchase success. Cancel should return to Settings without changing access.
- Stage 04's gate consumes derived ad eligibility; keep purchase verification and the game independent. Never stash a premium flag in `spy_settings` or trust browser storage. A purchase error must not interrupt a round.

## Implementation boundary

1. Add a native Android Capacitor bridge using a currently supported Google Play Billing library (8 or newer per the published table; prefer v9 if compatible). Keep Play tokens out of the WebView and logs. Query product details and purchases at connection, on foreground return, and on explicit Restore; model loading, unavailable, pending, verified, rejected/canceled, and revoked separately.
2. Verify through an authenticated/minimally scoped backend using Google Play Developer API `purchases.productsv2.getproductpurchasev2`; validate the configured package and SKU, verify PURCHASED, and use token-based idempotency. Product tokens are sensitive: do not echo them to the UI. Return only the entitlement decision to the client. Play Integrity may supplement verification; it is not proof of ownership. After granting persistently, acknowledge the non-consumable idempotently (never consume), within Google’s three-day window from PURCHASED. Process refund/revocation updates and revalidate on restore. No entitlement for pending, canceled or failed verification.
3. On the same install, hold the last verified entitlement in native cache during offline starts. Never load ads offline and never gate gameplay on billing reachability. On an online start with verification unresolved (including temporary backend failure), do not show ads to a previously verified owner; retry silently. If reconciliation confirms refund or revocation, remove ad suppression at a safe break. A new install or device needs the purchasing Google account and network to restore; no invented ownership or sign-in requirement for free play.

## Acceptance matrix

| Case | Evidence required |
| --- | --- |
| Free flow and offline cold start | Both modes still start and finish offline; settings persist; no network dependency or ad attempt offline. Existing Android smoke must stay green. |
| Offer unavailable, wrong store, or web | No actionable fake checkout and no invented price; Restore explains availability. |
| Fresh success, repeat callback, already-owned | Play license-tester transaction; Google price shown, verified purchase acknowledged once, no duplicate grant, no interstitial after an eligible round. |
| Pending → paid or canceled | No early grant/ack, cancel unchanged, paid only after verification; use Play test instruments. |
| Restore, reinstall, second device | Verified existing owner restores online on same Play account without another purchase; different account without purchase does not unlock. |
| Offline or verification failure | Last verified owner stays ad-free; neither unknown nor errors grant new access; game remains usable. |
| Refund/revoke and service retry | Verified revocation updates access without interruption; duplicate notifications do not restore it; no purchase tokens in logs. |
| Release safety | Exact revision Android tests, signed internal-track AAB using correct key, no test SKU/config shortcuts in production, no real purchase in QA. |

## Play Console facts the owner must verify

- Existing listing package is `com.quantumLimited.SPY`. Check **App integrity** for Play App Signing enrollment and the app-signing and upload certificate SHA-256 fingerprints. Identify which role the exposed keystore had; do not reuse it, add it to CI, or reset any key without approval. If it was the upload key and Play App Signing is enabled, request upload-key reset. A compromised app-signing key is a different recovery/upgrade path and must be assessed before proceeding.
- Find the highest `versionCode` already uploaded across tracks. Repo currently says `1`; do not infer the Console value. The release build must have a higher valid code and use the verified upload key.
- Confirm merchant/payments profile and eligible availability; choose price and markets, create and activate the approved one-time product/option, add an internal-track build and license tester accounts. Configure restricted Developer API access and purchase notifications without committing credentials. Confirm policy disclosures for both ads and billing (privacy policy, Data safety and ads declaration) before publication.
- No live ad IDs, purchase, signing changes, paid activation or publication are authorized by this document. Keep Step 05 behind the test/release gates until Stage 04’s online ad evidence is complete.

## Official references

- [Play Billing integration](https://developer.android.com/google/play/billing/integrate)
- [One-time purchase lifecycle](https://developer.android.com/google/play/billing/lifecycle/one-time)
- [Billing security](https://developer.android.com/google/play/billing/security)
- [Billing library deprecation](https://developer.android.com/google/play/billing/deprecation-faq)
- [Test Play Billing](https://developer.android.com/google/play/billing/test)
- [Play App Signing](https://support.google.com/googleplay/android-developer/answer/9842756?hl=en)
