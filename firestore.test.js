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

const [emulatorHost, emulatorPortStr] = (process.env.FIRESTORE_EMULATOR_HOST || "127.0.0.1:8085").split(":");
const emulatorPort = parseInt(emulatorPortStr, 10);

function validTvPayload(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    tmdbId: 1399,
    mediaType: "tv",
    category: "TV Show",
    title: "Game of Thrones",
    posterPath: "/1XS1oqL89opfnbLl8WnZY1O1uJx.jpg",
    releaseYear: "2011",
    bucket: "watching",
    currentSeason: 2,
    currentEpisode: 4,
    seasonsMap: [
      { seasonNumber: 1, episodeCount: 10 },
      { seasonNumber: 2, episodeCount: 10 },
    ],
    totalSeasons: 8,
    seriesStatus: "Ended",
    hasNewUpdate: false,
    pinned: false,
    rewatchCount: 0,
    memoryNote: "Stopped right before Blackwater",
    sourceTag: "Laptop",
    createdAt: now,
    updatedAt: now,
  };
}

function validMoviePayload(uid, now = new Date(Date.now() - 5000)) {
  return {
    userId: uid,
    tmdbId: 569094,
    mediaType: "movie",
    category: "Animation",
    genres: ["Animation", "Action", "Adventure"],
    title: "Spider-Man: Across the Spider-Verse",
    posterPath: "/8Vt6mWEReuy4Of61Lnj5Xj704m8.jpg",
    releaseYear: "2023",
    bucket: "waiting",
    currentSeason: 1,
    currentEpisode: 1,
    seasonsMap: [],
    totalSeasons: 1,
    seriesStatus: "Released",
    collectionId: 573436,
    collectionName: "Spider-Man: Spider-Verse Collection",
    sequelInfo: "Part 2 of 3 • Next: Spider-Man: Beyond the Spider-Verse (2027-06-04)",
    nextReleaseDate: "2027-06-04",
    hasNewUpdate: false,
    airDateReminderEnabled: false,
    pinned: false,
    rewatchCount: 0,
    memoryNote: "Watched in theater",
    sourceTag: "Web",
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

test("Unauthenticated user cannot list, read, or write media_items or preferences", async () => {
  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("media_items").get());
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).collection("preferences").get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("media_items").doc("tv_1399").set(validTvPayload(ALICE_UID))
  );
});

test("Authenticated owner can create items, pin Up Next, increment/undo episodes, and rewatch from Watched", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("media_items");

  await assertSucceeds(aliceCol.get());
  await assertSucceeds(aliceCol.doc("tv_1399").set(validTvPayload(ALICE_UID)));
  await assertSucceeds(aliceCol.doc("movie_569094").set(validMoviePayload(ALICE_UID)));

  // Action 1: +1 / -1 Ep or Episode Picker jump
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      currentSeason: 2,
      currentEpisode: 5,
      hasNewUpdate: false,
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Action 2: Inline note + pin toggle
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      memoryNote: "Finished episode 5",
      pinned: true,
      updatedAt: new Date(Date.now() - 900),
    })
  );

  // Action 3: Sync TMDB release check with nextReleaseDate
  await assertSucceeds(
    aliceCol.doc("movie_569094").update({
      sequelInfo: "Part 2 of 3 • Next: Beyond the Spider-Verse (2027-06-04)",
      nextReleaseDate: "2027-06-04",
      hasNewUpdate: true,
      updatedAt: new Date(Date.now() - 800),
    })
  );

  // Action 4: Move to watched, then rewatch back to watching with rewatchCount = 1
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      bucket: "watched",
      watchedOrder: 1,
      completedAt: new Date(Date.now() - 700),
      updatedAt: new Date(Date.now() - 700),
    })
  );

  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      bucket: "watching",
      currentSeason: 1,
      currentEpisode: 0,
      rewatchCount: 1,
      updatedAt: new Date(Date.now() - 600),
    })
  );
  // Action 5: Personal rating, review, and per-season notes
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      personalRating: 5,
      personalReview: "Incredible early seasons!",
      seasonNotes: [
        { seasonNumber: 1, note: "Great world building" },
        { seasonNumber: 2, note: "Blackwater episode was peak" },
      ],
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Action 6: Lazy genre & runtime population when opening TitleDetailSheet
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      genres: ["Drama", "Sci-Fi & Fantasy", "Action & Adventure"],
      runtimeMinutes: 57,
      updatedAt: new Date(Date.now() - 400),
    })
  );

  // Action 7: Assign playlists & explicit watched episode checkboxes
  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      playlists: ["Weekend Picks", "Comfort Shows"],
      updatedAt: new Date(Date.now() - 350),
    })
  );

  await assertSucceeds(
    aliceCol.doc("tv_1399").update({
      currentSeason: 1,
      currentEpisode: 3,
      watchedEpisodes: ["1:1", "1:2", "1:3"],
      hasNewUpdate: false,
      updatedAt: new Date(Date.now() - 300),
    })
  );

  // Action 8: Toggle exact-day airDateReminderEnabled on release calendar items
  await assertSucceeds(
    aliceCol.doc("movie_569094").update({
      airDateReminderEnabled: true,
      updatedAt: new Date(Date.now() - 250),
    })
  );
});

test("Authenticated owner can create and update synced preferences, while Bob is denied", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const alicePrefRef = aliceDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings");
  const now = new Date(Date.now() - 5000);

  await assertSucceeds(
    alicePrefRef.set({
      userId: ALICE_UID,
      sourceTags: ["Phone", "Laptop", "NAS"],
      customPlaylists: ["Comfort Shows", "Weekend Picks"],
      includeSpecials: false,
      autoCheckReleases: true,
      createdAt: now,
      updatedAt: now,
    })
  );

  await assertSucceeds(
    alicePrefRef.update({
      sourceTags: ["Phone", "Laptop", "NAS", "Plex"],
      customPlaylists: ["Comfort Shows", "Weekend Picks", "Date Night"],
      lastReleaseCheckAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("preferences").doc("settings").update({
      sourceTags: ["Hijacked"],
      updatedAt: new Date(Date.now() - 200),
    })
  );
});

test("Rejects ghost fields, invalid rewatchCount/rating/runtime, and cross-user access", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const aliceCol = aliceDb.collection("users").doc(ALICE_UID).collection("media_items");

  await assertSucceeds(aliceCol.doc("tv_1399").set(validTvPayload(ALICE_UID)));

  await assertFails(
    aliceCol.doc("tv_1399").update({
      rewatchCount: -1,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      personalRating: 6,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      runtimeMinutes: 1500,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      playlists: Array.from({ length: 21 }, (_, idx) => `List ${idx}`),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      pinned: true,
      isAdmin: true,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      genres: Array.from({ length: 21 }, (_, idx) => `Genre ${idx}`),
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      genres: [12345],
      updatedAt: new Date(Date.now() - 100),
    })
  );

  await assertFails(
    aliceCol.doc("tv_1399").update({
      airDateReminderEnabled: "yes",
      updatedAt: new Date(Date.now() - 100),
    })
  );

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("media_items").get());
});
