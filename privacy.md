# TidyPay Privacy Policy

**Effective Date:** December 27, 2026  
**App Name:** TidyPay  
**Contact Email:** [support@tidypay.app](mailto:support@tidypay.app)

TidyPay is built for parents and children together with a strict **local-first privacy commitment**. This Privacy Policy explains what information TidyPay handles, how it is stored, when optional backups or local device sync occur, and how families stay in complete control.

---

## 1. Local-First Family Vault

TidyPay operates as an on-device household ledger by default.

- **No TidyPay account is required** to use the app locally.
- **No developer-run marketing servers:** Household data stays on your device unless you explicitly opt in to **Cloud Household Sync** (Firebase Auth + Cloud Firestore) or **Google Drive App Data backup**.
- **Zero ads and zero trackers:** TidyPay contains no advertising SDKs, no behavioral profiling, and no third-party marketing analytics.

---

## 2. Information Stored Locally on Your Device

To provide the family chore and pocket-money ledger, TidyPay stores the following information **exclusively inside your device's local database and private app storage**:

- **Household Setup:** Family display name, salted/hashed 4–6 digit Admin HQ PIN, recovery code hash, payday schedule, Daily Standards weekly unlock target, and selected UK school calendar region / custom INSET dates.
- **Child Profiles:** First name or nickname, avatar colour, age-mode time windows, Daily Standards progress, streaks, chore history, savings goals, reward requests, and pocket-money ledger entries. *(TidyPay tracks offline family pocket-money records only and does not collect bank accounts, payment cards, or real-money credentials.)*
- **Optional Verification Photos:** If a child or parent attaches a photo to verify a completed chore or spot check, TidyPay uses the zero-permission Android Photo Picker so the app only accesses the specific photo chosen, storing it strictly in private on-device storage.

---

## 3. Strictly Opt-In Cloud Sync & Encrypted Backups (Parent Controlled)

Cloud sync and backup are **always off by default** and are never required to use TidyPay. Inside PIN-protected **Admin HQ → Devices & Sync**, parents may choose any combination of:

1. **Optional Cloud Household Sync (Firebase Auth + Cloud Firestore):** Sign in with Google via Android Credential Manager to sync chores, Daily Standards, Rewards, Available Balance (via append-only ledger transactions), and Standards History across multiple parents and child devices in real time. Offline persistence remains enabled so devices work seamlessly offline and sync on reconnect. Additional parents and children join using a short-lived (15-minute), single-use **high-entropy invite token or QR code**. Parent PIN hashes are isolated in parent-only documents, and verification photos stay local-only on device / Nearby Sync.
2. **Portable Backup to Your Phone (Optional AES-256-GCM Passphrase Encryption):** Export a backup file directly to your device storage (via Android's standard document picker) and restore it whenever needed. Parents can protect local backup files with a strong passphrase encrypted using AES-256-GCM (PBKDF2-HMAC-SHA256) so names and transaction history remain unreadable without the password.
3. **Opt-In Google Drive App Data Backup:** If a parent explicitly enables Google Drive backup and authorizes access, TidyPay requests only the narrow `drive.appdata` scope. This allows TidyPay to store and restore its backup file inside a hidden, app-specific folder in **your own personal Google Drive account**. TidyPay cannot read or access any other files in your Google Drive, and the developer has no access to your Google Drive backup. You can disable backup or delete the app data at any time.

---

## 4. Child-Scoped Offline Parent-to-Child Device Pairing (Nearby Connections)

For zero-account local syncing, TidyPay supports peer-to-peer device pairing using **Android Nearby Connections** so parents and children can sync tasks, verification photos, ledger balances, and remote device resets directly between nearby devices.

- **No child Google account needed locally:** Children's devices can stay fully offline and local-only using Nearby Sync. (Cloud Firestore real-time sync uses Google Sign-In via Credential Manager.)
- **Child-scoped privacy:** Paired child devices receive **only their own** profile, Daily Standards, chores, rewards, and transactions—never Parent PIN hashes, recovery code hashes, paired device lists, or sibling balances.
- **Direct local transfer:** Data moves directly between paired devices over local Wi-Fi / Bluetooth channels using a pairing verification token.
- **Remote Reset Control:** Parents can arm or trigger a remote reset from Admin HQ to wipe a linked child device's local TidyPay state.

---

## 5. Children's Privacy & Safe Design Principles

TidyPay is designed for parents and children to use together under parental supervision with children's privacy principles in mind:

- **High privacy by default:** Cloud sync and backup are off by default, and no profiling or behavioral tracking occurs.
- **Zero ads or social risks:** Children are never shown ads, third-party trackers, external social feeds, chat rooms, or in-app purchase prompts.
- **Parental gate:** Administrative controls—including approvals, cloud sync invites, backups, device pairing, school calendar settings, feedback, and data deletion—are protected behind a **parent-configured 4–6 digit PIN** in Admin HQ.

---

## 6. Device Permissions Explained

TidyPay requests only the minimum permissions necessary for features you choose to use:

- **Notifications (`POST_NOTIFICATIONS`):** Optional local reminders for morning/evening Daily Standards and payday alerts (using battery-friendly scheduling with no exact-alarm permission).
- **Nearby Wi-Fi & Bluetooth (`NEARBY_WIFI_DEVICES`, `BLUETOOTH_SCAN`, `BLUETOOTH_CONNECT`, `BLUETOOTH_ADVERTISE`, and legacy Android ≤ 12 location permission required by Android's Nearby API):** Used strictly to discover and sync with a nearby family device during offline pairing. TidyPay **never** reads, logs, or shares your physical GPS location (`neverForLocation` flag applied on Android 12+).
- **Internet (`INTERNET`):** Used only if a parent explicitly opts in to Cloud Firestore household sync or Google Drive App Data backup.
- **No broad storage access:** Photo selection uses Android's zero-permission Photo Picker.

---

## 7. Data Deletion & Your Rights

Because your data stays under your direct control:

- You can edit or delete individual child profiles, chores, Daily Standards, verification photos, or paired devices at any time inside **Admin HQ**.
- You can erase all local app data at any time via Android system settings (**App Info → Storage → Clear storage**) or by uninstalling TidyPay.
- If you opted in to Google Drive backup, you can remove the hidden TidyPay backup via your Google Drive settings (**Manage Apps → TidyPay → Delete hidden app data**).

---

## 8. Updates & Contact Us

If we make material updates to this Privacy Policy, we will update the Effective Date above and reflect the changes inside the in-app Privacy Policy viewer in **Admin HQ → Data & Privacy**.

For any privacy questions or support requests, please contact us at:

**Email:** [support@tidypay.app](mailto:support@tidypay.app)
