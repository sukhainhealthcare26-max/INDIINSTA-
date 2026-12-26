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
const POST_ID = "post-1";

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

test("Unauthenticated user cannot read or write post comments", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("posts").doc(POST_ID).collection("comments").get());
  await assertFails(
    unauthDb.collection("posts").doc(POST_ID).collection("comments").doc("cmt_1").set({
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice",
      text: "Unauthorized comment",
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Authenticated user can create, query (orderBy createdAt), react/like, and delete own comment", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const commentsCol = aliceDb.collection("posts").doc(POST_ID).collection("comments");

  // Matches Kotlin FirestoreCommentService.addComment payload (no "id" key)
  await assertSucceeds(
    commentsCol.doc("cmt_alice_1").set({
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice_adventures",
      authorAvatarUrl: "https://example.com/alice.jpg",
      text: "Golden hour lighting is unreal! ✨",
      likesCount: 0,
      reactions: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // Matches Kotlin FirestoreCommentService.observeComments query
  await assertSucceeds(commentsCol.orderBy("createdAt", "asc").get());

  // Bob can react/like Alice's comment without modifying authorName or text
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const bobCommentRef = bobDb.collection("posts").doc(POST_ID).collection("comments").doc("cmt_alice_1");
  await assertSucceeds(
    bobCommentRef.update({
      reactions: ["🔥"],
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Alice can delete her own comment
  await assertSucceeds(commentsCol.doc("cmt_alice_1").delete());
});

test("Security bounds: rejects UID spoofing, shadow fields, oversized text, and cross-user text edits/deletes", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 5000);
  const aliceComments = aliceDb.collection("posts").doc(POST_ID).collection("comments");

  // 1. UID spoofing rejected
  await assertFails(
    aliceComments.doc("cmt_spoof").set({
      postId: POST_ID,
      userId: BOB_UID,
      authorName: "bob",
      text: "Spoofed",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 2. Shadow/extra field rejected (including forbidden @DocumentId "id" key)
  await assertFails(
    aliceComments.doc("cmt_shadow").set({
      id: "cmt_shadow",
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice",
      text: "Has forbidden id field",
      createdAt: created,
      updatedAt: created,
    })
  );

  // 3. Empty or oversized text rejected
  await assertFails(
    aliceComments.doc("cmt_empty").set({
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice",
      text: "",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertFails(
    aliceComments.doc("cmt_huge").set({
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice",
      text: "a".repeat(1001),
      createdAt: created,
      updatedAt: created,
    })
  );

  // Seed valid Alice comment
  await assertSucceeds(
    aliceComments.doc("cmt_valid").set({
      postId: POST_ID,
      userId: ALICE_UID,
      authorName: "alice",
      text: "Original comment",
      likesCount: 0,
      reactions: [],
      createdAt: created,
      updatedAt: created,
    })
  );

  // 4. Bob cannot alter Alice's comment text or delete Alice's comment
  const bobRef = bobDb.collection("posts").doc(POST_ID).collection("comments").doc("cmt_valid");
  await assertFails(
    bobRef.update({
      text: "Hijacked comment!",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobRef.delete());

  // 5. Alice cannot mutate immutable createdAt
  await assertFails(
    aliceComments.doc("cmt_valid").update({
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Unauthenticated user cannot read or publish ephemeral stories", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const now = new Date();
  await assertFails(unauthDb.collection("stories").get());
  await assertFails(
    unauthDb.collection("stories").doc("story_unauth").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: new Date(now.getTime() - 1000),
      expiresAt: new Date(now.getTime() + 24 * 3600 * 1000),
    })
  );
});

test("Authenticated user can publish 15s video and photo stories with 24h TTL, query active stories, and delete own story", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();
  const created = new Date(now.getTime() - 2000);
  const expiresAt24h = new Date(now.getTime() + 24 * 3600 * 1000);

  // Publish 15-second ephemeral video story matching FirestoreStory.toCreateMap()
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_alice_vid_1").set({
      userId: ALICE_UID,
      username: "alice_adventures",
      userAvatarUrl: "https://example.com/alice.jpg",
      mediaUrl: "file:///data/user/0/com.aistudio.instagramclone.igapp/files/stories/story_15s.mp4",
      thumbnailUrl: "",
      mediaType: "video",
      durationSeconds: 15,
      caption: "15s Golden Hour Sunset 🌅",
      filterName: "Warm Sunset",
      createdAt: created,
      expiresAt: expiresAt24h,
    })
  );

  // Query active stories matching Kotlin FirestoreStoryService.observeActiveStories()
  await assertSucceeds(
    bobDb.collection("stories")
      .where("expiresAt", ">", new Date(now.getTime() - 5000))
      .orderBy("expiresAt", "asc")
      .get()
  );

  // Stories are immutable once published
  await assertFails(
    aliceDb.collection("stories").doc("story_alice_vid_1").update({ caption: "Edited" })
  );

  // Cross-user delete is forbidden
  await assertFails(bobDb.collection("stories").doc("story_alice_vid_1").delete());

  // Creator can delete their own story
  await assertSucceeds(aliceDb.collection("stories").doc("story_alice_vid_1").delete());
});

test("Story security bounds: rejects >15s duration, invalid TTL expiresAt, invalid mediaType, shadow id field, and UID spoofing", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const now = new Date();
  const created = new Date(now.getTime() - 2000);
  const validExpiry = new Date(now.getTime() + 24 * 3600 * 1000);

  // Duration > 15 seconds rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_too_long").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "file:///stories/long.mp4",
      mediaType: "video",
      durationSeconds: 16,
      createdAt: created,
      expiresAt: validExpiry,
    })
  );

  // Duration < 1 second rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_zero_sec").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "file:///stories/zero.mp4",
      mediaType: "video",
      durationSeconds: 0,
      createdAt: created,
      expiresAt: validExpiry,
    })
  );

  // Invalid TTL (e.g. 48 hours instead of 24h) rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_bad_ttl").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: new Date(now.getTime() + 48 * 3600 * 1000),
    })
  );

  // Already-expired TTL rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_past_ttl").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: new Date(now.getTime() - 60000),
    })
  );

  // Invalid mediaType rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_bad_type").set({
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "https://example.com/story.gif",
      mediaType: "gif",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: validExpiry,
    })
  );

  // Forbidden shadow "id" key rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_shadow_id").set({
      id: "story_shadow_id",
      userId: ALICE_UID,
      username: "alice",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: validExpiry,
    })
  );

  // UID spoofing rejected
  await assertFails(
    aliceDb.collection("stories").doc("story_spoof").set({
      userId: BOB_UID,
      username: "bob",
      mediaUrl: "https://example.com/story.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: validExpiry,
    })
  );
});

