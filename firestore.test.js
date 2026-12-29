const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const PARENT_1 = "parent_uid_1";
const PARENT_2 = "parent_uid_2";
const CHILD_UID = "child_uid_1";
const OUTSIDER = "outsider_uid_9";
const HID = "hh_test_001";
const CHILD_ID = "child_maya";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

const pastTs = () => new Date(Date.now() - 5000);
const futureTs = (ms = 900000) => new Date(Date.now() + ms);

async function seedHousehold(withSecondParent = false, withChild = false) {
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    const now = pastTs();
    await db.doc(`households/${HID}`).set({
      familyName: "The Taylor Family",
      ownerUid: PARENT_1,
      currencySymbol: "£",
      pointsPerPound: 100,
      weeklyBudgetPence: 2000,
      standardsUnlockDays: 5,
      payoutSchedule: "WEEKLY_FRIDAY",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/members/${PARENT_1}`).set({
      uid: PARENT_1,
      role: "parent",
      linkedChildId: "",
      displayName: "Mum",
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/parentPrivate/security`).set({
      pinHash: "hash_abc",
      pinSalt: "salt_xyz",
      updatedAt: now,
    });
    await db.doc(`households/${HID}/children/${CHILD_ID}`).set({
      name: "Maya",
      initial: "M",
      avatarColorHex: "#4F46E5",
      balancePence: 0,
      pointsBalance: 0,
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/standards/std_bed`).set({
      childId: CHILD_ID,
      title: "Make bed",
      period: "MORNING",
      completedToday: false,
      inProgressToday: false,
      rewardPence: 50,
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/chores/chore_dishes`).set({
      title: "Load dishwasher",
      status: "AVAILABLE",
      rewardPence: 100,
      rewardPoints: 100,
      assignedChildId: "",
      claimedByChildId: "",
      createdAt: now,
      updatedAt: now,
    });
    if (withSecondParent) {
      await db.doc(`households/${HID}/members/${PARENT_2}`).set({
        uid: PARENT_2,
        role: "parent",
        linkedChildId: "",
        displayName: "Dad",
        createdAt: now,
        updatedAt: now,
      });
    }
    if (withChild) {
      await db.doc(`households/${HID}/members/${CHILD_UID}`).set({
        uid: CHILD_UID,
        role: "child",
        linkedChildId: CHILD_ID,
        displayName: "Maya",
        createdAt: now,
        updatedAt: now,
      });
    }
  });
}

before(async () => {
  const rules = fs.readFileSync("./firestore.rules", "utf8");
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: emulatorHost,
      port: emulatorPort,
    },
  });
});

after(async () => {
  if (testEnv) await testEnv.cleanup();
});

beforeEach(async () => {
  if (testEnv) await testEnv.clearFirestore();
});

test("Unauthenticated users are denied everywhere", async () => {
  await seedHousehold(false, true);
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.doc(`households/${HID}`).get());
  await assertFails(unauth.collection(`households/${HID}/transactions`).get());
  await assertFails(unauth.doc(`invites/123456`).get());
});

test("Outsider authenticated users cannot read or write household data or parentPrivate", async () => {
  await seedHousehold(false, true);
  const outsider = testEnv.authenticatedContext(OUTSIDER).firestore();
  await assertFails(outsider.doc(`households/${HID}`).get());
  await assertFails(outsider.collection(`households/${HID}/children`).get());
  await assertFails(outsider.doc(`households/${HID}/parentPrivate/security`).get());
  await assertFails(
    outsider.doc(`households/${HID}/rewards/rew_1`).set({
      title: "Hacked",
      costPence: 0,
      createdAt: pastTs(),
      updatedAt: pastTs(),
    })
  );
});

test("Primary parent atomically creates household, member, and user pointer", async () => {
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const now = pastTs();
  const batch = p1.batch();
  batch.set(p1.doc(`households/${HID}`), {
    familyName: "The Taylor Family",
    ownerUid: PARENT_1,
    currencySymbol: "£",
    pointsPerPound: 100,
    createdAt: now,
    updatedAt: now,
  });
  batch.set(p1.doc(`households/${HID}/members/${PARENT_1}`), {
    uid: PARENT_1,
    role: "parent",
    linkedChildId: "",
    displayName: "Mum",
    createdAt: now,
    updatedAt: now,
  });
  batch.set(p1.doc(`users/${PARENT_1}`), {
    householdId: HID,
    role: "parent",
    linkedChildId: "",
    updatedAt: now,
  });
  await assertSucceeds(batch.commit());
});

test("Append-only transactions: create succeeds once, duplicate/update/delete denied", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const now = pastTs();
  const txId = `tx_std_${CHILD_ID}_2026-12-27`;
  const txPayload = (uid) => ({
    childId: CHILD_ID,
    childName: "Maya",
    title: "Daily Standards",
    type: "EARN_STANDARD",
    amountPence: 50,
    pointsDelta: 50,
    status: "COMPLETED",
    rewardId: "",
    spendCategory: "OTHER",
    createdByUid: uid,
    createdAtEpochMs: Date.now() - 2000,
    createdAt: now,
  });

  // First parent creates deterministic transaction
  await assertSucceeds(p1.doc(`households/${HID}/transactions/${txId}`).set(txPayload(PARENT_1)));
  // Second parent attempting to overwrite exact same deterministic ID fails (no double-pay)
  await assertFails(p2.doc(`households/${HID}/transactions/${txId}`).set(txPayload(PARENT_2)));
  // Updates are strictly forbidden for everyone; co-parent and child cannot delete transactions
  await assertFails(p1.doc(`households/${HID}/transactions/${txId}`).update({ amountPence: 999 }));
  await assertFails(p2.doc(`households/${HID}/transactions/${txId}`).delete());
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  await assertFails(child.doc(`households/${HID}/transactions/${txId}`).delete());
});

