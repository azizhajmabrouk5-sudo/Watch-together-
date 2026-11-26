const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_123";
const BOB_UID = "bob_uid_456";
const CHARLIE_UID = "charlie_uid_789";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 2000) {
  return new Date(Date.now() - offsetMs);
}

function futureTime(offsetMs = 60000) {
  return new Date(Date.now() + offsetMs);
}

function validRoomPayload(hostUid = ALICE_UID, members = [ALICE_UID], controlMode = "host_only") {
  const now = pastTime(5000);
  return {
    title: "Friday Movie Night",
    hostId: hostUid,
    hostName: "Alice",
    sourceType: "youtube",
    sourceUrl: "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
    sourceTitle: "Big Buck Bunny",
    playbackState: "paused",
    positionMs: 0,
    playbackRate: 1.0,
    webScrollY: 0,
    controlMode,
    status: "active",
    memberUids: members,
    createdAt: now,
    updatedAt: now,
  };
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

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("rooms").doc("STG49K").get());
  await assertFails(unauth.collection("rooms").get());
  await assertFails(unauth.collection("rooms").doc("STG49K").set(validRoomPayload()));
});

test("UserProfile: owner can create/update; cross-user and ghost-field writes fail", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = pastTime(5000);

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      photoUrl: "https://example.com/alice.png",
      createdAt: created,
      updatedAt: created,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      displayName: "Alice Cooper",
      updatedAt: pastTime(1000),
    })
  );

  // Ghost field shadow update fails
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      isAdmin: true,
      updatedAt: pastTime(500),
    })
  );

  // Cross-user read/write fails
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: pastTime(500) }));

  // Owner can save & list migrated guest watchlist items; cross-user denied
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("savedMedia").doc("item_1").set({
      title: "Big Buck Bunny",
      sourceType: "youtube",
      sourceUrl: "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
      thumbnailUrl: "https://img.youtube.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
      createdAt: pastTime(500),
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("savedMedia").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("savedMedia").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("savedMedia").doc("item_2").set({
      title: "Injected",
      sourceType: "web",
      sourceUrl: "https://example.com",
      createdAt: pastTime(500),
    })
  );
});