test("Follow/Unfollow mechanism updates /users/{uid}/following and followersCount/followingCount securely", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Create Alice & Bob profile documents (own UID, no forbidden "id" key)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      username: "alice",
      displayName: "Alice",
      avatarUrl: "https://example.com/alice.jpg",
      bio: "Travel photographer",
      followersCount: 10,
      followingCount: 0,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      username: "bob",
      displayName: "Bob",
      avatarUrl: "https://example.com/bob.jpg",
      bio: "Mountain hiker",
      followersCount: 5,
      followingCount: 2,
      updatedAt: ts,
    })
  );

  // Unauthenticated follow rejected
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      followedAt: ts,
    })
  );

  // Alice follows Bob: writes /users/alice/following/bob, increments Alice.followingCount and Bob.followersCount
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      targetDisplayName: "Bob",
      targetAvatarUrl: "https://example.com/bob.jpg",
      followedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      followingCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 6,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Cross-user privacy: Bob cannot read or write Alice's /following subcollection
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("following").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("following").doc("charlie").delete()
  );

  // Alice cannot tamper with Bob's username, bio, or artificially inflate followersCount by +100
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 106,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(BOB_UID).update({
      bio: "Hijacked bio",
      followersCount: 7,
    })
  );

  // Alice unfollows Bob: deletes follow doc and decrements counts
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).delete()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      followingCount: 0,
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(BOB_UID).update({
      followersCount: 5,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("FCM token registration and real-time notifications enforce privacy, senderId integrity, and read-only updates", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Unauthenticated cannot register FCM token or read/write notifications
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_android_1").set({
      token: "fcm_token_xyz",
      platform: "android",
      topics: ["likes", "comments", "follows"],
      updatedAt: ts,
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("notifications").get());

  // Alice registers her FCM device token + all push topics (including comments and messages)
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_android_1").set({
      token: "fcm_token_alice_abc",
      platform: "android",
      topics: ["likes", "comments", "follows", "messages"],
      updatedAt: ts,
    })
  );

  // Bob cannot read or overwrite Alice's FCM tokens
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("fcmTokens").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("fcmTokens").doc("tok_bob").set({
      token: "hijack",
      platform: "android",
      updatedAt: ts,
    })
  );

  // Bob triggers real-time "follow", "comment", and "message" notifications to Alice's inbox
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_follow_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      senderAvatarUrl: "https://example.com/bob.jpg",
      type: "follow",
      title: "👤 New Follower",
      body: "bob started following you.",
      targetId: "bob",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_comment_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      senderAvatarUrl: "https://example.com/bob.jpg",
      type: "comment",
      title: "💬 New Comment from bob",
      body: "Amazing golden hour shot!",
      targetId: "post_alice_1",
      targetPostImageUrl: "https://example.com/post.jpg",
      read: false,
      createdAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_message_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      senderAvatarUrl: "https://example.com/bob.jpg",
      type: "message",
      title: "✉️ Message from bob",
      body: "Hey Alice, did you get the RAW photos?",
      targetId: "conv_alice_bob",
      targetPostImageUrl: "",
      read: false,
      createdAt: ts,
    })
  );

  // Security bounds: rejects senderId spoofing, shadow "id" field, and invalid type
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_spoof").set({
      recipientId: ALICE_UID,
      senderId: ALICE_UID,
      senderUsername: "alice",
      type: "like",
      title: "Spoof",
      body: "Spoofed",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_shadow").set({
      id: "notif_shadow",
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      type: "comment",
      title: "Shadow",
      body: "Shadow field",
      read: false,
      createdAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_bad_type").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      type: "system_admin",
      title: "Bad type",
      body: "Invalid type",
      read: false,
      createdAt: ts,
    })
  );

  // Cross-user privacy: Bob cannot list Alice's notifications or mark comment/message notifications read
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("notifications").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_comment_1").update({ read: true })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_message_1").update({ read: true })
  );

  // Alice lists her notifications ordered by createdAt desc and marks follow, comment, and message read
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_follow_1").update({ read: true })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_comment_1").update({ read: true })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_message_1").update({ read: true })
  );

  // Alice cannot alter immutable notification body/type when updating
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_comment_1").update({
      body: "Tampered body",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_message_1").update({
      type: "like",
    })
  );
});

