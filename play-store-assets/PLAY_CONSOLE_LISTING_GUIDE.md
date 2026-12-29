# TidyPay — Google Play Console Listing, Data Safety & Families Policy Guide (v1.2)

Use this ready-to-paste guide when setting up **TidyPay** for **Internal Testing**, **Closed Testing**, or **Production** in Google Play Console.

> **Before Your First Play Console Upload:**
> 1. **Permanent Application ID:** Replace the temporary AI Studio preview ID (`com.aistudio.tidypay.kqvmxr`) with your permanent reverse-domain ID (e.g. `-PTIDYPAY_APPLICATION_ID=uk.tidypay.app`) and match it in `app/google-services.json`. Once uploaded to Google Play, the package ID can never be changed.
> 2. **Play App Signing SHA-1 for Google Drive Backup:** Register your Google Play App Signing SHA-1 fingerprint (from Play Console → *App integrity*) in Google Cloud Console OAuth credentials so opt-in Google Drive backup works on Play-signed installs.
> 3. **Domain & Support Email:** Verify you own `tidypay.app` (`support@tidypay.app` and your HTTPS Privacy Policy URL) or update the contact email before submission.
> 4. **Release Shrinking:** `isMinifyEnabled = true` and `isShrinkResources = true` are enabled for `release` builds; test a signed release build end-to-end and upload `app/build/outputs/mapping/release/mapping.txt` with your AAB.
> 5. **UK Children's Code DPIA:** Complete and archive a formal Data Protection Impact Assessment (DPIA) aligned with the ICO Age Appropriate Design Code before relying on UK Children's Code compliance claims.
> 6. **Play Families Location Permission Check (Android ≤ 12):** `ACCESS_FINE_LOCATION` and `ACCESS_COARSE_LOCATION` are capped at `maxSdkVersion="32"` solely for Android Nearby Connections discovery on Android 12 and below. Confirm your Play Console Families declaration notes this (or raise `minSdk` to 33 to drop legacy location declarations completely).

---

## 1. Store Listing Copy

### App Name (Max 30 characters — 7 chars used)
```text
TidyPay
```

### Short Description (Max 80 characters — 78 chars used)
```text
Local-first family chore ledger with daily standards, goals, and offline sync.
```

### Full Description (Max 4,000 characters)
```text
TidyPay is a calm, local-first family chore and pocket-money ledger built for parents and children together.

Instead of handing out automatic weekly allowances or turning chores into a noisy game, TidyPay helps children earn pocket money through consistent Daily Standards and honest extra chores—all recorded in a private, on-device household ledger with zero ads and zero mandatory cloud accounts.

KEY FEATURES FOR FAMILIES

• Daily Standards Unlock Payouts
Set a weekly consistency target (such as 5 out of 7 days) across morning, afternoon, and evening habits. Once a child meets their Daily Standards, their completed chore earnings unlock cleanly on payday.

• Clear Three-Step Chore Flow
Extra household chores follow a transparent Start → In Progress → Completed workflow with optional photo verification picked safely via Android Photo Picker, giving parents simple one-tap approval inside Parent Admin HQ.

• Savings Goals & Family Perks
Children can set personal savings goals, allocate earnings into their Goal Zone, and browse parent-approved family perks and cashout requests—tracked cleanly as a family ledger without real banking or real-money transfers.

• UK School Calendar & Custom INSET Days
Select your UK nation or local council school calendar and add custom school INSET days. TidyPay automatically shows a Holiday Mode or INSET Day badge and hides school-only habits on days off.

• Local-First Privacy by Design
All household ledgers, habit streaks, and verification photos stay on your device by default. There are no ads, no third-party analytics trackers, and no subscription paywalls.

• Strictly Opt-In Backups
When you choose to back up your vault, you can either save a portable backup file directly to your phone or opt in to private Google Drive App Data backup using your own Google account.

• Offline Parent-to-Child Device Pairing
Pair a child's Android device locally using Android Nearby Connections to sync tasks, verification photos, balances, and remote device resets—without ever requiring your child to sign in to a Google account.

• PIN-Protected Parent Admin HQ
Parents manage children's profiles, chores, perks, payouts, school calendar settings, backups, and linked devices behind a 4-digit Parent PIN.

NOTE ON POCKET MONEY
TidyPay is a household ledger and pocket-money tracker. It does not connect to bank accounts, issue debit cards, process payments, or hold real money.

Support & Privacy Questions: support@tidypay.app
```

