# TidyPay Pre-Release Backend & Device Sign-Off Checklist

Use this sign-off checklist alongside `docs/PLAY_STORE_LISTING.md` before promoting a signed release AAB to Google Play **Production** (or enabling Cloud Sync for external families).

---

## 1. Backend Hardening Requirements (Cloud Sync)

Client-side token entropy (`InviteTokenPolicy`: 24-char CSPRNG Base58 tokens, ~140.6 bits of entropy) and `firestore.rules` schema/TTL checks (`<= 16m`, single-use `redeemed == false`, non-positive child transaction bounds, `screenTimeMinutes` in `0..1440`) are implemented and covered by `firestore.test.js`. Before wide public Cloud Sync rollout, deploy these server-side controls:

- [ ] **Rate-Limited Invite Redemption Cloud Function (`redeemHouseholdInvite`):**
  - Move invite lookup and atomic membership provisioning behind an authenticated HTTPS Callable Cloud Function with per-UID / per-IP rate limiting and exponential backoff.
  - Once `redeemHouseholdInvite` is live, update `/invites/{code}` in `firestore.rules` so `allow get` is restricted to `isHouseholdParent(existing().householdId)` only (blocking direct client probing of `/invites/{code}`).
- [ ] **Firebase App Check (Play Integrity):**
  - Enable **Play Integrity** in Firebase Console → *App Check* for your final `applicationId` (matching Play App Signing SHA-256) and register the release Play Integrity provider.
  - Enforce App Check across **Cloud Firestore** and **Cloud Functions** after closed-testing token verification succeeds.
- [ ] **Deploy Verified Firestore Rules:**
  - Confirm `firebase-blueprint.json`, `firestore.rules`, and `firestore.test.js` pass all emulator rules tests (`FIRESTORE_EMULATOR_HOST="127.0.0.1:8085" node --test firestore.test.js`) and deploy `firestore.rules` to the target Firebase project.
- [ ] **Cross-Device Parent Completion Push Backend (FCM Cloud Function):**
  - Enable **Firebase Cloud Messaging (FCM)** in Firebase Console for the production project and add the `firebase-messaging` client token registration call feeding `CloudHouseholdSyncEngine.registerPushToken(...)` (writing to `households/{hid}/pushTokens/{deviceId}` with `role == "parent"` and `approvalAlertsEnabled`).
  - Deploy an `onDocumentUpdated` Cloud Function (`onChildCompletionWrite`) watching:
    - `households/{hid}/standards/{stdId}` when `completedToday` transitions `false -> true` (and `auditStatus != "FAILED"`).
    - `households/{hid}/chores/{choreId}` when `status` transitions to `"AWAITING_APPROVAL"`.
  - Query `households/{hid}/pushTokens` where `role == "parent"` and `approvalAlertsEnabled == true`, send high-priority FCM multicast alerts summarizing the child and completed task, and prune invalid/unregistered tokens (`messaging/registration-token-not-registered`).
  - Enforce **Play Integrity App Check** on the push function and keep `auditPhotos` thumbnail payloads bounded (`<= 88,000` base64 chars JPEG) with owner/parent write restrictions and per-child read isolation.
- [ ] **Child-Directed Push Alerts (FCM Cloud Function `onParentActionWrite`):**
  - Target query: `households/{hid}/pushTokens` where `role == "child"` and `linkedChildId == targetChildId` (pruning `messaging/registration-token-not-registered` tokens).
  - Watch Firestore document transitions:
    - `households/{hid}/standards/{stdId}`:
      - `auditStatus` transitions to `"FAILED"` → `alertKind = "audit_failed"`, `itemType = "standard"`, `itemId = stdId`.
      - `flaggedNote` changes to non-blank (while `auditStatus != "FAILED"`) → `alertKind = "sent_back"`, `itemType = "standard"`, `itemId = stdId`.
      - `requiresPhotoProof` transitions `false -> true` → `alertKind = "proof_requested"`, `itemType = "standard"`, `itemId = stdId`.
      - `verifiedByParent` transitions `false -> true` (while `auditStatus != "FAILED"`) → `alertKind = "sign_off"`, `itemType = "standard"`, `itemId = stdId`.
    - `households/{hid}/chores/{choreId}`:
      - `auditStatus` transitions to `"FAILED"` → `alertKind = "audit_failed"`, `itemType = "chore"`, `itemId = choreId`.
      - `rejectedReason` changes to non-blank (while `auditStatus != "FAILED"`) → `alertKind = "sent_back"`, `itemType = "chore"`, `itemId = choreId`.
      - `requiresPhotoProof` transitions `false -> true` → `alertKind = "proof_requested"`, `itemType = "chore"`, `itemId = choreId`.
      - `status` transitions `"AWAITING_APPROVAL" -> "APPROVED"` → `alertKind = "reward_approved"`, `itemType = "chore"`, `itemId = choreId`.
    - `households/{hid}/transactions/{txId}`:
      - `type == "REDEEM_REWARD"` and `status` transitions `"PENDING_FULFILLMENT" -> "COMPLETED"` (or `"FULFILLED"`) → `alertKind = "reward_approved"`, `itemType = "reward"`, `itemId = rewardId || txId`.
  - Exact FCM `data` payload keys (matching `TidyPayWidgetDeepLink` extras consumed by `MainActivity.extractWidgetNav`):
    - `destination`: `"home"`
    - `childId`: `targetChildId`
    - `itemType`: `"standard" | "chore" | "reward"`
    - `itemId`: document ID to highlight/open (e.g., `stdId`, `choreId`, or `rewardId`)
    - `alertKind`: `"audit_failed" | "sent_back" | "proof_requested" | "sign_off" | "reward_approved"`
    - `title`: short headline (e.g., `"Action Needed: Make Bed"`, `"Photo Proof Requested"`, `"Evening Sign-Off Complete"`)
    - `body`: concise child-friendly explanation matching `SmartReminderEngine.buildChild*Alert(...)`