test("User blocking in Firestore hides posts, blocks profile interactions, and restores access on unblock", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 2000);

  // Setup Alice & Bob profiles + Alice's post
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      username: "alice",
      displayName: "Alice",
      avatarUrl: "https://example.com/alice.jpg",
      bio: "Nature shots",
      followersCount: 10,
      followingCount: 0,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      username: "bob",
      displayName: "Bob",
      avatarUrl: "https://example.com/bob.jpg",
      bio: "Hiker",
      followersCount: 4,
      followingCount: 0,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_alice_1").set({
      userId: ALICE_UID,
      authorName: "alice",
      authorAvatarUrl: "https://example.com/alice.jpg",
      imageUrl: "https://example.com/sunset.jpg",
      caption: "Golden hour canyon",
      location: "Utah",
      likesCount: 0,
      filterId: "original",
      filterIntensity: 1.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Before block: Bob can view Alice's profile, list Alice's posts, follow Alice, and notify Alice
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").orderBy("createdAt", "desc").get()
  );

  // Unauthenticated cannot write/list blocked users
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("blocked").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      blockedAt: ts,
    })
  );

  // Self-block & shadow 'id' key rejected
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(ALICE_UID).set({
      targetUserId: ALICE_UID,
      targetUsername: "alice",
      blockedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      id: BOB_UID,
      targetUserId: BOB_UID,
      targetUsername: "bob",
      blockedAt: ts,
    })
  );

  // Alice blocks Bob (matching BlockedUserRecord.toCreateMap())
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      targetDisplayName: "Bob",
      targetAvatarUrl: "https://example.com/bob.jpg",
      blockedAt: ts,
    })
  );

  // Alice can list her blocked users; Bob cannot list Alice's blocked collection
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").orderBy("blockedAt", "desc").get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("blocked").get());

  // Blocked Bob CANNOT read Alice's /posts collection or individual post
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").orderBy("createdAt", "desc").get()
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_alice_1").get());

  // Blocked Bob CANNOT like Alice's post
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_alice_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Blocked Bob CANNOT get Alice's profile, update her followersCount, follow her, or send her notifications
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      followersCount: 11,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetUserId: ALICE_UID,
      targetUsername: "alice",
      followedAt: ts,
    })
  );
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_blocked").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob",
      type: "follow",
      title: "Blocked Follow",
      body: "Should be denied",
      read: false,
      createdAt: ts,
    })
  );

  // Alice cannot follow Bob while she has him blocked either
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("following").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      followedAt: ts,
    })
  );

  // Alice unblocks Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).delete()
  );

  // After unblock: Bob can view Alice's profile, read her posts, like, follow, and notify her again
  await assertSucceeds(bobDb.collection("users").doc(ALICE_UID).get());
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("posts").orderBy("createdAt", "desc").get()
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).collection("following").doc(ALICE_UID).set({
      targetUserId: ALICE_UID,
      targetUsername: "alice",
      followedAt: ts,
    })
  );
});

test("Real-time direct messaging: participants can create conversations, stream messages, mark read, while non-participants and shadow keys are rejected", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid_789").firestore();
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const ts = new Date(Date.now() - 3000);
  const convId = "conv_alice_uid_123_bob_uid_456";

  // 1. Unauthenticated cannot query conversations or send messages
  await assertFails(unauthDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get());
  await assertFails(
    unauthDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: ts,
    })
  );

  // 2. Atomic batch create: conversation + first message (mirrors FirestoreDirectMessageService.sendMessage, NO "id" field)
  const convRef = aliceDb.collection("conversations").doc(convId);
  const msg1Ref = convRef.collection("messages").doc("msg_alice_1");
  const batch = aliceDb.batch();
  batch.set(convRef, {
    participantIds: [ALICE_UID, BOB_UID],
    participantUsernames: ["alice", "bob"],
    participantAvatarUrls: ["https://example.com/a.jpg", "https://example.com/b.jpg"],
    lastMessage: "Hey Bob, live from Firestore!",
    lastMessageSenderId: ALICE_UID,
    lastMessageSenderUsername: "alice",
    lastMessageTime: ts,
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(msg1Ref, {
    conversationId: convId,
    senderId: ALICE_UID,
    senderUsername: "alice",
    senderAvatarUrl: "https://example.com/a.jpg",
    text: "Hey Bob, live from Firestore!",
    createdAt: ts,
    read: false,
  });
  await assertSucceeds(batch.commit());

  // 3. Participant queries mirror Kotlin observeConversations & observeMessages
  await assertSucceeds(
    aliceDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").where("participantIds", "array-contains", BOB_UID).get()
  );
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").orderBy("createdAt", "asc").get()
  );

  // 4. Non-participant Charlie CANNOT read conversation, list messages, update conversation, or inject a message
  await assertFails(charlieDb.collection("conversations").doc(convId).get());
  await assertFails(
    charlieDb.collection("conversations").where("participantIds", "array-contains", ALICE_UID).get()
  );
  await assertFails(charlieDb.collection("conversations").get());
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").orderBy("createdAt", "asc").get()
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_charlie_spoof").set({
      conversationId: convId,
      senderId: "charlie_uid_789",
      senderUsername: "charlie",
      text: "Intruder!",
      createdAt: ts,
      read: false,
    })
  );

  // 5. Bob (recipient) marks Alice's message read, and sends reply updating parent conversation atomically
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_alice_1").update({
      read: true,
    })
  );
  const replyTs = new Date(Date.now() - 1000);
  const bobBatch = bobDb.batch();
  bobBatch.update(bobDb.collection("conversations").doc(convId), {
    lastMessage: "Received loud and clear!",
    lastMessageSenderId: BOB_UID,
    lastMessageSenderUsername: "bob",
    lastMessageTime: replyTs,
    updatedAt: replyTs,
  });
  bobBatch.set(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_bob_2"),
    {
      conversationId: convId,
      senderId: BOB_UID,
      senderUsername: "bob",
      senderAvatarUrl: "https://example.com/b.jpg",
      text: "Received loud and clear!",
      createdAt: replyTs,
      read: false,
    }
  );
  await assertSucceeds(bobBatch.commit());

  // 6. Security guards:
  // - Bob cannot alter Alice's message text
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_alice_1").update({
      text: "Tampered text",
    })
  );
  // - Alice cannot mutate participantIds or createdAt on conversation update
  await assertFails(
    aliceDb.collection("conversations").doc(convId).update({
      participantIds: [ALICE_UID],
      updatedAt: new Date(Date.now() - 500),
    })
  );
  // - Forbidden @DocumentId "id" key in message or conversation rejected
  await assertFails(
    aliceDb.collection("conversations").doc("conv_with_id").set({
      id: "conv_with_id",
      participantIds: [ALICE_UID, BOB_UID],
      createdAt: ts,
      updatedAt: ts,
    })
  );
  await assertFails(
    aliceDb.collection("conversations").doc(convId).collection("messages").doc("msg_with_id").set({
      id: "msg_with_id",
      conversationId: convId,
      senderId: ALICE_UID,
      text: "Has forbidden id",
      createdAt: ts,
      read: false,
    })
  );
  // - Orphaned message without parent conversation rejected
  await assertFails(
    aliceDb.collection("conversations").doc("nonexistent_conv").collection("messages").doc("msg_orphan").set({
      conversationId: "nonexistent_conv",
      senderId: ALICE_UID,
      text: "Orphan message",
      createdAt: ts,
      read: false,
    })
  );
});

