const {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} = require("@firebase/rules-unit-testing");
const { test, before, after, beforeEach } = require("node:test");
const fs = require("node:fs");

let testEnv;
const PROJECT_ID = process.env.GCP_PROJECT || "demo-no-project";
const ALICE_UID = "alice_uid_001";
const BOB_UID = "bob_uid_002";

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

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

function makeChannel(ownerId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    name: "Estúdio CineBR",
    handle: "@estudiocinebr",
    bio: "Produção audiovisual, luz e color grading.",
    avatarPreset: "crimson",
    bannerPreset: "cinema",
    subscriberCount: 0,
    videoCount: 0,
    verified: false,
    starter: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

function makeVideo(ownerId, channelId, overrides = {}) {
  const now = new Date(Date.now() - 2000);
  return {
    ownerId,
    channelId,
    channelName: "Estúdio CineBR",
    channelHandle: "@estudiocinebr",
    channelAvatarPreset: "crimson",
    title: "Como iluminar cenas cinematográficas",
    description: "Guia prático de iluminação 3 pontos.",
    category: "Cinema",
    videoUrl: "https://example.com/sample.mp4",
    thumbnailPreset: "cinema",
    durationSeconds: 185,
    accentColorHex: "#FF2E4D",
    chapters: ["00:00|Introdução", "01:10|Setup de luz"],
    viewCount: 0,
    likeCount: 0,
    commentCount: 0,
    shortVideo: false,
    createdAt: now,
    updatedAt: now,
    ...overrides,
  };
}

test("Unauthenticated users cannot read or write any collection", async () => {
  const unauth = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauth.collection("channels").get());
  await assertFails(unauth.collection("videos").get());
  await assertFails(unauth.collection("users").doc(ALICE_UID).get());
  await assertFails(unauth.collection("channels").doc(ALICE_UID).set(makeChannel(ALICE_UID)));
});

test("Private user profile enforces strict owner isolation", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);

  await assertSucceeds(
    alice.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice Mendes",
      email: "alice@example.com",
      channelId: ALICE_UID,
      createdAt: now,
      updatedAt: now,
    })
  );

  // Bob cannot read or list users
  await assertFails(bob.collection("users").doc(ALICE_UID).get());
  await assertFails(alice.collection("users").get());
});

test("Channel creation, owner edit, and atomic subscribe/unsubscribe batch work", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("channels").doc(ALICE_UID).set(makeChannel(ALICE_UID)));

  // Reject ghost field on create
  await assertFails(
    alice.collection("channels").doc("ghost_channel").set(makeChannel(ALICE_UID, { isAdmin: true }))
  );

  // Reject inflated initial subscriberCount
  await assertFails(
    alice.collection("channels").doc("fake_subs").set(makeChannel(ALICE_UID, { subscriberCount: 999 }))
  );

  // Bob cannot spoof subscriberCount without subscription doc
  await assertFails(
    bob.collection("channels").doc(ALICE_UID).update({
      subscriberCount: 1,
      updatedAt: now,
    })
  );

  // Bob subscribes atomically using batch write
  const subBatch = bob.batch();
  subBatch.set(
    bob.collection("users").doc(BOB_UID).collection("subscriptions").doc(ALICE_UID),
    {
      userId: BOB_UID,
      channelId: ALICE_UID,
      channelName: "Estúdio CineBR",
      channelHandle: "@estudiocinebr",
      avatarPreset: "crimson",
      createdAt: now,
    }
  );
  subBatch.update(bob.collection("channels").doc(ALICE_UID), {
    subscriberCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(subBatch.commit());

  // Bob unsubscribes atomically using batch write
  const unsubBatch = bob.batch();
  unsubBatch.delete(bob.collection("users").doc(BOB_UID).collection("subscriptions").doc(ALICE_UID));
  unsubBatch.update(bob.collection("channels").doc(ALICE_UID), {
    subscriberCount: 0,
    updatedAt: now,
  });
  await assertSucceeds(unsubBatch.commit());

  // Bob cannot edit Alice's channel bio
  await assertFails(
    bob.collection("channels").doc(ALICE_UID).update({ bio: "Hacked", updatedAt: now })
  );
});

