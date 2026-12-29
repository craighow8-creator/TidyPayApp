# TidyPay Optional End-to-End Encrypted Co-Parent Cloud Sync
**Technical Architecture & Security Specification (v1.1 Draft)**

> **Implementation Scope Notice:** This document is a standalone architectural specification only. TidyPay's local-first baseline (on-device Room SQLite, local Nearby Connections co-parent sync, and manual Google Drive vault backups) remains the sole active persistence layer in v1.1. No cloud sync endpoints, background cloud daemons, or UI toggles are enabled until this specification passes an independent security review.

---

## 1. Design Principles & Non-Goals

### Core Guarantees
1. **Local-First Default Baseline:** Offline-only households experience zero behavioral, performance, or UI changes. Room remains the single source of truth; the app launches, settles paydays, approves chores, and tracks savings with zero network dependency.
2. **Zero-Knowledge Server Architecture:** Any optional relay server sees only opaque, authenticated ciphertext envelopes, opaque household room hashes, and opaque monotonic sequence numbers. **Zero plaintext child names, avatars, balances, allowances, chore titles, ledger entries, perk proposals, or proof photos ever exist on any server.**
3. **Zero Telemetry & Zero Advertising Identifiers:** The sync protocol emits no analytics, crash beacons containing PII, device advertising IDs, or cross-household correlation graphs.
4. **Explicit Parent Opt-In:** Cloud sync is disabled by default (`OFF`), gated exclusively behind Admin HQ (18+ Parents-Only PIN gate), and requires an explicit multi-step consent screen explaining exactly what encrypted payloads leave the device.
5. **Zero Regression to Local Tools:** Nearby Connections peer sync and manual JSON Vault export/import remain fully functional regardless of whether cloud sync is enabled or disabled.

### Explicit Non-Goals
- No child-facing accounts, child login flows, or direct child cloud access.
- No server-side financial computation, server-side search, or plaintext push notifications (push wake-ups use silent opaque data ticks only; notification copy is rendered locally after decryption).
- No third-party social login dependency required for cryptographic key custody (encryption keys never leave parent devices).

---

## 2. Threat Model

| Adversary | Capabilities | Mitigation |
| --- | --- | --- |
| **Compromised Relay Server / Cloud Storage Admin** | Full read/write access to stored envelopes, metadata, and TLS termination | All payloads encrypted client-side with AES-256-GCM using a key derived strictly from the parent pairing secret. AAD binds `(roomId, opId, entityType, schemaVersion)` to prevent envelope swapping or replay across rooms. |
| **Network Eavesdropper / MITM** | Passive traffic capture or active packet injection | TLS 1.3 transport + end-to-end AEAD authentication tag (`128-bit`) verified before any deserialization. |
| **Lost or Stolen Co-Parent Device** | Physical access to device storage or unlocked app | Keys stored in Android Keystore (`StrongBox` / TEE-backed wrapping key) + Admin HQ PIN gate. Remaining parent can execute **1-Tap Device Revocation & Key Rotation** to invalidate the lost device's transport token and rotate the Family Master Key (FMK). |
| **Malicious Rollback / Truncation by Relay** | Server omits recent operations or replays stale snapshots | Each operation carries a parent-signed or MAC-chained previous-head digest (`prevHeadHash`) per device stream; clients detect gaps or forks and surface an explicit warning in Admin HQ. |
| **Concurrent Offline Edits (Split-Brain)** | Parent A and Parent B approve chores or log card spend while offline | Deterministic CRDT / append-only ledger merge protocol with Hybrid Logical Clocks (HLC) and idempotent settlement keys (Section 4). |

---

## 3. Zero-Knowledge Key Hierarchy & Envelope Format

### 3.1 Family Pairing Code & Key Derivation
When Parent A opts into Co-Parent Cloud Sync inside Admin HQ:
1. Parent A generates **256 bits of CSPRNG entropy** (`SecureRandom`) encoded as a human-verifiable pairing code (e.g., 16-character Crockford Base32 groups + QR code payload with a 16-bit checksum) and a random 128-bit `householdSalt`.
2. Both Parent A and Parent B (after scanning the QR or entering the pairing code out-of-band) derive the **Family Master Key (`FMK`, 256-bit)** locally:
   - **Primary KDF:** `Argon2id` (`m = 64 MiB`, `t = 3`, `p = 2`, `salt = householdSalt`).
   - **Low-memory fallback (API/RAM constrained):** `PBKDF2-HMAC-SHA256` (`600,000` iterations, `salt = householdSalt`), encoded in envelope header `kdfId`.