---

## 2. Real-Hardware & TalkBack Sign-Off Checks

Test a signed, R8-shrunk release build (`isMinifyEnabled = true`, `isShrinkResources = true`) on physical Android devices (at least two parent devices and one child device) plus TalkBack / Display size settings:

- [ ] **Check 1 — Two Parents + Co-Parent Local PIN Isolation & Stale-Data Wipe:**
  1. Parent A creates a household, enables Cloud Sync, sets Parent PIN `1234`, and generates a co-parent invite QR / link (`tidypay://join/...`).
  2. Parent B has pre-existing local data and local Parent PIN `5678`, then joins via Parent A's invite.
  3. **Verify:** Parent B's stale pre-join local children/standards/chores/ledger are wiped and replaced cleanly with the cloud household, Parent B's Admin HQ PIN remains `5678` (never overwritten by Parent A's `parentPrivate` hash), and changing Parent A's PIN does not alter Parent B's local PIN.
  4. Both Parent A and Parent B tap **Approve** on the same chore and complete **Daily Standards**; confirm only one payout transaction is minted (deterministic `LedgerTransactionIds`, zero double-pay).
- [ ] **Check 2 — Offline >40 Transactions Catch-Up + Active Screen-Time Timer:**
  1. Linked child device goes offline (Airplane Mode), completes >40 spend/transfer/reward actions (including a `£0.00` screen-time reward and a `SCREEN_TIME_USED` session), and leaves an **active countdown timer** running.
  2. Bring child device and Parent A back online.
  3. **Verify:** Parent A settles all >40 child transactions (`childTxSettlements` created once per tx), `screenTimeMinutes` credits/deducts using structured `WalletTransaction.screenTimeMinutes`, zero balances drift/snap back, and the child's active timer (`activeScreenSessionLabel`, remaining seconds) continues smoothly without being clobbered by parent settlement writes.
- [ ] **Check 3 — Signed-Out `DangerZoneCard`, 200% Font Scaling & TalkBack Traversal:**
  1. Sign out of Google on a previously linked owner device, unlock **Admin HQ → Household Settings**, and inspect `DangerZoneCard`.
  2. **Verify:** Reset/wipe CTA clearly shows **Sign In Required Before Reset** (`reset_sign_in_required_banner`) and keeps `confirm_reset_all_data_button` disabled until Google sign-in is restored (preventing orphaned local wipes).
  3. Enable **Display → Font size 200% + Display size Large** and **TalkBack**:
     - Verify Admin HQ, `CashoutAndVoucherCard`, `SharedFamilyGoalCard`, and `RewardsShopScreen` have zero text clipping, >= `48.dp` touch targets, and clear spoken focus order.
     - Verify a child with Vault-unlocked cash (`balancePence >= £5`) but low `pointsBalance` hears clear amber guidance (`"Needs ... pts ... Vault interest and match bonuses are cash-only"`) instead of unexplained disabled buttons, while `£0.00` (`0 pts`) rewards remain enabled and announce `"Claim ... (£0.00)?"`.

---

## 3. Release Packaging Hygiene & Build Verification

- [ ] **Artifacts & Marketing Assets Excluded from APK/AAB:**
  - Verified `.aistudio/` workspace artifacts, `.build-outputs/`, `docs/`, `play-store-assets/`, `public/`, and root markdown files reside outside `app/src/main/` and are never packaged into release `.apk` or `.aab` outputs (`app/build.gradle.kts` uses standard `app/src/main` source sets).
  - Verified `app/src/main/res/` contains only required runtime launcher icons (`mipmap-*`) and bundled brand artwork (`tidypay_logo.png`, `tidypay_logo_adaptive.png`, `tidypay_banner.png`) — zero test screenshots or `.aistudio` assets.
  - Before final Play Store upload, inspect the built bundle (`build/outputs/bundle/release/app-release.aab`) via BundleTool or Android Studio **Analyze APK** to confirm zero stray `.aistudio`, `docs/`, or screenshot files exist in the archive.
- [ ] **Release Config Checks:**
  - Set permanent reverse-domain `-PTIDYPAY_APPLICATION_ID=...` matching `app/google-services.json`.
  - Confirm **Play App Signing** SHA-1 is registered in Google Cloud Console for Drive AppData backup and Credential Manager Google Sign-In.
  - Upload `app/build/outputs/mapping/release/mapping.txt` alongside the signed AAB.