test("CameraX photo/video feed posts and handle/displayName profile queries succeed under rules", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 2000);

  // Seed user profiles searchable by username and displayName
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      username: "elena.design",
      displayName: "Elena Rostova",
      avatarUrl: "https://example.com/elena.jpg",
      bio: "UI/UX & Photography",
      followersCount: 1200,
      followingCount: 150,
      updatedAt: ts,
    })
  );

  await assertSucceeds(
    aliceDb.collection("users").where("username", ">=", "elena").where("username", "<=", "elena\uf8ff").get()
  );
  await assertSucceeds(
    bobDb.collection("users").orderBy("displayName").startAt("Elena").endAt("Elena\uf8ff").get()
  );

  // Publish CameraX video post under /users/{uid}/posts/{postId}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_camerax_vid_1").set({
      userId: ALICE_UID,
      authorName: "elena.design",
      authorAvatarUrl: "https://example.com/elena.jpg",
      imageUrl: "https://example.com/poster.jpg",
      mediaType: "video",
      videoUrl: "file:///data/user/0/app/files/feed_videos/clip.mp4",
      caption: "Morning walk captured with CameraX",
      likesCount: 0,
      filterId: "original",
      filterIntensity: 1.0,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Reject invalid mediaType
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_invalid_media").set({
      userId: ALICE_UID,
      authorName: "elena.design",
      imageUrl: "https://example.com/poster.jpg",
      mediaType: "executable",
      caption: "Invalid",
      likesCount: 0,
      createdAt: ts,
      updatedAt: ts,
    })
  );
});

test("End-to-End Encrypted Chat: public keys, encrypted message ciphertext/iv payloads succeed and ciphertexts remain immutable", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const charlieDb = testEnv.authenticatedContext("charlie_uid_789").firestore();
  const ts = new Date(Date.now() - 2000);
  const convId = "conv_e2ee_alice_bob";
  const alicePubKey = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEAliceDemoPublicKeyBase64Value123456";
  const bobPubKey = "MFkwEwYHKoZIzj0CAQYIKoZIzj0DAQcDQgAEBobDemoPublicKeyBase64Value78901234";

  // 1. Alice and Bob publish their E2EE public identity keys to /users/{uid}
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).set({
      username: "alice",
      displayName: "Alice",
      followersCount: 1,
      followingCount: 1,
      e2eePublicKey: alicePubKey,
      updatedAt: ts,
    })
  );
  await assertSucceeds(
    bobDb.collection("users").doc(BOB_UID).set({
      username: "bob",
      displayName: "Bob",
      followersCount: 1,
      followingCount: 1,
      e2eePublicKey: bobPubKey,
      updatedAt: ts,
    })
  );

  // Non-owner cannot spoof/overwrite Alice's e2eePublicKey
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).update({
      e2eePublicKey: bobPubKey,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // 2. Alice creates E2EE conversation and sends AES-GCM ciphertext payload (zero plaintext)
  const convRef = aliceDb.collection("conversations").doc(convId);
  const msgRef = convRef.collection("messages").doc("msg_e2ee_1");
  const batch = aliceDb.batch();
  batch.set(convRef, {
    participantIds: [ALICE_UID, BOB_UID],
    participantUsernames: ["alice", "bob"],
    participantAvatarUrls: ["https://example.com/a.jpg", "https://example.com/b.jpg"],
    lastMessage: "🔒 Encrypted message",
    lastMessageSenderId: ALICE_UID,
    lastMessageSenderUsername: "alice",
    lastMessageTime: ts,
    isEncrypted: true,
    encryptionVersion: "e2ee-v1",
    lastMessageCiphertext: "dGVzdF9jaXBoZXJ0ZXh0X2Jhc2U2NA==",
    lastMessageIv: "MTIzNDU2Nzg5MDEy",
    participantPublicKeys: {
      [ALICE_UID]: alicePubKey,
      [BOB_UID]: bobPubKey,
    },
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(msgRef, {
    conversationId: convId,
    senderId: ALICE_UID,
    senderUsername: "alice",
    senderAvatarUrl: "https://example.com/a.jpg",
    text: "🔒 Encrypted message",
    ciphertext: "dGVzdF9jaXBoZXJ0ZXh0X2Jhc2U2NA==",
    iv: "MTIzNDU2Nzg5MDEy",
    encryptionVersion: "e2ee-v1",
    senderPublicKey: alicePubKey,
    createdAt: ts,
    read: false,
  });
  await assertSucceeds(batch.commit());

  // 3. Bob can mark encrypted message read, but CANNOT mutate ciphertext or iv
  await assertSucceeds(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_e2ee_1").update({
      read: true,
    })
  );
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_e2ee_1").update({
      read: true,
      ciphertext: "dGFtcGVyZWQ=",
    })
  );
  await assertFails(
    charlieDb.collection("conversations").doc(convId).collection("messages").doc("msg_e2ee_1").get()
  );
});