3. Using `HKDF-SHA256(ikm = FMK, salt = householdSalt, info = ...)`, each device derives strictly separated domain subkeys:
   - `K_enc` (`info = "tidypay-v1-record-enc"`): 256-bit key for encrypting operation and snapshot envelopes.
   - `K_blob` (`info = "tidypay-v1-photo-blob"`): 256-bit key for encrypting optional proof-photo chunks.
   - `K_auth` (`info = "tidypay-v1-relay-auth"`): 256-bit key used to compute an opaque `roomId = Base64Url(HMAC-SHA256(K_auth, "room-id"))` and per-request bearer proofs without revealing `FMK` to the relay.
4. Derived keys are wrapped by an Android Keystore AES-256-GCM master key (hardware-backed when available) and never written in plaintext to disk, logs, SharedPreferences, or Room.

### 3.2 Ciphertext Envelope Schema
Every synced mutation is serialized as canonical UTF-8 JSON (matching `VaultSnapshotSerializer` schema conventions), compressed (optional, fixed-padding buckets to reduce length leakage), and encrypted using **AES-256-GCM** with a fresh CSPRNG **96-bit nonce (`iv`)**:

```json
{
  "envelopeVersion": 1,
  "keyEpoch": 1,
  "roomId": "<opaque-base64url-hmac>",
  "opId": "<uuid-v7>",
  "deviceId": "<random-per-install-uuid>",
  "hlc": "1766674400000:0001:<deviceIdShort>",
  "entityType": "LEDGER_TX | CHORE | STANDARD | REWARD | PERK_PROPOSAL | SETTINGS",
  "iv": "<12-byte-base64>",
  "ciphertext": "<aes-256-gcm-ciphertext-and-16-byte-tag-base64>",
  "aadMeta": {
    "schemaVersion": 11,
    "prevDeviceSeq": 42
  }
}
```

- **Additional Authenticated Data (AAD):** `canonicalBytes(envelopeVersion || keyEpoch || roomId || opId || deviceId || hlc || entityType || schemaVersion || prevDeviceSeq)`.
- Any tampering with sequence numbers, entity type, or room binding causes GCM authentication failure before JSON parsing.

### 3.3 Proof Photo Media Blobs (Optional)
- Proof photos remain local-only by default. If parents explicitly enable encrypted photo sync, each JPEG is padded to 16 KiB boundaries, encrypted with a per-file random 256-bit content key (`CEK`), and the `CEK` + SHA-256 content hash are embedded inside the encrypted `CHORE` operation envelope. The relay stores only opaque encrypted blobs with a 30-day TTL after chore settlement.

---

## 4. Deterministic Conflict-Resolution Protocol

Financial integrity is the highest priority: two parents tapping **Approve** or **Payday** while offline must never double-credit a child's wallet or silently drop an IRL card spend.

### 4.1 Hybrid Logical Clocks (HLC)
Every device maintains an HLC tuple `(physicalMs, logicalCounter, deviceId)`:
- Tolerates mobile clock skew while preserving causal ordering (`a -> b => HLC(a) < HLC(b)`).
- Strict total ordering breaks ties deterministically by lexicographical `deviceId`.

### 4.2 Entity-Specific Merge Rules

| Domain Entity | Sync Representation | Conflict Resolution Rule |
| --- | --- | --- |
| **Wallet Transactions & Balances** (`wallet_transactions`, child Spend/Save/Give/IOU jars) | **Append-only immutable Operation Log (G-Set CRDT)** | Transactions are never overwritten. Each transaction carries a deterministic `idempotencyKey`. Balances are derived (or verified) deterministically by replaying the sorted, deduplicated ledger log + explicit `UNDO` compensating entries. Concurrent IRL card spends by Parent A and Parent B both survive without lost updates. |
| **Payday & Auto-Payday Settlements** | **Idempotent Period Key** (`payday:<childId>:<isoWeek>`) | If Parent A and Parent B both settle payday (manual or Auto-Payday) for the same child in the same ISO week while offline, the merge engine keeps the earliest HLC settlement and marks the duplicate operation as `NOOP_DEDUPED`, preventing double payouts. |
| **Chore Approvals & Reward Redemptions** | **Single-Winner State Machine + Idempotent Payout Key** (`chore_approve:<choreId>:<cycleId>`) | If both parents tap Approve offline on the same submitted chore, the earlier HLC approval commits the reward transaction; the second approval sees the state is already `APPROVED` for that cycle and becomes a no-op. If one parent taps Approve and the other taps Send Back concurrently, **Send Back** wins only if its HLC is newer and automatically emits a compensating reversal transaction if a payout already ran locally, surfacing a conflict notice in Admin HQ Inbox. |
| **Perk Proposals** (`perk_proposals`) | **State Lattice** (`PENDING` -> `APPROVED` / `DISMISSED`) | Terminal states (`APPROVED`, `DISMISSED`) dominate `PENDING`. If both parents approve the same proposal offline, deterministic reward ID `reward_from_proposal_<proposalId>` deduplicates the created `Reward` row and LWW-HLC picks the final edited cost. |
| **Mutable Catalog & Settings** (`family_settings`, `children` profile metadata, `daily_standards`, `chore_jobs` definitions, `rewards`) | **Field-Level LWW-Element-Set (HLC)** | Each mutable field stores its last-modified HLC; non-overlapping edits (e.g., Parent A updates `activeDaysMask`, Parent B updates `rewardCents`) merge cleanly without overwriting each other. Deletions emit explicit tombstones (`deletedAtHlc`) retained for 90 days before compaction. |