test("Video upload, like batch, view increment, and comments with likes succeed", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("channels").doc(ALICE_UID).set(makeChannel(ALICE_UID)));
  await assertSucceeds(alice.collection("videos").doc("vid_1").set(makeVideo(ALICE_UID, ALICE_UID)));

  // Reject video creation for someone else's channel
  await assertFails(bob.collection("videos").doc("vid_bad").set(makeVideo(BOB_UID, ALICE_UID)));

  // View count increment +1
  await assertSucceeds(
    bob.collection("videos").doc("vid_1").update({
      viewCount: 1,
      updatedAt: now,
    })
  );

  // Atomic video like by Bob
  const likeBatch = bob.batch();
  likeBatch.set(bob.collection("users").doc(BOB_UID).collection("video_likes").doc("vid_1"), {
    userId: BOB_UID,
    videoId: "vid_1",
    createdAt: now,
  });
  likeBatch.update(bob.collection("videos").doc("vid_1"), {
    likeCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(likeBatch.commit());

  // Bob posts a comment and increments commentCount
  const commentBatch = bob.batch();
  commentBatch.set(bob.collection("videos").doc("vid_1").collection("comments").doc("c_1"), {
    videoId: "vid_1",
    authorId: BOB_UID,
    authorName: "Bob Silva",
    authorHandle: "@bobsilva",
    authorAvatarPreset: "amber",
    text: "Excelente vídeo, iluminação impecável!",
    likeCount: 0,
    pinned: false,
    createdAt: now,
    updatedAt: now,
  });
  commentBatch.update(bob.collection("videos").doc("vid_1"), {
    commentCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(commentBatch.commit());

  // Alice likes Bob's comment atomically
  const cLikeBatch = alice.batch();
  cLikeBatch.set(alice.collection("users").doc(ALICE_UID).collection("comment_likes").doc("c_1"), {
    userId: ALICE_UID,
    videoId: "vid_1",
    commentId: "c_1",
    createdAt: now,
  });
  cLikeBatch.update(alice.collection("videos").doc("vid_1").collection("comments").doc("c_1"), {
    likeCount: 1,
    updatedAt: now,
  });
  await assertSucceeds(cLikeBatch.commit());

  // Bob cannot delete Alice's video
  await assertFails(bob.collection("videos").doc("vid_1").delete());

  // Alice (video owner) can list comments and delete a comment
  await assertSucceeds(alice.collection("videos").doc("vid_1").collection("comments").get());
  await assertSucceeds(alice.collection("videos").doc("vid_1").collection("comments").doc("c_1").delete());
});

test("User subcollection queries strictly enforce ownership", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("subscriptions").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("saved_videos").get());
  await assertSucceeds(alice.collection("users").doc(ALICE_UID).collection("watch_history").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("subscriptions").get());
  await assertFails(bob.collection("users").doc(ALICE_UID).collection("watch_history").get());
});

test("Expanded YouTube categories including Games, Ciência, Esportes, Humor are allowed", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  await assertSucceeds(alice.collection("channels").doc(ALICE_UID).set(makeChannel(ALICE_UID)));
  await assertSucceeds(alice.collection("videos").doc("vid_games").set(makeVideo(ALICE_UID, ALICE_UID, { category: "Games" })));
  await assertSucceeds(alice.collection("videos").doc("vid_sci").set(makeVideo(ALICE_UID, ALICE_UID, { category: "Ciência" })));
  await assertSucceeds(alice.collection("videos").doc("vid_sport").set(makeVideo(ALICE_UID, ALICE_UID, { category: "Esportes" })));
  await assertSucceeds(alice.collection("videos").doc("vid_humor").set(makeVideo(ALICE_UID, ALICE_UID, { category: "Humor" })));
  await assertFails(alice.collection("videos").doc("vid_invalid").set(makeVideo(ALICE_UID, ALICE_UID, { category: "Proibida" })));
});

test("Video owner can repair videoUrl, thumbnailUrl, and durationSeconds; non-owner and spoofing denied", async () => {
  const alice = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bob = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  await assertSucceeds(alice.collection("channels").doc(ALICE_UID).set(makeChannel(ALICE_UID)));
  await assertSucceeds(
    alice.collection("videos").doc("starter_vid_test").set(
      makeVideo(ALICE_UID, ALICE_UID, {
        videoUrl: "https://commondatastorage.googleapis.com/gtv-videos-bucket/sample/old.mp4",
      })
    )
  );

  // Matches exact auto-repair payload in YouVideoRepository.seedStarterCreatorsIfEmpty()
  await assertSucceeds(
    alice.collection("videos").doc("starter_vid_test").update({
      title: "Big Buck Bunny 60fps 4K — Curta Oficial Blender",
      description: "Repaired YouTube source",
      videoUrl: "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
      thumbnailUrl: "https://i.ytimg.com/vi/aqz-KE-bpKQ/hqdefault.jpg",
      durationSeconds: 635,
      shortVideo: false,
      updatedAt: now,
    })
  );

  // Non-owner cannot modify videoUrl or durationSeconds
  await assertFails(
    bob.collection("videos").doc("starter_vid_test").update({
      videoUrl: "https://www.youtube.com/watch?v=dQw4w9WgXcQ",
      durationSeconds: 120,
      updatedAt: now,
    })
  );

  // Owner cannot spoof viewCount or likeCount alongside videoUrl repair
  await assertFails(
    alice.collection("videos").doc("starter_vid_test").update({
      videoUrl: "https://www.youtube.com/watch?v=aqz-KE-bpKQ",
      likeCount: 999,
      updatedAt: now,
    })
  );
});