test("Role enforcement: child cannot write settings/rewards/chores approval or read parentPrivate", async () => {
  await seedHousehold(false, true);
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();

  await assertSucceeds(child.doc(`households/${HID}`).get());
  await assertFails(child.doc(`households/${HID}/parentPrivate/security`).get());
  await assertFails(child.doc(`households/${HID}`).update({ weeklyBudgetPence: 99999, updatedAt: now }));
  await assertFails(
    child.doc(`households/${HID}/rewards/rew_free`).set({
      title: "Free Bike",
      costPence: 0,
      createdAt: now,
      updatedAt: now,
    })
  );
  // Child cannot mark chore directly APPROVED
  await assertFails(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      status: "APPROVED",
      updatedAt: now,
    })
  );
  // Child CAN claim & submit chore
  await assertSucceeds(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      claimedByChildId: CHILD_ID,
      status: "AWAITING_APPROVAL",
      updatedAt: now,
    })
  );
  // Parent CAN update household settings and approve chore cleanly
  const parent = testEnv.authenticatedContext(PARENT_1).firestore();
  await assertSucceeds(
    parent.doc(`households/${HID}`).update({
      weeklyBudgetPence: 2500,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    parent.doc(`households/${HID}/chores/chore_dishes`).update({
      status: "APPROVED",
      lastApprovedBy: "Mum",
      updatedAt: now,
    })
  );
  // Child CAN mark their own Daily Standard completedToday
  await assertSucceeds(
    child.doc(`households/${HID}/standards/std_bed`).update({
      completedToday: true,
      updatedAt: now,
    })
  );
  // Child CANNOT escalate own role
  await assertFails(
    child.doc(`households/${HID}/members/${CHILD_UID}`).update({
      role: "parent",
      updatedAt: now,
    })
  );
});

test("High-entropy invite token: parent creates, weak 6-digit create denied, second parent redeems once, expired/over-TTL/reused fails", async () => {
  await seedHousehold(false, false);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const outsider = testEnv.authenticatedContext(OUTSIDER).firestore();
  const now = pastTs();
  const highEntropyToken = "k9Xm2QpR7vW4nZ8cB3jF6tY5";

  // Guessable 6-digit invite creation is denied
  await assertFails(
    p1.doc("invites/482910").set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "parent",
      linkedChildId: "",
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(900000),
    })
  );

  // High-entropy token with valid 15-min expiry succeeds
  await assertSucceeds(
    p1.doc(`invites/${highEntropyToken}`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "parent",
      linkedChildId: "",
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(900000),
    })
  );

  // Redeem atomically as second parent
  const joinBatch = p2.batch();
  joinBatch.set(p2.doc(`households/${HID}/members/${PARENT_2}`), {
    uid: PARENT_2,
    role: "parent",
    linkedChildId: "",
    displayName: "Dad",
    inviteCode: highEntropyToken,
    createdAt: now,
    updatedAt: now,
  });
  joinBatch.update(p2.doc(`invites/${highEntropyToken}`), {
    redeemed: true,
    redeemedByUid: PARENT_2,
    redeemedAt: now,
  });
  joinBatch.set(p2.doc(`users/${PARENT_2}`), {
    householdId: HID,
    role: "parent",
    linkedChildId: "",
    updatedAt: now,
  });
  await assertSucceeds(joinBatch.commit());

  // Re-using the redeemed token fails
  const reuseBatch = outsider.batch();
  reuseBatch.set(outsider.doc(`households/${HID}/members/${OUTSIDER}`), {
    uid: OUTSIDER,
    role: "parent",
    linkedChildId: "",
    displayName: "Eve",
    inviteCode: highEntropyToken,
    createdAt: now,
    updatedAt: now,
  });
  reuseBatch.update(outsider.doc(`invites/${highEntropyToken}`), {
    redeemed: true,
    redeemedByUid: OUTSIDER,
    redeemedAt: now,
  });
  await assertFails(reuseBatch.commit());

  // Expired invite token cannot be redeemed
  const expiredToken = "m3Np8Qr5St2Uv9Wx4Yz7Ab6C";
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`invites/${expiredToken}`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: new Date(Date.now() - 1800000),
      expiresAt: new Date(Date.now() - 60000),
    });
  });
  const expiredBatch = outsider.batch();
  expiredBatch.set(outsider.doc(`households/${HID}/members/${OUTSIDER}`), {
    uid: OUTSIDER,
    role: "child",
    linkedChildId: CHILD_ID,
    displayName: "Late",
    inviteCode: expiredToken,
    createdAt: now,
    updatedAt: now,
  });
  expiredBatch.update(outsider.doc(`invites/${expiredToken}`), {
    redeemed: true,
    redeemedByUid: OUTSIDER,
    redeemedAt: now,
  });
  await assertFails(expiredBatch.commit());
});