### Category, Tags & Contact Details
- **App or Game**: App
- **Category**: Parenting *(or Lifestyle)*
- **Developer Email**: `support@tidypay.app`
- **Privacy Policy URL**: Host `play-store-assets/PRIVACY_POLICY.md` at a public HTTPS URL (for example on GitHub Pages, your website, or a public web page) and paste that HTTPS URL in Play Console -> **App content** -> **Privacy policy**. *(Google Play requires a public HTTPS link in addition to the built-in in-app Privacy Policy viewer inside TidyPay's Admin HQ -> Data & Privacy.)*

### Release Notes for Testing (`versionName 1.0`, `versionCode 1`)
```text
Initial testing release of TidyPay:
• Local-first family chore and pocket-money ledger
• Daily Standards unlock system and 3-step chore workflow (Start → In Progress → Completed)
• Savings goals, family perks, and PIN-protected Parent Admin HQ
• UK nation & local council school calendars with custom INSET days
• Offline Nearby Connections parent-child sync and remote device reset
• Strictly opt-in Google Drive App Data backup and portable phone backup
• Built-in Privacy Policy viewer in Admin HQ -> Data & Privacy
```

---

## 2. Graphic Assets Ready for Upload

Both required Play Store graphics are prepared in `play-store-assets/` to exact Google Play Console specifications:

| Play Console Field | File | Exact Specs |
| :--- | :--- | :--- |
| **App icon** | `play-store-assets/app_icon_512x512.png` | `512 × 512 px`, 32-bit PNG, exact match to installed launcher icon |
| **Feature graphic** | `play-store-assets/feature_graphic_1024x500.png` | `1024 × 500 px`, 24-bit PNG (no transparency) |
| **Phone screenshots** | Capture 2–4 screenshots from the live preview/device | Recommended screens: (1) Home Dashboard, (2) Daily Standards, (3) Extra Jobs (`In Progress`), (4) Parent Admin HQ |

---

## 3. Google Play Data Safety Form Answers

Use these exact answers in Play Console -> **App content** -> **Data safety**:

| Question | Recommended Answer | Notes |
| :--- | :--- | :--- |
| **Does your app collect or share any of the required user data types?** | **No** *(local-first default)* — **Important nuance below** | By default, TidyPay stores 100% of data locally on-device and sends **zero** data to developer servers. If you keep opt-in Google Drive backup (`drive.appdata`) enabled, Google Play's Data Safety guidance generally treats user-initiated cloud backup to the user's own personal Google Drive account as **not collected by the developer** (see Google Play Data Safety exception for user-controlled personal cloud storage / end-to-end local transfer). Still, disclose clearly in your Privacy Policy (already included in `PRIVACY_POLICY.md`). |
| **Is all of the user data collected by your app encrypted in transit?** | *(Only shown if you answer Yes above)* **Yes** (HTTPS/TLS for opt-in Google Drive API) | Local Nearby sync also runs over encrypted Android Nearby Connections channels. |
| **Do you provide a way for users to request that their data is deleted?** | **Yes** (Users can delete any profile, record, Drive backup, or wipe the entire local vault directly inside Parent Admin HQ, or email `support@tidypay.app`) | No developer-hosted account database exists. |
| **Ads** | **No, my app does not contain ads** | Zero ad SDKs integrated. |
| **Third-party analytics / tracking SDKs** | **None** | No telemetry, crash-ad networks, or behavioral trackers. |
| **Independent security review** | Leave unchecked (not required) | — |

### Permissions Declaration Notes (If Asked During Review)
- `POST_NOTIFICATIONS` / `RECEIVE_BOOT_COMPLETED`: Used strictly for optional local morning/evening Daily Standards reminders and payday alerts.
- `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`, `NEARBY_WIFI_DEVICES` (all flagged `neverForLocation` on Android 12+/13+) and legacy `ACCESS_FINE_LOCATION` / `ACCESS_COARSE_LOCATION` (`maxSdkVersion="32"`): Required exclusively by Android's **Nearby Connections API** for offline peer-to-peer parent-child device pairing on Android 12 and below. TidyPay **never** reads, stores, or transmits GPS location. **Play Families note:** Apps declaring child audiences receive extra location-permission scrutiny; explain the `maxSdkVersion="32"` Nearby-only scope in Play Console review notes (or raise `minSdk` to 33 if you want zero legacy location permissions in the merged manifest).
- **Photo Selection**: Uses Android's zero-permission **Photo Picker** (`PickVisualMedia`)—no `READ_MEDIA_IMAGES` or `READ_EXTERNAL_STORAGE` permissions are requested.

---

## 4. Target Audience & Google Play Families Policy Form Answers

Use these answers in Play Console -> **App content** -> **Target audience and content**:

| Question | Exact Answer |
| :--- | :--- |
| **Target age groups** | Select **Parents / 18+** alongside children's age bands (**6–8**, **9–12**, **13–15**, **16–17** — or **Under 5** if desired) so it covers parents and children together. |
| **Could your store listing unintentionally appeal to children?** | **Yes** (Expected when targeting parents and children together in the Families Program). |
| **Does your app contain ads?** | **No**. |
| **Does your app include social features / chat / user-generated content shared publicly?** | **No**. All chore notes and verification photos remain strictly within the private family device(s). |
| **Does your app transmit personal information from children to third parties?** | **No**. Children never sign in to Google accounts; all child data stays on-device or syncs directly over offline local Nearby Connections to the parent's phone. |
| **Does your app use a parental gate / adult controls?** | **Yes**. Parent Admin HQ (settings, payouts, backups, device pairing, remote reset, and Privacy Policy) is protected behind a parent-configured 4-digit PIN. |
| **Does your app include in-app purchases or real-money transactions?** | **No**. All balances and payouts represent offline family pocket-money records tracked by parents. |
| **Teacher Approved Program** | Optional — you can leave unchecked for initial Internal/Closed testing. |

---

## 5. App Access Instructions for Play Console Reviewers

In Play Console -> **App content** -> **App access**, select **"All functionality in my app is available without any access restrictions"** (because TidyPay requires **no login account** and opens directly into the guided family onboarding wizard).

If you want to add an optional reviewer note, you can paste:
```text
TidyPay is a local-first family chore ledger with no account sign-in required.
1. Complete the quick 3-step onboarding wizard by entering any family name, choosing a 4-digit Parent PIN (for example 1234), and adding a child profile.
2. Tap the Parent Lock icon in the top bar and enter your chosen 4-digit PIN to inspect Parent Admin HQ, Data & Privacy, the built-in Privacy Policy viewer, School Calendar settings, and offline Nearby device pairing.
3. Optional Google Drive backup is strictly opt-in and never required to use any app feature.
```
