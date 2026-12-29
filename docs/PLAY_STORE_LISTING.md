# TidyPay — Google Play Store Listing & Console Kit (v1.2)

Everything below is formatted for direct copy-paste into Google Play Console, designed around Google Play Developer Program policies, the **Google Play Families Policy** (Mixed Audience: Parents + Children), and **UK Children's Code (Age Appropriate Design Code)** principles (complete a formal DPIA before making statutory compliance claims).

---

## 0. Mandatory Pre-Publish Checklist (Complete Before First Upload)

1. **Set a Permanent Application ID (Irreversible Once Uploaded):**
   - The AI Studio preview package ID (`com.aistudio.tidypay.kqvmxr`) should be replaced with your permanent reverse-domain ID (for example `uk.tidypay.app` or `app.tidypay.android`) **before** uploading your first AAB to Play Console.
   - Pass `-PTIDYPAY_APPLICATION_ID=uk.tidypay.app` in your release Gradle command (or update the fallback in `app/build.gradle.kts`) and register the matching Android package name in `app/google-services.json`.
2. **Register Google Play App Signing SHA-1 for Google Drive Backup:**
   - After enrolling in **Google Play App Signing**, copy the **App signing key certificate SHA-1** from Play Console → *Test and release* → *Setup* → *App integrity* and add it to your Android OAuth 2.0 client in Google Cloud Console. Without this SHA-1, opt-in Google Drive App Data backup will fail on Play-signed installs.
3. **Verify Support Email & Hosted Privacy Policy Domain:**
   - Confirm you own `tidypay.app` (used for `support@tidypay.app` and `https://tidypay.app/privacy-policy.html`) or replace the address across `strings.xml`, `ParentFeedbackSheet.kt`, `PrivacyPolicyDialog.kt`, and `docs/privacy-policy.html` before publishing.
4. **Release Shrinking Enabled & Tested:**
   - `app/build.gradle.kts` enables `isMinifyEnabled = true` and `isShrinkResources = true` with hardened R8 rules in `app/proguard-rules.pro`. Test a signed release build on real devices (including backups, Nearby sync, and migrations) and upload `mapping.txt` to Play Console alongside your signed AAB.
5. **Complete a UK Children's Code DPIA:**
   - TidyPay is built with high-privacy defaults (no ads, no trackers, no accounts, offline-first), but you should complete and archive a formal **Data Protection Impact Assessment (DPIA)** under the ICO Age Appropriate Design Code before relying on UK Children's Code compliance claims.
6. **Review Legacy Android ≤ 12 Location Permissions Under Play Families:**
   - `AndroidManifest.xml` declares `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` strictly capped at `android:maxSdkVersion="32"` solely for Google Play Services **Nearby Connections** discovery on Android 12 and below (Android 12+/13+ use `BLUETOOTH_SCAN` and `NEARBY_WIFI_DEVICES` with `neverForLocation`). Because apps declaring child audiences undergo stricter location-permission checks in Play review, explain this Nearby-only `maxSdkVersion="32"` usage in Play Console review notes (or raise `minSdk` to 33 if you want zero legacy location declarations).
7. **Complete Backend & Hardware Sign-Off:**
   - Walk through `docs/PRE_RELEASE_CHECKLIST.md` (rate-limited invite Cloud Function + Play Integrity App Check, 2-parent/1-child + TalkBack hardware tests, and release bundle hygiene check).

---

## 1. Store Listing Metadata

- **App Name (7 / 30 chars):**
  `TidyPay`

- **Short Description (78 / 80 chars):**
  `Calm family chore, daily habit & pocket money tracker. Local-first & ad-free.`

- **Category:** Parenting *(recommended for mixed family/parent-child discovery)*
- **Tags:** Parenting, Household, Chores, Pocket Money, Family Organiser

---

## 2. Full Description (Play Store)

> Copy-paste directly into **Main store listing → Full description** (approx. 2,250 / 4,000 chars):

TidyPay helps parents and children run calmer mornings, fairer chores, and practical pocket money routines together—without ads, subscriptions, accounts, or bank connections.

Built for shared family tablets and paired parent-child Android devices, TidyPay turns Daily Standards, extra chores, and savings goals into a clear household ledger that works completely offline.

**Daily Standards & Age-Appropriate Time Windows**
• Set up Morning, After-School/College, and Evening/Bedtime routines tailored to each child's age mode (Explorer, Junior, Teen) with parent-editable unlock times.
• Schedule chores and habits for every day, weekdays, weekends, or custom days like Mon/Wed/Fri.
• Built-in UK school holiday calendar and custom INSET days automatically switch to Holiday Mode during breaks, while Sick Day Streak Freeze protects streaks on unwell days.

**Fair Extra Jobs & Chore Rotation**
• Post extra jobs with clear rewards, checklists, timers, and optional before/after photo checks stored privately on your device via Android Photo Picker.
• Use automatic sibling rotation and the Fair Turn Spinner so everyone gets an equal turn without arguments.
• Kids can pitch new job or reward ideas from their view—every proposal waits in your PIN-protected Admin HQ Inbox where parents set the final price and approve or dismiss.

