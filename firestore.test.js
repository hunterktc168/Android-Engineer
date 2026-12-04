const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_123";
const BOB_UID = "bob_456";
const CHARLIE_UID = "charlie_789";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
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
  if (testEnv) {
    await testEnv.cleanup();
  }
});

beforeEach(async () => {
  if (testEnv) {
    await testEnv.clearFirestore();
  }
});

function buildProjectPayload(ownerUid, ts = pastTime()) {
  return {
    name: "GateLine Mobile",
    projectType: "app",
    location: "Global Mobile",
    budget: "$25,000",
    timeline: "6 weeks",
    builder: "Internal team",
    currentGate: 1,
    status: "active",
    ownerId: ownerUid,
    memberUids: [ownerUid],
    memberNames: { [ownerUid]: "Alice" },
    createdAt: ts,
    updatedAt: ts,
  };
}

function buildGatePayload(projectId, ownerUid, gateIndex, ts = pastTime()) {
  return {
    projectId,
    ownerId: ownerUid,
    gateIndex,
    title: `Gate ${gateIndex}`,
    exitRule: "Exit deliverable confirmed.",
    deliverables: [
      {
        id: `d_${gateIndex}_1`,
        title: "Problem statement",
        done: false,
        notes: "",
        updatedBy: "",
      },
    ],
    memberUids: [ownerUid],
    createdAt: ts,
    updatedAt: ts,
  };
}

test("Unauthenticated users cannot read or write projects, gates, logs, handoffs, or invites", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("projects").get());
  await assertFails(unauthDb.collection("invites").doc("INVITE12").get());
  await assertFails(
    unauthDb.collection("projects").doc("proj_1").set(buildProjectPayload(ALICE_UID))
  );
});

test("Atomic batch create of project + 5 gates succeeds for owner and rejects extra id or ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime();

  const batch = aliceDb.batch();
  const projRef = aliceDb.collection("projects").doc("proj_1");
  batch.set(projRef, buildProjectPayload(ALICE_UID, ts));
  for (let i = 1; i <= 5; i++) {
    batch.set(
      projRef.collection("gates").doc(`gate_${i}`),
      buildGatePayload("proj_1", ALICE_UID, i, ts)
    );
  }
  await assertSucceeds(batch.commit());

  // Reject @DocumentId `id` field inside payload
  await assertFails(
    aliceDb.collection("projects").doc("proj_bad_id").set({
      ...buildProjectPayload(ALICE_UID, ts),
      id: "proj_bad_id",
    })
  );

  // Reject ghost field
  await assertFails(
    aliceDb.collection("projects").doc("proj_ghost").set({
      ...buildProjectPayload(ALICE_UID, ts),
      isAdminOverride: true,
    })
  );

  // Reject future timestamp
  await assertFails(
    aliceDb.collection("projects").doc("proj_future").set(
      buildProjectPayload(ALICE_UID, new Date(Date.now() + 60000))
    )
  );
});

test("Member-scoped queries succeed while unfiltered list queries and cross-user reads fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();

  const batch = aliceDb.batch();
  const projRef = aliceDb.collection("projects").doc("proj_1");
  batch.set(projRef, buildProjectPayload(ALICE_UID, ts));
  batch.set(
    projRef.collection("gates").doc("gate_1"),
    buildGatePayload("proj_1", ALICE_UID, 1, ts)
  );
  await assertSucceeds(batch.commit());

  // Filtered query matches rule
  await assertSucceeds(
    aliceDb.collection("projects").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_1")
      .collection("gates")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );

  // Unfiltered list fails
  await assertFails(aliceDb.collection("projects").get());

  // Bob cannot read or hijack Alice's project
  await assertFails(bobDb.collection("projects").doc("proj_1").get());
  await assertFails(
    bobDb.collection("projects").where("memberUids", "array-contains", ALICE_UID).get()
  );
  await assertFails(
    bobDb.collection("projects").doc("proj_1").update({ name: "Hijacked", updatedAt: pastTime(500) })
  );
});