test("WatchRoom: create, scoped list query, join, collaborative sync, and security boundaries", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  // Host creates room with invite code ID
  await assertSucceeds(aliceDb.collection("rooms").doc("STG49K").set(validRoomPayload()));

  // Unfiltered list fails; scoped arrayContains query succeeds
  await assertFails(aliceDb.collection("rooms").get());
  await assertSucceeds(aliceDb.collection("rooms").where("memberUids", "array-contains", ALICE_UID).get());

  // Reject payload with @DocumentId `id` field or future timestamp
  await assertFails(
    aliceDb.collection("rooms").doc("BAD001").set({
      id: "BAD001",
      ...validRoomPayload(),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("BAD002").set({
      ...validRoomPayload(),
      createdAt: futureTime(),
    })
  );

  // Bob cannot hijack playback while controlMode is host_only
  await assertFails(
    bobDb.collection("rooms").doc("STG49K").update({
      playbackState: "playing",
      updatedAt: pastTime(1000),
    })
  );

  // Bob joins room by adding himself to memberUids
  await assertSucceeds(
    bobDb.collection("rooms").doc("STG49K").update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(1000),
    })
  );

  // Bob still cannot alter playback while host_only
  await assertFails(
    bobDb.collection("rooms").doc("STG49K").update({
      playbackState: "playing",
      updatedAt: pastTime(900),
    })
  );

  // Host switches controlMode to everyone
  await assertSucceeds(
    aliceDb.collection("rooms").doc("STG49K").update({
      controlMode: "everyone",
      updatedAt: pastTime(800),
    })
  );

  // Now Bob (a member) can sync play/seek/source, but cannot change title or hostId
  await assertSucceeds(
    bobDb.collection("rooms").doc("STG49K").update({
      playbackState: "playing",
      positionMs: 12500,
      updatedAt: pastTime(700),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("STG49K").update({
      title: "Hijacked Room",
      updatedAt: pastTime(600),
    })
  );

  // Charlie (non-member) cannot control playback even in everyone mode
  await assertFails(
    charlieDb.collection("rooms").doc("STG49K").update({
      playbackState: "paused",
      updatedAt: pastTime(500),
    })
  );

  // Host ends room -> terminal state lock prevents any further updates
  await assertSucceeds(
    aliceDb.collection("rooms").doc("STG49K").update({
      status: "ended",
      updatedAt: pastTime(400),
    })
  );
  await assertFails(
    aliceDb.collection("rooms").doc("STG49K").update({
      playbackState: "paused",
      updatedAt: pastTime(300),
    })
  );
});

test("ChatMessage & QueueItem: member scoped creation, query parity, and immutability", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext(CHARLIE_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("RM1001").set(validRoomPayload(ALICE_UID, [ALICE_UID, BOB_UID], "everyone"))
  );

  // Bob sends chat message
  await assertSucceeds(
    bobDb.collection("rooms").doc("RM1001").collection("messages").doc("msg_1").set({
      roomId: "RM1001",
      senderId: BOB_UID,
      senderName: "Bob",
      text: "Ready for movie night!",
      messageType: "text",
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: pastTime(1000),
    })
  );

  // Scoped message list succeeds; unfiltered list fails
  await assertSucceeds(
    aliceDb.collection("rooms").doc("RM1001").collection("messages")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
  await assertFails(aliceDb.collection("rooms").doc("RM1001").collection("messages").get());

  // Messages are immutable (update denied)
  await assertFails(
    bobDb.collection("rooms").doc("RM1001").collection("messages").doc("msg_1").update({
      text: "Edited",
    })
  );

  // Non-member Charlie cannot post message or queue item
  await assertFails(
    charlieDb.collection("rooms").doc("RM1001").collection("messages").doc("msg_2").set({
      roomId: "RM1001",
      senderId: CHARLIE_UID,
      senderName: "Charlie",
      text: "Intruder",
      messageType: "text",
      memberUids: [ALICE_UID, BOB_UID, CHARLIE_UID],
      createdAt: pastTime(1000),
    })
  );

  // Bob adds item to shared queue
  await assertSucceeds(
    bobDb.collection("rooms").doc("RM1001").collection("queue").doc("q_1").set({
      roomId: "RM1001",
      addedByUid: BOB_UID,
      addedByName: "Bob",
      title: "Cool Web Demo",
      sourceType: "web",
      sourceUrl: "https://example.com",
      orderIndex: 1,
      memberUids: [ALICE_UID, BOB_UID],
      createdAt: pastTime(1000),
    })
  );

  await assertSucceeds(
    aliceDb.collection("rooms").doc("RM1001").collection("queue")
      .where("memberUids", "array-contains", ALICE_UID)
      .get()
  );
});

test("RoomParticipant & ScreenFrame: presence and live screen feed permissions", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(
    aliceDb.collection("rooms").doc("SCR999").set(validRoomPayload(ALICE_UID, [ALICE_UID, BOB_UID], "host_only"))
  );

  // Participant can write own presence doc; cannot spoof another user's presence doc
  await assertSucceeds(
    bobDb.collection("rooms").doc("SCR999").collection("participants").doc(BOB_UID).set({
      roomId: "SCR999",
      userId: BOB_UID,
      displayName: "Bob",
      sharingScreen: false,
      memberUids: [ALICE_UID, BOB_UID],
      lastActiveAt: pastTime(1000),
      createdAt: pastTime(1000),
    })
  );
  await assertFails(
    bobDb.collection("rooms").doc("SCR999").collection("participants").doc(ALICE_UID).set({
      roomId: "SCR999",
      userId: ALICE_UID,
      displayName: "Spoofed",
      sharingScreen: false,
      memberUids: [ALICE_UID, BOB_UID],
      lastActiveAt: pastTime(1000),
      createdAt: pastTime(1000),
    })
  );

  // Host can publish screenFeed/latest; Bob (non-host in host_only mode) cannot publish but can read
  await assertSucceeds(
    aliceDb.collection("rooms").doc("SCR999").collection("screenFeed").doc("latest").set({
      roomId: "SCR999",
      sharerId: ALICE_UID,
      sharerName: "Alice",
      frameBase64: "AAAA",
      frameWidth: 360,
      frameHeight: 640,
      sequence: 1,
      active: true,
      updatedAt: pastTime(1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("rooms").doc("SCR999").collection("screenFeed").doc("latest").get()
  );
  await assertFails(
    bobDb.collection("rooms").doc("SCR999").collection("screenFeed").doc("latest").set({
      roomId: "SCR999",
      sharerId: BOB_UID,
      sharerName: "Bob",
      frameBase64: "BBBB",
      frameWidth: 360,
      frameHeight: 640,
      sequence: 2,
      active: true,
      updatedAt: pastTime(500),
    })
  );
});