**Practical Pocket Money & Savings Goals**
• Track Spend, Save, and Give jars with automatic split rules, parent savings interest, goal matching bonuses, and shared family goals.
• Log real-world card purchases or cash gifts and tag spend by category (Snacks, Gaming, Books, Outings, Other) to review clear tabular spending breakdowns together.
• Run weekly allowance settle-ups manually during your Payday Ceremony, or opt in to Automatic Weekly Base Allowance with a 1-tap Undo window in Admin HQ.

**Private, Families-Safe & Local-First by Design**
• Works completely offline with on-device storage—no TidyPay account, no ads, no third-party analytics, no profiling, and no real bank or card links.
• All parent controls, approval queues, backups, and device pairing stay behind your salted, hashed 4–6 digit Admin HQ PIN.
• Optional offline Nearby Connections sync keeps a child's device updated over home Wi-Fi/Bluetooth using child-scoped data (never sending PIN hashes or sibling balances), alongside optional AES-256-GCM passphrase-encrypted local file backups or private parent-owned Google Drive App Data backups.

---

## 3. Google Play Console Declarations Cheat-Sheet (Families Policy Aligned)

| Console Section | Recommended Selection | Notes |
| --- | --- | --- |
| **Target Audience & Content** | **Parents / 18+ AND Children's age groups (6–8, 9–12, 13–15, 16–17; optionally 5 & under)** | Honestly declare a mixed family audience. Because TidyPay has child screens, Kid-Device Lockdown, and family-friendly artwork, claiming "18+ only / Appeals to children: No" risks Google Play rejection. |
| **Appeals to Children?** | **Yes** | Compliant with Google Play Families Policy: zero ads, zero third-party trackers/analytics SDKs, zero public social/chat, zero IAP, zero child accounts, and PIN-gated parental controls. |
| **UK Children's Code (AADC)** | **Designed around AADC principles (complete DPIA before launch)** | High-privacy defaults (cloud backup OFF, analytics NONE, geolocation NONE, child-scoped Nearby sync, minimal data stored on-device only). Complete a formal ICO DPIA before relying on statutory compliance claims. |
| **Data Safety — Collects or shares user data?** | **No** | All household data stays in private on-device Room storage; optional Google Drive backup writes only to the parent's own hidden `drive.appdata` folder (user-controlled personal cloud storage). |
| **Ads** | **No, my app does not contain ads** | Zero ad SDKs integrated; `AD_ID` permission is not requested. |
| **Financial Features** | **Does not provide financial services / real-money transactions** | TidyPay is an offline family pocket-money ledger only; never connects to banks, payment cards, or real-money transfers. |
| **Permissions** | Notifications (`POST_NOTIFICATIONS`), Nearby Wi-Fi/Bluetooth (`neverForLocation` on Android 12+/13+, legacy Android ≤ 12 `maxSdkVersion="32"` Nearby discovery only), Android Photo Picker (zero storage permissions) | No `READ_EXTERNAL_STORAGE`, `READ_MEDIA_IMAGES`, `ACCESS_BACKGROUND_LOCATION`, `SCHEDULE_EXACT_ALARM`, or GPS tracking. Review Play Families notes for `maxSdkVersion="32"` Nearby location permission prior to submission. |
| **Privacy Policy URL** | Host `/docs/privacy-policy.html` at a verified public HTTPS URL | Must be publicly accessible over HTTPS with no login wall and match the in-app Privacy Policy viewer. |

---

## 4. v1.2 Release Notes

```text
TidyPay v1.2
• Simple Mode enabled by default for new families with a 1-tap switch to Full Mode in Onboarding & Household Settings.
• Shared-tablet security notice when Biometric Unlock is enabled for Admin HQ.
• Sick Day Streak Freeze and Grounded Mode toggles in Parent Audit.
• Per-child Morning, After-School/College, and Evening/Bedtime time windows with Holiday Mode awareness.
• Hardened offline parent-child Nearby sync with deterministic Daily Standards earning IDs, weekly cap enforcement, Auto-Payday undo tombstones, and child-scoped privacy snapshots.
• Optional AES-256-GCM passphrase-encrypted local vault backup & restore.
• Improved large-text accessibility layouts and organized Household Settings categories in Parent Mode.
```

## 5. 14-Day Closed Test Checklist (Personal Developer Accounts)

1. Build a release-shrunk signed **AAB** with your permanent `applicationId` and upload to **Testing → Closed testing** along with `mapping.txt`.
2. Verify the Play App Signing SHA-1 is registered in Google Cloud Console before testing Google Drive backup on Play-signed devices.
3. Invite **15–20 parent testers** so dropouts don't reset the 14-day timer.
4. Keep the closed test active for **14 continuous days** before applying for Production access.