### 4.3 Compaction & Cold-Start Snapshots
- Every 250 operations (or 30 days), the active leader device may publish an encrypted **Checkpoint Snapshot** (identical in structure to `VaultSnapshotSerializer` v11+) encrypted under the current `keyEpoch`, allowing newly paired devices to hydrate in O(1) snapshot + tail ops rather than replaying years of history.

---

## 5. Explicit Opt-In Consent UX & Lifecycle

### 5.1 Onboarding & Consent Gate (Admin HQ Only)
1. Accessible exclusively via **Admin HQ -> Overflow Menu -> Household Settings -> Co-Parent Cloud Sync (Optional)**.
2. Displays a clear, plain-language **Privacy & Encryption Summary** before enabling:
   - What stays on-device: encryption keys, PIN, unencrypted photos.
   - What leaves the device: end-to-end encrypted data envelopes only.
   - What happens if you turn it off: cloud relay envelopes are deleted immediately; local data on all devices stays intact.
3. Requires explicit confirmation toggle ("I understand my family pairing code is the only key to decrypt synced data") and PIN verification.
4. **Zero Impact on Kids:** Child screens never show cloud sync status, login prompts, errors, or settings.

### 5.2 Device Revocation & Key Rotation
When a co-parent device is lost, replaced, or unlinked:
1. Parent A opens **Paired Devices** inside Admin HQ and taps **Revoke Device**.
2. Parent A generates a fresh `FMK_new` (`keyEpoch = current + 1`) locally, re-encrypts a fresh Checkpoint Snapshot under `FMK_new`, uploads it, and issues a signed relay revoke call removing the old device's transport token.
3. Remaining authorized co-parent devices re-pair via the new QR code / pairing code. The revoked device cannot decrypt any future `keyEpoch` envelopes and its relay token is rejected with HTTP `401`.

### 5.3 Offline Fallback & Failure Handling
- Network failures, server outages, or expired auth tokens never block local Room writes.
- Unsynced encrypted operations queue in a local Room outbox table (`sync_outbox`) and flush opportunistically via `WorkManager` (`NetworkType.CONNECTED`) with exponential backoff.
- Parents can disable Cloud Sync at any time to return immediately to pure local-only mode with zero data loss.

---

## 6. Verification Checklist (Required Before Future Implementation)

Before any v1.2+ implementation merges:
- [ ] Cryptographic unit tests verifying AES-256-GCM AAD tamper rejection, unique 96-bit IVs, and Argon2id/HKDF test vectors.
- [ ] Property-based / fuzz merge tests proving commutativity, associativity, and idempotency across 1,000+ randomized offline split-brain schedules (concurrent paydays, concurrent chore approvals, concurrent IRL card spend).
- [ ] Zero-plaintext wire audit asserting no child name, balance, category, or chore title appears in any serialized network payload or HTTP header.
- [ ] Cold-start offline test verifying 100% feature parity when airplane mode is active and Cloud Sync is `OFF`.

---

## 7. Cloud Sync Invite Hardening & Remaining Backend Requirements

For the Firebase Cloud Sync pairing path (`/invites/{code}`):
- **Client & Firestore Rules (Implemented):** Newly issued invites use 24-character CSPRNG tokens (`InviteTokenPolicy`, ~140.6 bits of entropy) across both QR payloads and `tidypay://join/<token>` share links. Firestore rules reject creating new guessable 6-digit codes, require single-use redemption, and enforce strict 15-minute (+1-minute clock-skew) expiry bounds.
- **Remaining Backend Hardening (Requires Cloud Functions + App Check Deployment):**
  1. **Rate-Limited Cloud Function Redemption:** Deploy an authenticated callable Cloud Function (`redeemHouseholdInvite`) with per-UID / per-IP rate limiting and exponential backoff, and tighten `/invites/{code}` `allow get` in `firestore.rules` to `isHouseholdParent(existing().householdId)` only.
  2. **Firebase App Check:** Enforce Play Integrity App Check across Firestore and Cloud Functions to block automated unverified probing of `/invites/{code}`.