test("Live Video: authenticated host broadcasts, viewers join/like/comment, and unauthorized mutations are rejected", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 2000);
  const liveId = "live_alice_session_1";

  // 1. Unauthenticated access denied
  await assertFails(unauthDb.collection("liveStreams").get());
  await assertFails(
    unauthDb.collection("liveStreams").doc(liveId).set({
      hostUserId: ALICE_UID,
      hostUsername: "alice",
      title: "Unauthorized Live",
      isLive: true,
      viewerCount: 1,
      likesCount: 0,
      startedAt: now,
    })
  );

  // 2. Host creates an active live video broadcast
  await assertSucceeds(
    aliceDb.collection("liveStreams").doc(liveId).set({
      hostUserId: ALICE_UID,
      hostUsername: "alice",
      hostAvatarUrl: "https://example.com/alice.jpg",
      title: "Sunset Sketching Live 🎨",
      isLive: true,
      viewerCount: 1,
      likesCount: 0,
      streamUrl: "https://storage.googleapis.com/gtv-videos-bucket/sample/ForBiggerBlazes.mp4",
      thumbnailUrl: "https://example.com/thumb.jpg",
      startedAt: now,
      updatedAt: now,
    })
  );

  // UID spoofing & extra field rejected
  await assertFails(
    bobDb.collection("liveStreams").doc("live_spoof").set({
      hostUserId: ALICE_UID,
      hostUsername: "alice",
      title: "Spoofed Stream",
      isLive: true,
      viewerCount: 1,
      likesCount: 0,
      startedAt: now,
    })
  );

  // 3. Viewer Bob can query active live streams, increment viewerCount & likesCount, and send live comment
  await assertSucceeds(
    bobDb.collection("liveStreams").where("isLive", "==", true).get()
  );
  await assertSucceeds(
    bobDb.collection("liveStreams").doc(liveId).update({
      viewerCount: 2,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("liveStreams").doc(liveId).update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertSucceeds(
    bobDb.collection("liveStreams").doc(liveId).collection("comments").doc("lcmt_1").set({
      liveStreamId: liveId,
      senderId: BOB_UID,
      senderUsername: "bob",
      senderAvatarUrl: "https://example.com/bob.jpg",
      text: "So inspiring!! 🔥",
      isReaction: false,
      createdAt: new Date(Date.now() - 1000),
    })
  );

  // Viewer cannot end host's broadcast or spoof senderId in comment
  await assertFails(
    bobDb.collection("liveStreams").doc(liveId).update({
      isLive: false,
      endedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("liveStreams").doc(liveId).collection("comments").doc("lcmt_spoof").set({
      liveStreamId: liveId,
      senderId: ALICE_UID,
      senderUsername: "alice",
      text: "Spoofed comment",
      createdAt: new Date(Date.now() - 500),
    })
  );

  // 4. Host can end the broadcast cleanly
  await assertSucceeds(
    aliceDb.collection("liveStreams").doc(liveId).update({
      isLive: false,
      endedAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Real-time Post Likes: per-user boolean toggle and post counter updates succeed while unauthorized/tampered writes fail", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date(Date.now() - 1000);

  // 1. Unauthenticated reads/writes denied
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("likedPosts").get());
  await assertFails(unauthDb.collection("posts").doc(POST_ID).get());
  await assertFails(
    unauthDb.collection("posts").doc(POST_ID).set({
      postId: POST_ID,
      likesCount: 1,
      updatedAt: now,
    })
  );

  // 2. Alice atomically toggles like ON (boolean true + counter 129)
  const aliceBatchLike = aliceDb.batch();
  aliceBatchLike.set(
    aliceDb.collection("users").doc(ALICE_UID).collection("likedPosts").doc(POST_ID),
    {
      postId: POST_ID,
      userId: ALICE_UID,
      liked: true,
      updatedAt: now,
    }
  );
  aliceBatchLike.set(aliceDb.collection("posts").doc(POST_ID), {
    postId: POST_ID,
    likesCount: 129,
    updatedAt: now,
  });
  await assertSucceeds(aliceBatchLike.commit());

  // 3. Alice queries her likedPosts and global post counters
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("likedPosts").get());
  await assertSucceeds(aliceDb.collection("posts").get());

  // 4. Cross-user isolation: Bob cannot read or mutate Alice's likedPosts
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("likedPosts").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("likedPosts").doc(POST_ID).set({
      postId: POST_ID,
      userId: ALICE_UID,
      liked: false,
      updatedAt: now,
    })
  );

  // 5. Reject @DocumentId "id" key and negative / arbitrary counter jumps (> +/-1)
  await assertFails(
    bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc("post-2").set({
      id: "post-2",
      postId: "post-2",
      userId: BOB_UID,
      liked: true,
      updatedAt: now,
    })
  );
  await assertFails(
    bobDb.collection("posts").doc(POST_ID).update({
      likesCount: 200,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // 6. Bob likes the same post (+1 -> 130) and Alice unlikes (-1 -> 129, liked: false)
  const bobBatchLike = bobDb.batch();
  bobBatchLike.set(
    bobDb.collection("users").doc(BOB_UID).collection("likedPosts").doc(POST_ID),
    {
      postId: POST_ID,
      userId: BOB_UID,
      liked: true,
      updatedAt: new Date(Date.now() - 500),
    }
  );
  bobBatchLike.update(bobDb.collection("posts").doc(POST_ID), {
    likesCount: 130,
    updatedAt: new Date(Date.now() - 500),
  });
  await assertSucceeds(bobBatchLike.commit());

  const aliceBatchUnlike = aliceDb.batch();
  aliceBatchUnlike.update(
    aliceDb.collection("users").doc(ALICE_UID).collection("likedPosts").doc(POST_ID),
    {
      liked: false,
      updatedAt: new Date(Date.now() - 200),
    }
  );
  aliceBatchUnlike.update(aliceDb.collection("posts").doc(POST_ID), {
    likesCount: 129,
    updatedAt: new Date(Date.now() - 200),
  });
  await assertSucceeds(aliceBatchUnlike.commit());
});

test("Direct messaging: blocking prevents 1:1 conversations/messages and unsend clears parent preview cleanly", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const ts = new Date(Date.now() - 3000);
  const convId = "conv_block_and_unsend";

  // 1. Alice blocks Bob
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      blockedAt: ts,
    })
  );

  // 2. Bob CANNOT create a 1:1 conversation or message Alice while blocked
  await assertFails(
    bobDb.collection("conversations").doc(convId).set({
      participantIds: [ALICE_UID, BOB_UID],
      participantUsernames: ["alice", "bob"],
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // 3. Alice unblocks Bob -> conversation & message creation now succeed
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).delete()
  );

  const convRef = aliceDb.collection("conversations").doc(convId);
  const msgRef = convRef.collection("messages").doc("msg_unsend_1");
  const batch = aliceDb.batch();
  batch.set(convRef, {
    participantIds: [ALICE_UID, BOB_UID],
    participantUsernames: ["alice", "bob"],
    lastMessage: "Temporary note",
    lastMessageSenderId: ALICE_UID,
    lastMessageSenderUsername: "alice",
    lastMessageTime: ts,
    isEncrypted: true,
    encryptionVersion: "e2ee-v1",
    lastMessageCiphertext: "dGVtcA==",
    lastMessageIv: "MTIzNDU2Nzg5MDEy",
    createdAt: ts,
    updatedAt: ts,
  });
  batch.set(msgRef, {
    conversationId: convId,
    senderId: ALICE_UID,
    senderUsername: "alice",
    text: "Temporary note",
    ciphertext: "dGVtcA==",
    iv: "MTIzNDU2Nzg5MDEy",
    encryptionVersion: "e2ee-v1",
    createdAt: ts,
    read: false,
  });
  await assertSucceeds(batch.commit());

  // 4. Bob cannot delete Alice's message, Alice can delete it and clear parent snippet
  await assertFails(
    bobDb.collection("conversations").doc(convId).collection("messages").doc("msg_unsend_1").delete()
  );
  await assertSucceeds(msgRef.delete());
  await assertSucceeds(
    convRef.update({
      lastMessage: "",
      lastMessageSenderId: "",
      lastMessageSenderUsername: "",
      lastMessageTime: new Date(Date.now() - 1000),
      lastMessageCiphertext: "",
      lastMessageIv: "",
      updatedAt: new Date(Date.now() - 1000),
    })
  );
});

test("Hashtag posts: unauthenticated users denied; authenticated users can publish, query by array-contains hashtag, like, and delete own posts", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const created = new Date(Date.now() - 3000);

  // Unauthenticated reads & writes rejected
  await assertFails(unauthDb.collection("hashtagPosts").where("hashtags", "array-contains", "travel").get());
  await assertFails(
    unauthDb.collection("hashtagPosts").doc("hash_unauth").set({
      userId: ALICE_UID,
      authorName: "alice",
      imageUrl: "https://example.com/p.jpg",
      hashtags: ["travel"],
      likesCount: 0,
      createdAt: created,
    })
  );

  // Invalid hashtag payloads rejected (empty hashtags, >20 hashtags, UID spoofing, extra @DocumentId id field)
  await assertFails(
    aliceDb.collection("hashtagPosts").doc("hash_empty").set({
      userId: ALICE_UID,
      authorName: "alice",
      imageUrl: "https://example.com/p.jpg",
      hashtags: [],
      likesCount: 0,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("hashtagPosts").doc("hash_spoof").set({
      userId: BOB_UID,
      authorName: "bob",
      imageUrl: "https://example.com/p.jpg",
      hashtags: ["travel"],
      likesCount: 0,
      createdAt: created,
    })
  );
  await assertFails(
    aliceDb.collection("hashtagPosts").doc("hash_id_field").set({
      id: "hash_id_field",
      userId: ALICE_UID,
      authorName: "alice",
      imageUrl: "https://example.com/p.jpg",
      hashtags: ["travel"],
      likesCount: 0,
      createdAt: created,
    })
  );

  // Valid create on /users/{uid}/posts/{postId} with optional hashtags and /hashtagPosts/{postId}
  const postPayload = {
    userId: ALICE_UID,
    authorName: "alice_adventures",
    authorAvatarUrl: "https://example.com/alice.jpg",
    imageUrl: "https://example.com/alps.jpg",
    mediaType: "photo",
    caption: "Morning mist in the Alps #travel #mountains #sunrise",
    location: "Dolomites",
    hashtags: ["travel", "mountains", "sunrise"],
    likesCount: 0,
    filterId: "original",
    filterIntensity: 1.0,
    createdAt: created,
    updatedAt: created,
  };
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("posts").doc("post_alps_1").set(postPayload));
  await assertSucceeds(aliceDb.collection("hashtagPosts").doc("post_alps_1").set(postPayload));

  // Authenticated user Bob queries posts by hashtag using array-contains
  await assertSucceeds(
    bobDb.collection("hashtagPosts").where("hashtags", "array-contains", "travel").limit(40).get()
  );

  // Unblocked user Bob can increment likesCount by 1; cannot alter caption or delete Alice's post
  await assertSucceeds(
    bobDb.collection("hashtagPosts").doc("post_alps_1").update({
      likesCount: 1,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    bobDb.collection("hashtagPosts").doc("post_alps_1").update({
      caption: "Tampered caption",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("hashtagPosts").doc("post_alps_1").delete());

  // Blocked user cannot `get` Alice's hashtag post
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob",
      blockedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(bobDb.collection("hashtagPosts").doc("post_alps_1").get());

  // Alice can update her own hashtags and delete her post
  await assertSucceeds(
    aliceDb.collection("hashtagPosts").doc("post_alps_1").update({
      hashtags: ["travel", "dolomites"],
      updatedAt: new Date(Date.now() - 200),
    })
  );
  await assertSucceeds(aliceDb.collection("hashtagPosts").doc("post_alps_1").delete());
});

test("Story emoji reactions enforce auth, block list, valid payload keys, and allow story_reaction notifications", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const now = new Date();
  const created = new Date(now.getTime() - 2000);
  const storyRef = aliceDb.collection("stories").doc("story_sunset_1");

  // Seed active story by Alice
  await assertSucceeds(
    storyRef.set({
      userId: ALICE_UID,
      username: "alice_adventures",
      userAvatarUrl: "https://example.com/alice.jpg",
      mediaUrl: "https://example.com/sunset.jpg",
      mediaType: "photo",
      durationSeconds: 5,
      createdAt: created,
      expiresAt: new Date(now.getTime() + 24 * 3600 * 1000),
    })
  );

  // Unauthenticated cannot read or write story reactions
  await assertFails(unauthDb.collection("stories").doc("story_sunset_1").collection("reactions").get());
  await assertFails(
    unauthDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_unauth").set({
      storyId: "story_sunset_1",
      storyAuthorId: ALICE_UID,
      storyAuthorUsername: "alice_adventures",
      senderId: BOB_UID,
      senderUsername: "bob_builder",
      senderAvatarUrl: "",
      emoji: "🔥",
      createdAt: created,
    })
  );

  // Bob sends quick emoji reaction (matches Kotlin FirestoreStoryReaction.toCreateMap() without @DocumentId "id")
  const bobReactionRef = bobDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_bob_1");
  await assertSucceeds(
    bobReactionRef.set({
      storyId: "story_sunset_1",
      storyAuthorId: ALICE_UID,
      storyAuthorUsername: "alice_adventures",
      senderId: BOB_UID,
      senderUsername: "bob_builder",
      senderAvatarUrl: "https://example.com/bob.jpg",
      emoji: "🔥",
      createdAt: created,
    })
  );

  // Bob triggers story_reaction notification to Alice
  await assertSucceeds(
    bobDb.collection("users").doc(ALICE_UID).collection("notifications").doc("notif_sreact_1").set({
      recipientId: ALICE_UID,
      senderId: BOB_UID,
      senderUsername: "bob_builder",
      senderAvatarUrl: "https://example.com/bob.jpg",
      type: "story_reaction",
      title: "🔥 Story Reaction from bob_builder",
      body: "bob_builder reacted 🔥 to your story",
      targetId: "story_sunset_1",
      targetPostImageUrl: "https://example.com/sunset.jpg",
      read: false,
      createdAt: created,
    })
  );

  // Matches Kotlin FirestoreStoryService.observeStoryReactions query
  await assertSucceeds(
    aliceDb.collection("stories").doc("story_sunset_1").collection("reactions")
      .orderBy("createdAt", "desc")
      .limit(50)
      .get()
  );

  // Rejects UID spoofing, extra @DocumentId "id" key, empty emoji, and cross-user delete
  await assertFails(
    bobDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_spoof").set({
      storyId: "story_sunset_1",
      storyAuthorId: ALICE_UID,
      storyAuthorUsername: "alice_adventures",
      senderId: ALICE_UID,
      senderUsername: "alice_adventures",
      emoji: "❤️",
      createdAt: created,
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_id_key").set({
      id: "sreact_id_key",
      storyId: "story_sunset_1",
      storyAuthorId: ALICE_UID,
      storyAuthorUsername: "alice_adventures",
      senderId: BOB_UID,
      senderUsername: "bob_builder",
      emoji: "❤️",
      createdAt: created,
    })
  );
  await assertFails(aliceDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_bob_1").delete());

  // If Alice blocks Bob, subsequent reactions from Bob to Alice's story fail
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).collection("blocked").doc(BOB_UID).set({
      targetUserId: BOB_UID,
      targetUsername: "bob_builder",
      blockedAt: new Date(Date.now() - 500),
    })
  );
  await assertFails(
    bobDb.collection("stories").doc("story_sunset_1").collection("reactions").doc("sreact_bob_blocked").set({
      storyId: "story_sunset_1",
      storyAuthorId: ALICE_UID,
      storyAuthorUsername: "alice_adventures",
      senderId: BOB_UID,
      senderUsername: "bob_builder",
      emoji: "👏",
      createdAt: new Date(Date.now() - 200),
    })
  );
});

test("Creator Rewards rules block client writes and scope rewards, requests, and pool reads to owners and admins", async () => {
  const ADMIN_UID = "admin_reviewer_uid";
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();
  const now = new Date();

  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("admins").doc(ADMIN_UID).set({ role: "reviewer", createdAt: now });
    await db.collection("rewardPool").doc("current").set({
      availablePaise: 1000000,
      reservedPaise: 200000,
      updatedAt: now,
    });
    await db.collection("reels").doc("reel_alice_1m").set({
      ownerUid: ALICE_UID,
      caption: "Viral mountain reel",
      eligibleViews: 1250000,
      rewardStatus: "approved",
      createdAt: now,
    });
    await db.collection("rewardRequests").doc("reel_alice_1m").set({
      reelId: "reel_alice_1m",
      creatorUid: ALICE_UID,
      rewardPaise: 200000,
      status: "approved",
      eligibleViewsAtRequest: 1250000,
      createdAt: now,
    });
    await db.collection("users").doc(ALICE_UID).collection("creatorRewards").doc("reel_alice_1m").set({
      reelId: "reel_alice_1m",
      amountPaise: 200000,
      status: "available",
      createdAt: now,
    });
  });

  // Unauthenticated reads rejected across all Creator Rewards collections
  await assertFails(unauthDb.collection("reels").doc("reel_alice_1m").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("creatorRewards").get());
  await assertFails(unauthDb.collection("rewardRequests").where("creatorUid", "==", ALICE_UID).get());
  await assertFails(unauthDb.collection("rewardPool").doc("current").get());

  // Creators can list their own rewards, their own reels, and their own filtered rewardRequests
  await assertSucceeds(aliceDb.collection("reels").where("ownerUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("creatorRewards").get());
  await assertSucceeds(aliceDb.collection("rewardRequests").where("creatorUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("rewardRequests").doc("reel_alice_1m").get());

  // Cross-user isolation: Bob cannot read Alice's rewards, requests, or the rewardPool
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creatorRewards").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("creatorRewards").doc("reel_alice_1m").get());
  await assertFails(bobDb.collection("rewardRequests").doc("reel_alice_1m").get());
  await assertFails(bobDb.collection("rewardRequests").get());
  await assertFails(bobDb.collection("rewardPool").doc("current").get());
  await assertFails(bobDb.collection("admins").doc(ADMIN_UID).get());

  // Admin can inspect reward requests, creator rewards, pool, and own admin doc
  await assertSucceeds(adminDb.collection("admins").doc(ADMIN_UID).get());
  await assertSucceeds(adminDb.collection("rewardPool").doc("current").get());
  await assertSucceeds(adminDb.collection("rewardRequests").get());
  await assertSucceeds(adminDb.collection("users").doc(ALICE_UID).collection("creatorRewards").get());

  // Client writes strictly forbidden (mutations happen only in Cloud Functions transactions)
  await assertFails(
    aliceDb.collection("reels").doc("reel_alice_1m").update({ eligibleViews: 9999999 })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("creatorRewards").doc("reel_forged").set({
      reelId: "reel_forged",
      amountPaise: 200000,
      status: "available",
      createdAt: now,
    })
  );
  await assertFails(
    aliceDb.collection("rewardRequests").doc("reel_forged").set({
      reelId: "reel_forged",
      creatorUid: ALICE_UID,
      rewardPaise: 200000,
      status: "pending_review",
      eligibleViewsAtRequest: 1000000,
      createdAt: now,
    })
  );
  await assertFails(
    adminDb.collection("rewardPool").doc("current").update({ availablePaise: 5000000 })
  );

  // Wallet, withdrawalRequests, and rewardTransactions audit ledger rules
  await testEnv.withSecurityRulesDisabled(async (ctx) => {
    const db = ctx.firestore();
    await db.collection("users").doc(ALICE_UID).collection("wallet").doc("summary").set({
      availablePaise: 200000,
      pendingWithdrawalPaise: 0,
      paidTotalPaise: 0,
      lifetimeEarnedPaise: 200000,
      updatedAt: now,
    });
    await db.collection("withdrawalRequests").doc("wd_alice_1").set({
      creatorUid: ALICE_UID,
      amountPaise: 100000,
      payoutMethod: "UPI",
      payoutDestination: "alice@upi",
      status: "pending_approval",
      createdAt: now,
    });
    await db.collection("rewardTransactions").doc("tx_alice_1").set({
      type: "reward_approved",
      creatorUid: ALICE_UID,
      reelId: "reel_alice_1m",
      withdrawalId: null,
      amountPaise: 200000,
      actorUid: ADMIN_UID,
      note: "Approved",
      createdAt: now,
    });
  });

  // Creator reads own wallet, own withdrawals, own transactions; cannot mutate any of them
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("summary").get());
  await assertSucceeds(aliceDb.collection("withdrawalRequests").where("creatorUid", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("rewardTransactions").where("creatorUid", "==", ALICE_UID).get());
  await assertFails(aliceDb.collection("users").doc(ALICE_UID).collection("wallet").doc("summary").update({ availablePaise: 9999999 }));
  await assertFails(aliceDb.collection("withdrawalRequests").doc("wd_forged").set({ creatorUid: ALICE_UID, amountPaise: 100000 }));
  await assertFails(aliceDb.collection("rewardTransactions").doc("tx_forged").set({ type: "reward_approved", creatorUid: ALICE_UID, amountPaise: 200000 }));

  // Cross-user isolation + admin audit access
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("wallet").doc("summary").get());
  await assertFails(bobDb.collection("withdrawalRequests").get());
  await assertFails(bobDb.collection("rewardTransactions").get());
  await assertSucceeds(adminDb.collection("withdrawalRequests").get());
  await assertSucceeds(adminDb.collection("rewardTransactions").get());
});


