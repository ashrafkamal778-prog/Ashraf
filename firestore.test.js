const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_host_123";
const BOB_UID = "bob_guest_456";
const CHARLIE_UID = "charlie_outsider_789";
const MEETING_ID = "miroo-4829";

const [emulatorHost, emulatorPortStr] = (
  process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085"
).split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function pastTime(offsetMs = 5000) {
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

async function seedMeeting(memberUids = [ALICE_UID], status = "ACTIVE") {
  const now = pastTime(10000);
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    await ctx.firestore().collection("meetings").doc(MEETING_ID).set({
      hostId: ALICE_UID,
      hostName: "Alice",
      title: "Global Sync",
      meetingCode: MEETING_ID,
      meetingType: "VIDEO",
      status,
      screenShareActive: false,
      memberUids,
      whiteboardClearVersion: 0,
      createdAt: now,
      updatedAt: now,
    });
  });
}

test("Unauthenticated users are blocked from all collections", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("meetings").doc(MEETING_ID).get());
  await assertFails(unauth.collection("meetings").get());
});

test("User profile enforces strict owner-only read/write and schema", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = pastTime();

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "أحمد",
      preferredLanguage: "ar",
      appLocale: "ar",
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Cross-user read & write denied
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bob.collection("users").doc(ALICE_UID).update({ displayName: "Hack", updatedAt: pastTime(1000) })
  );

  // List denied on users
  await assertFails(alice.collection("users").get());

  // Partial update allowed
  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "en-US",
      updatedAt: pastTime(1000),
    })
  );

  // Future timestamp rejected
  await assertFails(
    alice.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "fr",
      updatedAt: new Date(Date.now() + 60000),
    })
  );
});

test("Meeting creation, invite join, member-scoped list, and terminal status lock", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(8000);

  // Create valid meeting (NO `id` field)
  await assertSucceeds(
    alice.collection("meetings").doc(MEETING_ID).set({
      hostId: ALICE_UID,
      hostName: "Alice",
      title: "Design Meeting",
      meetingCode: MEETING_ID,
      meetingType: "VIDEO",
      status: "ACTIVE",
      screenShareActive: false,
      memberUids: [ALICE_UID],
      whiteboardClearVersion: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject extra @DocumentId field `id`
  await assertFails(
    alice.collection("meetings").doc("bad-meeting").set({
      id: "bad-meeting",
      hostId: ALICE_UID,
      hostName: "Alice",
      title: "Bad Meeting",
      meetingCode: "bad-meeting",
      meetingType: "VIDEO",
      status: "ACTIVE",
      screenShareActive: false,
      memberUids: [ALICE_UID],
      whiteboardClearVersion: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Filtered query matches Kotlin `.whereArrayContains("memberUids", uid)`
  await assertSucceeds(
    alice.collection("meetings").where("memberUids", "array-contains", ALICE_UID).get()
  );
  // Unfiltered list rejected
  await assertFails(alice.collection("meetings").get());

  // Bob joins by invite link (append self to memberUids)
  await assertSucceeds(
    bob.collection("meetings").doc(MEETING_ID).update({
      memberUids: [ALICE_UID, BOB_UID],
      updatedAt: pastTime(2000),
    })
  );

  // Charlie cannot hijack or modify without joining first
  await assertFails(
    charlie.collection("meetings").doc(MEETING_ID).update({
      title: "Hijacked",
      updatedAt: pastTime(1000),
    })
  );

  // Host ends meeting -> terminal lock prevents further updates
  await assertSucceeds(
    alice.collection("meetings").doc(MEETING_ID).update({
      status: "ENDED",
      updatedAt: pastTime(500),
    })
  );
  await assertFails(
    alice.collection("meetings").doc(MEETING_ID).update({
      status: "ACTIVE",
      updatedAt: pastTime(200),
    })
  );
});

test("Subcollections (participants, messages, strokes, boardNotes, games) enforce membership", async () => {
  await seedMeeting([ALICE_UID, BOB_UID]);
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlie = testEnv.authenticatedContext(CHARLIE_UID).firestore();
  const ts = pastTime(4000);

  // Participant self-registration
  await assertSucceeds(
    bob.collection("meetings").doc(MEETING_ID).collection("participants").doc(BOB_UID).set({
      userId: BOB_UID,
      displayName: "Bob",
      languageCode: "en-US",
      cameraEnabled: true,
      micEnabled: true,
      handRaised: false,
      speaking: false,
      score: 0,
      joinedAt: ts,
      updatedAt: ts,
    })
  );

  // Outsider blocked from reading participants or chat
  await assertFails(
    charlie.collection("meetings").doc(MEETING_ID).collection("participants").get()
  );
  await assertFails(
    charlie.collection("meetings").doc(MEETING_ID).collection("messages").get()
  );

  // Bob posts a voice transcript message
  await assertSucceeds(
    bob.collection("meetings").doc(MEETING_ID).collection("messages").doc("msg_1").set({
      senderId: BOB_UID,
      senderName: "Bob",
      originalText: "Hello everyone!",
      sourceLanguage: "en-US",
      sourceType: "VOICE",
      createdAt: ts,
    })
  );

  // Alice adds a whiteboard stroke & sticky note
  await assertSucceeds(
    alice.collection("meetings").doc(MEETING_ID).collection("strokes").doc("stroke_1").set({
      authorId: ALICE_UID,
      colorHex: 0xff4f46e5,
      strokeWidth: 4.5,
      clearVersion: 0,
      eraser: false,
      pointsFlat: [0.1, 0.2, 0.3, 0.4],
      createdAt: ts,
    })
  );
  await assertSucceeds(
    alice.collection("meetings").doc(MEETING_ID).collection("boardNotes").doc("note_1").set({
      authorId: ALICE_UID,
      authorName: "Alice",
      originalText: "مرحباً بكم في الاجتماع",
      sourceLanguage: "ar",
      posX: 0.2,
      posY: 0.3,
      colorHex: 0xfffef3c7,
      clearVersion: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Alice creates a game round and Bob submits an answer
  await assertSucceeds(
    alice.collection("meetings").doc(MEETING_ID).collection("games").doc("game_1").set({
      hostId: ALICE_UID,
      gameType: "TRIVIA",
      status: "ACTIVE",
      questionText: "What is the capital of Egypt?",
      questionLanguage: "en-US",
      options: ["Cairo", "Alexandria", "Luxor", "Giza"],
      correctIndex: 0,
      hintText: "Largest city in Africa",
      roundNumber: 1,
      answeredBy: [],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bob.collection("meetings").doc(MEETING_ID).collection("games").doc("game_1").update({
      answeredBy: [BOB_UID],
      winnerName: "Bob",
      status: "FINISHED",
      updatedAt: pastTime(500),
    })
  );
});