test("Danger Zone teardown: creator deletes Cloud Sync household & subcollections while co-parent only unlinks self", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();

  // Seed user pointers, an invite, and an append-only transaction
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`users/${PARENT_1}`).set({ householdId: HID, role: "parent", linkedChildId: "", updatedAt: now });
    await db.doc(`users/${PARENT_2}`).set({ householdId: HID, role: "parent", linkedChildId: "", updatedAt: now });
    await db.doc(`invites/112233`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_2,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(900000),
    });
    await db.doc(`households/${HID}/transactions/tx_1`).set({
      childId: CHILD_ID,
      title: "Allowance",
      type: "WEEKLY_ALLOWANCE",
      amountPence: 200,
      pointsDelta: 0,
      status: "COMPLETED",
      createdByUid: PARENT_1,
      createdAtEpochMs: Date.now() - 1000,
      createdAt: now,
    });
  });

  // Co-parent CANNOT delete the household doc or transactions, ONLY their own member + user link
  await assertFails(p2.doc(`households/${HID}`).delete());
  await assertFails(p2.doc(`households/${HID}/transactions/tx_1`).delete());
  await assertSucceeds(p2.doc(`households/${HID}/members/${PARENT_2}`).delete());
  await assertSucceeds(p2.doc(`users/${PARENT_2}`).delete());

  // Creator CAN list household invites, delete subcollections & child membership, and finally delete household + self
  await assertSucceeds(p1.collection("invites").where("householdId", "==", HID).get());
  await assertSucceeds(p1.doc("invites/112233").delete());
  await assertSucceeds(p1.doc(`households/${HID}/parentPrivate/security`).delete());
  await assertSucceeds(p1.doc(`households/${HID}/children/${CHILD_ID}`).delete());
  await assertSucceeds(p1.doc(`households/${HID}/standards/std_bed`).delete());
  await assertSucceeds(p1.doc(`households/${HID}/chores/chore_dishes`).delete());
  await assertSucceeds(p1.doc(`households/${HID}/transactions/tx_1`).delete());
  await assertSucceeds(p1.doc(`households/${HID}/members/${CHILD_UID}`).delete());

  const finalBatch = p1.batch();
  finalBatch.delete(p1.doc(`households/${HID}`));
  finalBatch.delete(p1.doc(`households/${HID}/members/${PARENT_1}`));
  finalBatch.delete(p1.doc(`users/${PARENT_1}`));
  await assertSucceeds(finalBatch.commit());

  // Revoked child device can no longer read household or subcollections, and its own member doc is gone
  await assertFails(child.doc(`households/${HID}`).get());
  await assertFails(child.collection(`households/${HID}/standards`).get());
  await assertFails(child.collection(`households/${HID}/children`).get());
  const revokedMemberSnap = await assertSucceeds(child.doc(`households/${HID}/members/${CHILD_UID}`).get());
  if (revokedMemberSnap.exists) {
    throw new Error("Expected child member doc to be deleted");
  }
});