test("Invite code join atomically adds teammate to project and 5 gates, while invite listing fails", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime();

  const initBatch = aliceDb.batch();
  const projRef = aliceDb.collection("projects").doc("proj_collab");
  initBatch.set(projRef, buildProjectPayload(ALICE_UID, ts));
  for (let i = 1; i <= 5; i++) {
    initBatch.set(
      projRef.collection("gates").doc(`gate_${i}`),
      buildGatePayload("proj_collab", ALICE_UID, i, ts)
    );
  }
  await assertSucceeds(initBatch.commit());

  // Owner creates invite
  await assertSucceeds(
    aliceDb.collection("invites").doc("GATE9988").set({
      projectId: "proj_collab",
      projectName: "GateLine Mobile",
      ownerId: ALICE_UID,
      active: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Listing invites is strictly forbidden
  await assertFails(bobDb.collection("invites").get());

  // Bob reads known invite code
  await assertSucceeds(bobDb.collection("invites").doc("GATE9988").get());

  // Bob joins atomically across project + gate_1..gate_5
  const joinBatch = bobDb.batch();
  const bobProjRef = bobDb.collection("projects").doc("proj_collab");
  joinBatch.update(bobProjRef, {
    memberUids: [ALICE_UID, BOB_UID],
    memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob" },
    lastInviteCode: "GATE9988",
    updatedAt: pastTime(500),
  });
  for (let i = 1; i <= 5; i++) {
    joinBatch.update(bobProjRef.collection("gates").doc(`gate_${i}`), {
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(500),
    });
  }
  await assertSucceeds(joinBatch.commit());

  // Charlie cannot join with a bogus invite code
  await assertFails(
    charlieDb.collection("projects").doc("proj_collab").update({
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      memberNames: { [ALICE_UID]: "Alice", [BOB_UID]: "Bob", [CHARLIE_UID]: "Charlie" },
      lastInviteCode: "FAKECODE",
      updatedAt: pastTime(200),
    })
  );

  // Bob can now toggle deliverables in gate_1 and advance gate
  await assertSucceeds(
    bobProjRef.collection("gates").doc("gate_1").update({
      deliverables: [
        {
          id: "d_1_1",
          title: "Problem statement",
          done: true,
          notes: "Validated",
          updatedBy: "Bob",
        },
      ],
      updatedAt: pastTime(200),
    })
  );

  await assertSucceeds(
    bobProjRef.update({
      currentGate: 2,
      updatedAt: pastTime(100),
    })
  );
});

test("Logs, handoffs, and terminal completed state locking behave securely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const ts = pastTime();

  await assertSucceeds(aliceDb.collection("projects").doc("proj_lock").set(buildProjectPayload(ALICE_UID, ts)));

  // Create log
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_lock")
      .collection("logs")
      .doc("log_1")
      .set({
        projectId: "proj_lock",
        ownerId: ALICE_UID,
        gateIndex: 1,
        kind: "decision",
        title: "Use Kotlin + Compose",
        detail: "Fastest native Android path",
        authorUid: ALICE_UID,
        authorName: "Alice",
        memberUids: [ALICE_UID],
        createdAt: ts,
        updatedAt: ts,
      })
  );

  // Create handoff snapshot
  await assertSucceeds(
    aliceDb
      .collection("projects")
      .doc("proj_lock")
      .collection("handoffs")
      .doc("handoff_1")
      .set({
        projectId: "proj_lock",
        ownerId: ALICE_UID,
        gateIndex: 1,
        summaryText: "PROJECT STATE: GateLine Mobile | Gate 1",
        nextAction: "Complete user interviews",
        createdByUid: ALICE_UID,
        createdByName: "Alice",
        memberUids: [ALICE_UID],
        createdAt: ts,
      })
  );

  // Mark project completed (terminal state)
  await assertSucceeds(
    aliceDb.collection("projects").doc("proj_lock").update({
      currentGate: 5,
      status: "completed",
      updatedAt: pastTime(500),
    })
  );

  // Subsequent updates to completed project are rejected
  await assertFails(
    aliceDb.collection("projects").doc("proj_lock").update({
      status: "active",
      updatedAt: pastTime(200),
    })
  );
});