test("B8: linked child transactions must be non-positive and cannot create EARN_STANDARD", async () => {
  await seedHousehold(false, true);
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();
  const baseTx = {
    childId: CHILD_ID,
    childName: "Maya",
    title: "Reward Redemption",
    type: "REDEEM_REWARD",
    amountPence: -200,
    pointsDelta: 0,
    status: "PENDING_FULFILLMENT",
    rewardId: "rew_1",
    spendCategory: "OTHER",
    createdByUid: CHILD_UID,
    createdAtEpochMs: Date.now() - 1000,
    createdAt: now,
  };

  // Valid non-positive child spend succeeds
  await assertSucceeds(child.doc(`households/${HID}/transactions/tx_child_spend_ok`).set(baseTx));

  // Positive amountPence is denied
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_child_pos_money`).set({
      ...baseTx,
      amountPence: 500,
    })
  );

  // Positive pointsDelta is denied
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_child_pos_points`).set({
      ...baseTx,
      amountPence: 0,
      pointsDelta: 100,
    })
  );

  // EARN_STANDARD is denied for child even when amounts are <= 0
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_child_earn_std`).set({
      ...baseTx,
      title: "Daily Standards",
      type: "EARN_STANDARD",
      amountPence: 0,
      pointsDelta: 0,
      status: "COMPLETED",
    })
  );
});

test("B9: child chore updates require active existing status and own/blank claimedByChildId", async () => {
  await seedHousehold(false, true);
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`households/${HID}/chores/chore_approved`).set({
      title: "Already Approved",
      status: "APPROVED",
      rewardPence: 100,
      assignedChildId: "",
      claimedByChildId: CHILD_ID,
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/chores/chore_awaiting`).set({
      title: "Awaiting Approval",
      status: "AWAITING_APPROVAL",
      rewardPence: 100,
      assignedChildId: "",
      claimedByChildId: CHILD_ID,
      createdAt: now,
      updatedAt: now,
    });
    await db.doc(`households/${HID}/chores/chore_sibling`).set({
      title: "Sibling Claimed",
      status: "CLAIMED",
      rewardPence: 100,
      assignedChildId: "",
      claimedByChildId: "child_noah",
      createdAt: now,
      updatedAt: now,
    });
  });

  // Cannot mutate APPROVED or AWAITING_APPROVAL chores
  await assertFails(
    child.doc(`households/${HID}/chores/chore_approved`).update({
      status: "AVAILABLE",
      claimedByChildId: "",
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/chores/chore_awaiting`).update({
      status: "IN_PROGRESS",
      claimedByChildId: CHILD_ID,
      updatedAt: now,
    })
  );

  // Cannot hijack a chore already claimed by another child
  await assertFails(
    child.doc(`households/${HID}/chores/chore_sibling`).update({
      status: "IN_PROGRESS",
      claimedByChildId: CHILD_ID,
      updatedAt: now,
    })
  );

  // Cannot assign claimedByChildId to a sibling's ID
  await assertFails(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      status: "CLAIMED",
      claimedByChildId: "child_noah",
      updatedAt: now,
    })
  );

  // Valid transitions on AVAILABLE/CLAIMED/IN_PROGRESS with own/blank claimedByChildId succeed
  await assertSucceeds(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      status: "CLAIMED",
      claimedByChildId: CHILD_ID,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      status: "AVAILABLE",
      claimedByChildId: "",
      updatedAt: now,
    })
  );
});

test("B11 & Blocker 8: invites create rejects expiresAt beyond 16 minutes and enforces TTL on redemption", async () => {
  await seedHousehold(false, false);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const outsider = testEnv.authenticatedContext(OUTSIDER).firestore();
  const now = pastTs();
  const validHighEntropy = "p4Rt7Vw2Xy9Za5Bc8De3Fg6H";
  const overTtlHighEntropy = "q5Su8Wx3Yz1Ab6Cd9Ef4Gh7J";

  // Within 16 minutes succeeds (15 minutes)
  await assertSucceeds(
    p1.doc(`invites/${validHighEntropy}`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(15 * 60 * 1000),
    })
  );

  // Beyond 16 minutes fails (20 minutes)
  await assertFails(
    p1.doc(`invites/${overTtlHighEntropy}`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(20 * 60 * 1000),
    })
  );

  // Even if seeded with an over-TTL expiry (> 16m past createdAt), redemption fails
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().doc(`invites/${overTtlHighEntropy}`).set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(20 * 60 * 1000),
    });
    // Seed a pre-existing unexpired legacy 6-digit invite (created before upgrade)
    await ctx.firestore().doc("invites/551122").set({
      householdId: HID,
      householdName: "The Taylor Family",
      role: "child",
      linkedChildId: CHILD_ID,
      createdByUid: PARENT_1,
      redeemed: false,
      createdAt: now,
      expiresAt: futureTs(10 * 60 * 1000),
    });
  });

  const overTtlBatch = outsider.batch();
  overTtlBatch.set(outsider.doc(`households/${HID}/members/${OUTSIDER}`), {
    uid: OUTSIDER,
    role: "child",
    linkedChildId: CHILD_ID,
    displayName: "OverTTL",
    inviteCode: overTtlHighEntropy,
    createdAt: now,
    updatedAt: now,
  });
  overTtlBatch.update(outsider.doc(`invites/${overTtlHighEntropy}`), {
    redeemed: true,
    redeemedByUid: OUTSIDER,
    redeemedAt: now,
  });
  await assertFails(overTtlBatch.commit());

  // Pre-existing unexpired 6-digit legacy invite remains redeemable during transition window
  const legacyBatch = p2.batch();
  legacyBatch.set(p2.doc(`households/${HID}/members/${PARENT_2}`), {
    uid: PARENT_2,
    role: "child",
    linkedChildId: CHILD_ID,
    displayName: "Child Legacy",
    inviteCode: "551122",
    createdAt: now,
    updatedAt: now,
  });
  legacyBatch.update(p2.doc("invites/551122"), {
    redeemed: true,
    redeemedByUid: PARENT_2,
    redeemedAt: now,
  });
  await assertSucceeds(legacyBatch.commit());
});

test("Medium #1: members creator protection restricts adding arbitrary members and modifying/deleting parent docs to ownerUid", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const now = pastTs();

  // Co-parent CANNOT add arbitrary member directly without invite
  await assertFails(
    p2.doc(`households/${HID}/members/${OUTSIDER}`).set({
      uid: OUTSIDER,
      role: "parent",
      linkedChildId: "",
      displayName: "Injected",
      createdAt: now,
      updatedAt: now,
    })
  );

  // Co-parent CANNOT modify creator's member doc (e.g., demote creator to child)
  await assertFails(
    p2.doc(`households/${HID}/members/${PARENT_1}`).update({
      role: "child",
      linkedChildId: CHILD_ID,
      updatedAt: now,
    })
  );

  // Co-parent CANNOT promote child member doc to parent
  await assertFails(
    p2.doc(`households/${HID}/members/${CHILD_UID}`).update({
      role: "parent",
      linkedChildId: "",
      updatedAt: now,
    })
  );

  // Co-parent CANNOT delete creator's member doc
  await assertFails(p2.doc(`households/${HID}/members/${PARENT_1}`).delete());

  // Co-parent CAN still read their own doc and unlink themselves
  await assertSucceeds(p2.doc(`households/${HID}/members/${PARENT_2}`).get());
  await assertSucceeds(p2.doc(`households/${HID}/members/${PARENT_2}`).delete());

  // Creator CAN add a member directly, update a parent member doc, and delete a parent member doc
  await assertSucceeds(
    p1.doc(`households/${HID}/members/${OUTSIDER}`).set({
      uid: OUTSIDER,
      role: "parent",
      linkedChildId: "",
      displayName: "Grandma",
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1.doc(`households/${HID}/members/${OUTSIDER}`).update({
      displayName: "Gran",
      updatedAt: now,
    })
  );
  await assertSucceeds(p1.doc(`households/${HID}/members/${OUTSIDER}`).delete());
});

test("B7: parents can update only status on transactions; amount/other field edits and child updates are denied", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();
  const txPath = `households/${HID}/transactions/tx_redeem_1`;

  await assertSucceeds(
    child.doc(txPath).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "30m Screen Time",
      type: "REDEEM_REWARD",
      amountPence: -200,
      pointsDelta: 0,
      status: "PENDING_FULFILLMENT",
      rewardId: "rew_screen",
      spendCategory: "OTHER",
      createdByUid: CHILD_UID,
      createdAtEpochMs: Date.now() - 2000,
      createdAt: now,
    })
  );

  // Child cannot update status on their own transaction
  await assertFails(child.doc(txPath).update({ status: "REFUNDED" }));

  // Parent cannot mutate amountPence or title alongside status
  await assertFails(p1.doc(txPath).update({ status: "REFUNDED", amountPence: 0 }));
  await assertFails(p1.doc(txPath).update({ status: "INVALID_STATUS" }));

  // Parent and co-parent CAN update status only to a valid TransactionStatus
  await assertSucceeds(p2.doc(txPath).update({ status: "FULFILLED" }));
  await assertSucceeds(p1.doc(txPath).update({ status: "REFUNDED" }));
});

test("B4: child partial update payloads and kid proposals succeed under firestore.rules; disallowed fields fail", async () => {
  await seedHousehold(false, true);
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.doc(`households/${HID}/spotChecks/spot_1`).set({
      childId: CHILD_ID,
      childName: "Maya",
      room: "Bedroom",
      status: "REQUESTED",
      note: "",
      photoCount: 0,
      createdAt: now,
      updatedAt: now,
      updatedAtEpochMs: Date.now() - 2000,
    });
    await db.doc(`households/${HID}/issues/issue_1`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Messy desk",
      notes: "",
      deductionPence: 50,
      appealStatus: "NONE",
      appealNote: "",
      createdAt: now,
      updatedAt: now,
      updatedAtEpochMs: Date.now() - 2000,
    });
    await db.doc(`households/${HID}/notices/notice_1`).set({
      childId: CHILD_ID,
      label: "Great listening",
      amountPence: 50,
      dismissed: false,
      createdAt: now,
      updatedAt: now,
      updatedAtEpochMs: Date.now() - 2000,
    });
  });

  // 1. Own child profile screen-time session update succeeds; balancePence fails
  await assertSucceeds(
    child.doc(`households/${HID}/children/${CHILD_ID}`).update({
      activeScreenSessionLabel: "Tablet",
      activeScreenSessionTotalSeconds: 1800,
      activeScreenSessionRemainingSeconds: 1200,
      activeScreenSessionStartedEpochMs: Date.now() - 1000,
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/children/${CHILD_ID}`).update({
      balancePence: 99999,
      updatedAt: now,
    })
  );

  // 2. Own Daily Standard partial update succeeds; verifiedByParent fails
  await assertSucceeds(
    child.doc(`households/${HID}/standards/std_bed`).update({
      inProgressToday: false,
      completedToday: true,
      flaggedNote: "All tidy!",
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/standards/std_bed`).update({
      verifiedByParent: true,
      updatedAt: now,
    })
  );

  // 3. Chore partial update (claim/timer/submit) & kid proposal create succeed; rewardPence fails
  await assertSucceeds(
    child.doc(`households/${HID}/chores/chore_dishes`).update({
      claimedByChildId: CHILD_ID,
      status: "AWAITING_APPROVAL",
      timerStartedEpochMs: 0,
      timerRemainingSeconds: 300,
      hasBeforePhoto: true,
      hasAfterPhoto: true,
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(
    child.doc(`households/${HID}/chores/chore_kid_prop`).set({
      title: "Wash the dog",
      description: "In the garden",
      category: "HOUSEHOLD",
      rewardPence: 150,
      rewardPoints: 0,
      rewardType: "MONEY",
      assignedChildId: CHILD_ID,
      claimedByChildId: "",
      status: "PROPOSED",
      kidProposal: true,
      proposedByChildId: CHILD_ID,
      updatedAtEpochMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // 4. Spot check submission succeeds; passing own spot check fails
  await assertSucceeds(
    child.doc(`households/${HID}/spotChecks/spot_1`).update({
      status: "SUBMITTED",
      note: "Done!",
      photoCount: 1,
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/spotChecks/spot_1`).update({
      status: "PASSED",
      updatedAt: now,
    })
  );

  // 5. Issue appeal succeeds; resolving own issue fails
  await assertSucceeds(
    child.doc(`households/${HID}/issues/issue_1`).update({
      appealStatus: "APPEALED",
      appealNote: "I cleaned it before tea",
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/issues/issue_1`).update({
      appealStatus: "RESOLVED",
      updatedAt: now,
    })
  );

  // 6. Notice dismiss succeeds
  await assertSucceeds(
    child.doc(`households/${HID}/notices/notice_1`).update({
      dismissed: true,
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );

  // 7. Wish item create, update (without changing createdAt), and delete succeed for own childId
  await assertSucceeds(
    child.doc(`households/${HID}/wishItems/wish_1`).set({
      childId: CHILD_ID,
      title: "Skateboard",
      targetPence: 3500,
      category: "TOYS",
      notes: "Blue wheels",
      priority: 1,
      hasPhoto: false,
      purchased: false,
      updatedAtEpochMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    child.doc(`households/${HID}/wishItems/wish_1`).update({
      title: "Pro Skateboard",
      updatedAtEpochMs: Date.now(),
      updatedAt: now,
    })
  );
  await assertSucceeds(child.doc(`households/${HID}/wishItems/wish_1`).delete());

  // 8. Perk proposal create (PENDING) succeeds; APPROVED fails
  await assertSucceeds(
    child.doc(`households/${HID}/perkProposals/perk_1`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Movie night",
      note: "Popcorn included",
      suggestedCostPence: 200,
      status: "PENDING",
      category: "PRIVILEGES",
      updatedAtEpochMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/perkProposals/perk_2`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Free money",
      status: "APPROVED",
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("B4 & B5: parent syncs all six additional collections and propagates batch deletes including last child", async () => {
  await seedHousehold(true, true);
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const now = pastTs();

  // Parent creates docs across all six previously missing collections in a single batch
  const createBatch = p2.batch();
  createBatch.set(p2.doc(`households/${HID}/spotChecks/spot_p`), {
    childId: CHILD_ID,
    childName: "Maya",
    room: "Bedroom",
    status: "REQUESTED",
    note: "",
    photoCount: 0,
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(p2.doc(`households/${HID}/issues/issue_p`), {
    childId: CHILD_ID,
    childName: "Maya",
    title: "Forgot coat",
    notes: "",
    deductionPence: 0,
    appealStatus: "NONE",
    appealNote: "",
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(p2.doc(`households/${HID}/behaviorPresets/preset_p`), {
    label: "Helped sibling",
    amountPence: 50,
    positive: true,
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(p2.doc(`households/${HID}/notices/notice_p`), {
    childId: CHILD_ID,
    label: "Well done!",
    amountPence: 50,
    dismissed: false,
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(p2.doc(`households/${HID}/wishItems/wish_p`), {
    childId: CHILD_ID,
    title: "Art kit",
    targetPence: 1200,
    category: "TOYS",
    notes: "",
    priority: 1,
    hasPhoto: false,
    purchased: false,
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  createBatch.set(p2.doc(`households/${HID}/perkProposals/perk_p`), {
    childId: CHILD_ID,
    childName: "Maya",
    title: "Late bedtime",
    note: "",
    suggestedCostPence: 100,
    status: "PENDING",
    category: "PRIVILEGES",
    updatedAtEpochMs: Date.now(),
    createdAt: now,
    updatedAt: now,
  });
  await assertSucceeds(createBatch.commit());

  // Parent updates existing docs via merge without createdAt (B2 parity)
  const updateBatch = p2.batch();
  updateBatch.set(
    p2.doc(`households/${HID}/spotChecks/spot_p`),
    { status: "PASSED", updatedAtEpochMs: Date.now(), updatedAt: now },
    { merge: true }
  );
  updateBatch.set(
    p2.doc(`households/${HID}/perkProposals/perk_p`),
    { status: "APPROVED", updatedAtEpochMs: Date.now(), updatedAt: now },
    { merge: true }
  );
  await assertSucceeds(updateBatch.commit());

  // Parent batch-deletes tombstoned records including the last child in the household
  const deleteBatch = p2.batch();
  deleteBatch.delete(p2.doc(`households/${HID}/children/${CHILD_ID}`));
  deleteBatch.delete(p2.doc(`households/${HID}/standards/std_bed`));
  deleteBatch.delete(p2.doc(`households/${HID}/chores/chore_dishes`));
  deleteBatch.delete(p2.doc(`households/${HID}/spotChecks/spot_p`));
  deleteBatch.delete(p2.doc(`households/${HID}/behaviorPresets/preset_p`));
  deleteBatch.delete(p2.doc(`households/${HID}/wishItems/wish_p`));
  deleteBatch.delete(p2.doc(`households/${HID}/perkProposals/perk_p`));
  await assertSucceeds(deleteBatch.commit());

  const remainingChildren = await assertSucceeds(p2.collection(`households/${HID}/children`).get());
  if (!remainingChildren.empty) {
    throw new Error("Expected children collection to be empty after deleting last child");
  }
});

test("B1/B2 childTxSettlements: parent creates once, updates denied, child can read/list only, owner-only delete", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const p2 = testEnv.authenticatedContext(PARENT_2).firestore();
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const outsider = testEnv.authenticatedContext(OUTSIDER).firestore();
  const now = pastTs();
  const txId = "tx_child_spend_001";
  const path = `households/${HID}/childTxSettlements/${txId}`;

  // Child and outsider cannot create settlements
  await assertFails(
    child.doc(path).set({
      txId,
      childId: CHILD_ID,
      settledByUid: CHILD_UID,
      outcome: "APPLIED",
      createdAt: now,
    })
  );
  await assertFails(
    outsider.doc(path).set({
      txId,
      childId: CHILD_ID,
      settledByUid: OUTSIDER,
      outcome: "APPLIED",
      createdAt: now,
    })
  );

  // Parent cannot spoof settledByUid or mismatch txId
  await assertFails(
    p2.doc(path).set({
      txId,
      childId: CHILD_ID,
      settledByUid: PARENT_1,
      outcome: "APPLIED",
      createdAt: now,
    })
  );
  await assertFails(
    p2.doc(path).set({
      txId: "tx_other",
      childId: CHILD_ID,
      settledByUid: PARENT_2,
      outcome: "APPLIED",
      createdAt: now,
    })
  );

  // Co-parent settles transaction once -> succeeds
  await assertSucceeds(
    p2.doc(path).set({
      txId,
      childId: CHILD_ID,
      settledByUid: PARENT_2,
      outcome: "APPLIED",
      createdAt: now,
    })
  );

  // Immutable: neither parent can update or overwrite an existing settlement
  await assertFails(p1.doc(path).update({ outcome: "DECLINED" }));
  await assertFails(
    p1.doc(path).set({
      txId,
      childId: CHILD_ID,
      settledByUid: PARENT_1,
      outcome: "DECLINED",
      createdAt: now,
    })
  );

  // Linked child and parents can read & list settlements; outsider cannot
  await assertSucceeds(child.doc(path).get());
  await assertSucceeds(child.collection(`households/${HID}/childTxSettlements`).get());
  await assertSucceeds(p1.collection(`households/${HID}/childTxSettlements`).get());
  await assertFails(outsider.doc(path).get());
  await assertFails(outsider.collection(`households/${HID}/childTxSettlements`).get());

  // Only household owner can delete settlements (during full household teardown)
  await assertFails(child.doc(path).delete());
  await assertFails(p2.doc(path).delete());
  await assertSucceeds(p1.doc(path).delete());
});

test("Transactions: structured screenTimeMinutes validates bounds (0..1440) and child cannot forge positive deltas", async () => {
  await seedHousehold(true, true);
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const now = pastTs();

  // Valid child SCREEN_TIME_USED with structured screenTimeMinutes succeeds
  await assertSucceeds(
    child.doc(`households/${HID}/transactions/tx_st_valid`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Evening TV session",
      type: "SCREEN_TIME_USED",
      amountPence: 0,
      pointsDelta: 0,
      status: "COMPLETED",
      rewardId: "",
      spendCategory: "",
      screenTimeMinutes: 30,
      createdByUid: CHILD_UID,
      createdAtEpochMs: Date.now(),
      createdAt: now,
    })
  );

  // Out-of-bounds screenTimeMinutes (> 1440 or < 0) rejected
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_st_over`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Marathon TV",
      type: "SCREEN_TIME_USED",
      amountPence: 0,
      pointsDelta: 0,
      status: "COMPLETED",
      screenTimeMinutes: 1441,
      createdByUid: CHILD_UID,
      createdAtEpochMs: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/transactions/tx_st_neg`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Negative screen time",
      type: "SCREEN_TIME_USED",
      amountPence: 0,
      pointsDelta: 0,
      status: "COMPLETED",
      screenTimeMinutes: -5,
      createdByUid: PARENT_1,
      createdAtEpochMs: Date.now(),
      createdAt: now,
    })
  );

  // Child cannot author positive amountPence or positive pointsDelta on spend transactions
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_child_pos_amt`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Fake reward refund",
      type: "REDEEM_REWARD",
      amountPence: 500,
      pointsDelta: 0,
      status: "COMPLETED",
      createdByUid: CHILD_UID,
      createdAtEpochMs: Date.now(),
      createdAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/transactions/tx_child_pos_pts`).set({
      childId: CHILD_ID,
      childName: "Maya",
      title: "Fake points injection",
      type: "REDEEM_REWARD",
      amountPence: 0,
      pointsDelta: 250,
      status: "COMPLETED",
      createdByUid: CHILD_UID,
      createdAtEpochMs: Date.now(),
      createdAt: now,
    })
  );

  // Rewards & chores accept optional screenTimeMinutes in 0..1440 and reject < 0 or > 1440
  await assertSucceeds(
    p1.doc(`households/${HID}/rewards/rew_st_ok`).set({
      title: "Free 30m Screen Time",
      costPence: 0,
      costPoints: 0,
      category: "SCREEN_TIME",
      screenTimeMinutes: 30,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/rewards/rew_st_over`).set({
      title: "Too much screen time",
      costPence: 0,
      screenTimeMinutes: 1441,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1.doc(`households/${HID}/chores/chore_st_ok`).set({
      title: "Sweep porch",
      status: "AVAILABLE",
      rewardPence: 100,
      screenTimeMinutes: 15,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/chores/chore_st_over`).set({
      title: "Over-cap chore",
      status: "AVAILABLE",
      rewardPence: 100,
      screenTimeMinutes: 1441,
      createdAt: now,
      updatedAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/chores/chore_st_neg`).set({
      title: "Neg chore",
      status: "AVAILABLE",
      rewardPence: 100,
      screenTimeMinutes: -1,
      createdAt: now,
      updatedAt: now,
    })
  );
});

test("Audit fields, photo-proof toggle, auditPhotos thumbnails, and pushTokens enforce strict RBAC & bounds", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();

  await assertSucceeds(
    p1.doc(`households/${HID}/children/${CHILD_ID}`).update({
      auditBlockedDateKey: "2026-12-28",
      auditBlockedReason: "Make bed failed parent audit",
      auditBlockedItemId: "std_bed",
      updatedAt: now,
    })
  );
  await assertSucceeds(
    p1.doc(`households/${HID}/standards/std_bed`).update({
      requiresPhotoProof: true,
      auditStatus: "FAILED",
      auditNote: "Pillows still on floor",
      auditBeforeCapturedAtMs: Date.now() - 2000,
      auditAfterCapturedAtMs: Date.now() - 1000,
      auditLoggedAtMs: Date.now(),
      auditDateKey: "2026-12-28",
      auditPrevCompleted: true,
      auditBeforeThumbId: "audit_std_bed_before_1",
      auditAfterThumbId: "audit_std_bed_after_1",
      updatedAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/standards/std_bed`).update({
      auditStatus: "UNKNOWN_BAD",
      updatedAt: now,
    })
  );

  const ownPhotoId = "audit_std_bed_before_1";
  await assertSucceeds(
    p1.doc(`households/${HID}/auditPhotos/${ownPhotoId}`).set({
      photoId: ownPhotoId,
      itemType: "standard",
      itemId: "std_bed",
      childId: CHILD_ID,
      slot: "before",
      capturedAtEpochMs: Date.now() - 1000,
      jpegBase64: "dGVzdA==",
      createdAt: now,
    })
  );
  const otherPhotoId = "audit_std_other_before_1";
  await assertSucceeds(
    p1.doc(`households/${HID}/auditPhotos/${otherPhotoId}`).set({
      photoId: otherPhotoId,
      itemType: "standard",
      itemId: "std_other",
      childId: "child_other",
      slot: "before",
      capturedAtEpochMs: Date.now() - 1000,
      jpegBase64: "dGVzdA==",
      createdAt: now,
    })
  );
  await assertSucceeds(child.doc(`households/${HID}/auditPhotos/${ownPhotoId}`).get());
  await assertSucceeds(
    child.collection(`households/${HID}/auditPhotos`).where("childId", "==", CHILD_ID).get()
  );
  await assertFails(child.doc(`households/${HID}/auditPhotos/${otherPhotoId}`).get());
  await assertFails(child.collection(`households/${HID}/auditPhotos`).get());
  await assertFails(
    child.doc(`households/${HID}/auditPhotos/child_fake_upload`).set({
      photoId: "child_fake_upload",
      itemType: "standard",
      itemId: "std_bed",
      childId: CHILD_ID,
      slot: "after",
      capturedAtEpochMs: Date.now(),
      jpegBase64: "dGVzdA==",
      createdAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/auditPhotos/too_large`).set({
      photoId: "too_large",
      itemType: "chore",
      itemId: "chore_dishes",
      childId: CHILD_ID,
      slot: "after",
      capturedAtEpochMs: Date.now(),
      jpegBase64: "a".repeat(88001),
      createdAt: now,
    })
  );
  await assertFails(
    p1.doc(`households/${HID}/auditPhotos/${ownPhotoId}`).update({ jpegBase64: "bmV3" })
  );

  await assertSucceeds(
    p1.doc(`households/${HID}/pushTokens/dev_parent_1`).set({
      uid: PARENT_1,
      role: "parent",
      platform: "android",
      fcmToken: "fcm_token_parent_123",
      approvalAlertsEnabled: true,
      updatedAt: now,
    })
  );
  await assertFails(
    child.doc(`households/${HID}/pushTokens/dev_child_escalate`).set({
      uid: CHILD_UID,
      role: "parent",
      platform: "android",
      fcmToken: "fcm_token_child_123",
      approvalAlertsEnabled: true,
      updatedAt: now,
    })
  );
  await assertFails(child.collection(`households/${HID}/pushTokens`).get());
  await assertSucceeds(p1.collection(`households/${HID}/pushTokens`).get());
});

test("EVENING Daily Standard (Brush teeth & bedtime routine) supports child start/done and parent verify/override", async () => {
  await seedHousehold(true, true);
  const p1 = testEnv.authenticatedContext(PARENT_1).firestore();
  const child = testEnv.authenticatedContext(CHILD_UID).firestore();
  const now = pastTs();
  const stdRef = `households/${HID}/standards/std_bedtime`;

  // Parent creates full EVENING standard payload matching DailyStandard.toFirestoreMap(true)
  await assertSucceeds(
    p1.doc(stdRef).set({
      childId: CHILD_ID,
      title: "Brush teeth & bedtime routine",
      description: "Ready for bed calmly and on time",
      period: "EVENING",
      steps: ["Brush teeth thoroughly for 2 minutes", "Put screens away on charge"],
      schoolOnly: false,
      sharedTeam: false,
      inProgressToday: false,
      completedToday: false,
      verifiedByParent: false,
      flaggedNote: "",
      rewardPence: 50,
      sortOrder: 3,
      activeDaysMask: 127,
      requiresPhotoProof: false,
      auditStatus: "NONE",
      auditNote: "",
      auditBeforeCapturedAtMs: 0,
      auditAfterCapturedAtMs: 0,
      auditLoggedAtMs: 0,
      auditDateKey: "",
      auditPrevCompleted: false,
      auditBeforeThumbId: "",
      auditAfterThumbId: "",
      updatedAtEpochMs: Date.now(),
      createdAt: now,
      updatedAt: now,
    })
  );

  // Child marks IN_PROGRESS then COMPLETED with exact toChildAllowedUpdateMap() fields including progressDateKey
  const startTs = Date.now() + 1;
  await assertSucceeds(
    child.doc(stdRef).update({
      inProgressToday: true,
      completedToday: false,
      flaggedNote: "",
      progressDateKey: "2026-12-29",
      updatedAtEpochMs: startTs,
      updatedAt: now,
    })
  );
  const doneTs = startTs + 1;
  await assertSucceeds(
    child.doc(stdRef).update({
      inProgressToday: false,
      completedToday: true,
      flaggedNote: "",
      progressDateKey: "2026-12-29",
      updatedAtEpochMs: doneTs,
      updatedAt: now,
    })
  );

  // Oversized progressDateKey (> 20 chars) is rejected for child updates
  await assertFails(
    child.doc(stdRef).update({
      progressDateKey: "2026-12-29-extra-long-invalid-date-key",
      updatedAtEpochMs: doneTs + 1,
      updatedAt: now,
    })
  );

  // Parent verifies via set(..., { merge: true }) matching DailyStandard.toFirestoreMap(false)
  const verifyTs = doneTs + 2;
  await assertSucceeds(
    p1.doc(stdRef).set(
      {
        childId: CHILD_ID,
        title: "Brush teeth & bedtime routine",
        description: "Ready for bed calmly and on time",
        period: "EVENING",
        steps: ["Brush teeth thoroughly for 2 minutes", "Put screens away on charge"],
        schoolOnly: false,
        sharedTeam: false,
        inProgressToday: false,
        completedToday: true,
        verifiedByParent: true,
        flaggedNote: "",
        rewardPence: 50,
        sortOrder: 3,
        activeDaysMask: 127,
        requiresPhotoProof: false,
        auditStatus: "NONE",
        auditNote: "",
        auditBeforeCapturedAtMs: 0,
        auditAfterCapturedAtMs: 0,
        auditLoggedAtMs: 0,
        auditDateKey: "",
        auditPrevCompleted: false,
        auditBeforeThumbId: "",
        auditAfterThumbId: "",
        progressDateKey: "2026-12-29",
        updatedAtEpochMs: verifyTs,
        updatedAt: now,
      },
      { merge: true }
    )
  );

  // Parent overrides audit failure via set(..., { merge: true })
  await assertSucceeds(
    p1.doc(stdRef).set(
      {
        completedToday: true,
        inProgressToday: false,
        verifiedByParent: true,
        flaggedNote: "",
        auditStatus: "OVERRIDDEN_APPROVED",
        auditNote: "Checked teeth in person",
        progressDateKey: "2026-12-29",
        updatedAtEpochMs: verifyTs + 1,
        updatedAt: now,
      },
      { merge: true }
    )
  );
});





