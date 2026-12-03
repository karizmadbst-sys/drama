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
const ADMIN_UID = "admin_uid_999";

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

test("Unauthenticated guest users can read published dramas only, and cannot read drafts, unfiltered dramas, profiles, favorites, or progress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const seedDb = context.firestore();
    await seedDb.collection("dramas").doc("published_guest_1").set({
      titleDarija: "ليالي طنجة",
      titleArabic: "ليالي طنجة",
      titleFrench: "Nuits de Tanger",
      category: "ROMANCE",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "published",
    });
    await seedDb.collection("dramas").doc("draft_secret_1").set({
      titleDarija: "مسودة",
      titleArabic: "مسودة",
      titleFrench: "Brouillon",
      category: "THRILLER",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "draft",
    });
  });

  const unauthDb = testEnv.unauthenticatedContext().firestore();
  await assertSucceeds(unauthDb.collection("dramas").where("publishStatus", "==", "published").get());
  await assertSucceeds(unauthDb.collection("dramas").doc("published_guest_1").get());
  await assertFails(unauthDb.collection("dramas").get());
  await assertFails(unauthDb.collection("dramas").doc("draft_secret_1").get());
  await assertFails(
    unauthDb.collection("dramas").doc("guest_forged").set({
      titleDarija: "Fake",
      titleArabic: "Fake",
      titleFrench: "Fake",
      category: "ROMANCE",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "published",
    })
  );
  await assertFails(unauthDb.collection("users").doc(ALICE_UID).get());
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Anon",
      preferredLanguage: "ary",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 0,
      createdAt: new Date(Date.now() - 1000),
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    unauthDb.collection("users").doc(ALICE_UID).collection("favorites").get()
  );
});

test("Authenticated user can create and update own profile, but cannot mint rewardCoins, alter accountStatus, or inject ghost fields", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);
  const profileRef = aliceDb.collection("users").doc(ALICE_UID);

  await assertSucceeds(
    profileRef.set({
      userId: ALICE_UID,
      displayName: "Salma",
      email: "salma@example.com",
      preferredLanguage: "ary",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 0,
      createdAt: created,
      updatedAt: created,
    })
  );

  // Valid partial update of language preference
  await assertSucceeds(
    profileRef.update({
      preferredLanguage: "fr",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Reject rewardCoins tampering
  await assertFails(
    profileRef.update({
      rewardCoins: 9999,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject accountStatus tampering
  await assertFails(
    profileRef.update({
      accountStatus: "suspended",
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject immutable createdAt modification
  await assertFails(
    profileRef.update({
      createdAt: new Date(Date.now() - 500),
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject ghost field / shadow escalation
  await assertFails(
    profileRef.update({
      isAdmin: true,
      updatedAt: new Date(Date.now() - 500),
    })
  );

  // Reject invalid language code
  await assertFails(
    profileRef.update({
      preferredLanguage: "xx",
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Cross-user isolation: Bob cannot read or write Alice's profile, favorites, watchProgress, or episodeProgress", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const ts = new Date(Date.now() - 10000);
    await adminDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Alice",
      preferredLanguage: "ar",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 0,
      createdAt: ts,
      updatedAt: ts,
    });
    await adminDb.collection("users").doc(ALICE_UID).collection("favorites").doc("anfa_nights").set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      createdAt: ts,
    });
  });

  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();
  await assertFails(bobDb.collection("users").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).update({ displayName: "Hacked", updatedAt: new Date(Date.now() - 1000) }));
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(
    bobDb.collection("users").doc(ALICE_UID).collection("favorites").doc("riad_secrets").set({
      userId: ALICE_UID,
      dramaId: "riad_secrets",
      createdAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("watchProgress").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("episodeProgress").get());
});

test("Authenticated owner can manage favorites, watchProgress, and episodeProgress with exact Kotlin payloads", async () => {
  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const created = new Date(Date.now() - 10000);

  // Favorite create & delete
  const favRef = aliceDb.collection("users").doc(ALICE_UID).collection("favorites").doc("anfa_nights");
  await assertSucceeds(
    favRef.set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      createdAt: created,
    })
  );
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("favorites").get());
  await assertFails(favRef.update({ dramaId: "other" }));
  await assertSucceeds(favRef.delete());

  // Watch progress create & update with exact millisecond position
  const watchRef = aliceDb.collection("users").doc(ALICE_UID).collection("watchProgress").doc("anfa_nights");
  await assertSucceeds(
    watchRef.set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      episodeNumber: 1,
      progressFraction: 0.35,
      positionMs: 42000,
      durationMs: 120000,
      remainingLabel: "1:18",
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    watchRef.update({
      episodeNumber: 2,
      progressFraction: 0.75,
      positionMs: 90000,
      durationMs: 120000,
      remainingLabel: "0:30",
      updatedAt: new Date(Date.now() - 1000),
    })
  );

  // Episode progress create & update
  const epRef = aliceDb.collection("users").doc(ALICE_UID).collection("episodeProgress").doc("anfa_nights_ep_1");
  await assertSucceeds(
    epRef.set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      episodeNumber: 1,
      progressFraction: 0.5,
      positionMs: 60000,
      durationMs: 120000,
      completed: false,
      createdAt: created,
      updatedAt: created,
    })
  );
  await assertSucceeds(
    epRef.update({
      progressFraction: 1.0,
      positionMs: 120000,
      durationMs: 120000,
      completed: true,
      updatedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    epRef.update({
      progressFraction: 0.2,
      positionMs: -100,
      durationMs: 120000,
      completed: false,
      updatedAt: new Date(Date.now() - 500),
    })
  );
});

test("Unlocked episodes and reward transactions are server-only writes and owner-only reads", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const adminDb = context.firestore();
    const ts = new Date(Date.now() - 5000);
    await adminDb.collection("users").doc(ALICE_UID).collection("unlockedEpisodes").doc("anfa_nights_ep_5").set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      episodeNumber: 5,
      unlockMethod: "reward_coins",
      coinsSpent: 25,
      unlockedAt: ts,
    });
    await adminDb.collection("users").doc(ALICE_UID).collection("rewardTransactions").doc("tx_1").set({
      userId: ALICE_UID,
      amount: -25,
      type: "episode_unlock",
      reason: "anfa_nights_ep_5",
      createdAt: ts,
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID).firestore();

  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("unlockedEpisodes").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("rewardTransactions").get());

  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("unlockedEpisodes").doc("anfa_nights_ep_6").set({
      userId: ALICE_UID,
      dramaId: "anfa_nights",
      episodeNumber: 6,
      unlockMethod: "reward_coins",
      coinsSpent: 0,
      unlockedAt: new Date(Date.now() - 1000),
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("rewardTransactions").doc("tx_forged").set({
      userId: ALICE_UID,
      amount: 1000,
      type: "bonus",
      reason: "forged",
      createdAt: new Date(Date.now() - 1000),
    })
  );

  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("unlockedEpisodes").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("rewardTransactions").get());
});

test("Admin custom claim controls drama visibility, writes, rewardConfig, promoCampaigns, and audit logs", async () => {
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const seedDb = context.firestore();
    await seedDb.collection("dramas").doc("published_1").set({
      titleDarija: "الدار البيضاء",
      titleArabic: "الدار البيضاء",
      titleFrench: "Casablanca",
      category: "ROMANCE",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "published",
    });
    await seedDb.collection("dramas").doc("draft_1").set({
      titleDarija: "مسودة سرية",
      titleArabic: "مسودة سرية",
      titleFrench: "Brouillon Secret",
      category: "THRILLER",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "draft",
    });
    await seedDb.collection("promoCampaigns").doc("promo_active").set({
      titleDarija: "عرض رمضان",
      titleArabic: "عرض رمضان",
      titleFrench: "Offre Ramadan",
      bonusCoins: 50,
      active: true,
    });
    await seedDb.collection("promoCampaigns").doc("promo_inactive").set({
      titleDarija: "عرض مخفي",
      titleArabic: "عرض مخفي",
      titleFrench: "Offre Masquée",
      bonusCoins: 100,
      active: false,
    });
    await seedDb.collection("adminAuditLogs").doc("log_1").set({
      adminUid: ADMIN_UID,
      action: "upsert_drama",
      targetId: "published_1",
      createdAt: new Date(Date.now() - 2000),
    });
  });

  // Regular user (no admin claim, even if spoofed profile fields exist)
  const regularDb = testEnv.authenticatedContext(ALICE_UID, { admin: false }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();

  // Regular user can query published dramas ONLY
  await assertSucceeds(
    regularDb.collection("dramas").where("publishStatus", "==", "published").get()
  );
  // Regular user cannot list all dramas (including drafts) or get draft_1
  await assertFails(regularDb.collection("dramas").get());
  await assertFails(regularDb.collection("dramas").doc("draft_1").get());
  // Regular user cannot create/update/delete dramas
  await assertFails(
    regularDb.collection("dramas").doc("fake_drama").set({
      titleDarija: "Fake",
      titleArabic: "Fake",
      titleFrench: "Fake",
      category: "ROMANCE",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "published",
    })
  );
  // Regular user cannot write rewardConfig or promoCampaigns, nor read inactive promos or audit logs
  await assertFails(
    regularDb.collection("rewardConfig").doc("default").set({
      dailyCheckInRewardCoins: 500,
      defaultUnlockCostCoins: 1,
    })
  );
  await assertFails(regularDb.collection("promoCampaigns").doc("promo_inactive").get());
  await assertFails(regularDb.collection("adminAuditLogs").get());

  // Admin with custom claim { admin: true } CAN list all dramas, read/write drafts, manage configs & read audit logs
  await assertSucceeds(adminDb.collection("dramas").get());
  await assertSucceeds(adminDb.collection("dramas").doc("draft_1").get());
  await assertSucceeds(
    adminDb.collection("dramas").doc("new_admin_drama").set({
      titleDarija: "أسرار مراكش",
      titleArabic: "أسرار مراكش",
      titleFrench: "Secrets de Marrakech",
      category: "THRILLER",
      originFormat: "MOROCCAN_EXCLUSIVE",
      publishStatus: "draft",
      countryOfOrigin: "Morocco",
      episodes: [],
    })
  );
  await assertSucceeds(
    adminDb.collection("rewardConfig").doc("default").set({
      dailyCheckInRewardCoins: 20,
      defaultUnlockCostCoins: 30,
    })
  );
  await assertSucceeds(
    adminDb.collection("promoCampaigns").doc("eid_bonus").set({
      titleDarija: "هدية العيد",
      titleArabic: "هدية العيد",
      titleFrench: "Bonus Aïd",
      bonusCoins: 40,
      active: true,
    })
  );
  await assertSucceeds(adminDb.collection("users").get());
  await assertSucceeds(adminDb.collection("adminAuditLogs").get());
  // Even admin clients cannot directly forge adminAuditLogs (server Admin SDK only)
  await assertFails(
    adminDb.collection("adminAuditLogs").doc("forged").set({
      adminUid: ADMIN_UID,
      action: "forged",
      createdAt: new Date(),
    })
  );
});

test("Phase 5: Clients cannot self-grant Premium subscriptions, forge paymentSessions, write webhookEvents, or forge adRewardClaims", async () => {
  const ts = new Date(Date.now() - 5000);
  await testEnv.withSecurityRulesDisabled(async (context) => {
    const seedDb = context.firestore();
    await seedDb.collection("users").doc(ALICE_UID).set({
      userId: ALICE_UID,
      displayName: "Salma",
      preferredLanguage: "ary",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 100,
      subscriptionTier: "free",
      subscriptionStatus: "none",
      subscriptionExpiresAtMs: 0,
      subscriptionAutoRenew: false,
      createdAt: ts,
      updatedAt: ts,
    });
    await seedDb.collection("coinPackages").doc("pack_active").set({
      titleDarija: "باقة 100 عملة",
      titleArabic: "باقة 100 عملة",
      titleFrench: "Pack 100 Pièces",
      coins: 100,
      bonusCoins: 10,
      priceMad: 20,
      active: true,
    });
    await seedDb.collection("coinPackages").doc("pack_inactive").set({
      titleDarija: "باقة مخفية",
      titleArabic: "باقة مخفية",
      titleFrench: "Pack Masqué",
      coins: 500,
      bonusCoins: 0,
      priceMad: 90,
      active: false,
    });
    await seedDb.collection("paymentSessions").doc("sess_alice_1").set({
      sessionId: "sess_alice_1",
      userId: ALICE_UID,
      provider: "sandbox",
      itemType: "coin_package",
      itemId: "pack_active",
      amountMad: 20,
      currency: "MAD",
      status: "pending",
    });
    await seedDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_1").set({
      userId: ALICE_UID,
      planId: "monthly_premium",
      tier: "monthly_premium",
      status: "active",
      provider: "payzone",
      startsAtMs: Date.now() - 1000,
      expiresAtMs: Date.now() + 86400000,
      createdAt: ts,
    });
    await seedDb.collection("users").doc(ALICE_UID).collection("adRewardClaims").doc("claim_1").set({
      userId: ALICE_UID,
      claimNonce: "claim_1",
      coinsAwarded: 10,
      utcDay: "2026-12-01",
      createdAt: ts,
    });
    await seedDb.collection("webhookEvents").doc("evt_1").set({
      provider: "payzone",
      sessionId: "sess_alice_1",
      processedAtMs: Date.now(),
    });
  });

  const aliceDb = testEnv.authenticatedContext(ALICE_UID, { admin: false }).firestore();
  const bobDb = testEnv.authenticatedContext(BOB_UID, { admin: false }).firestore();
  const adminDb = testEnv.authenticatedContext(ADMIN_UID, { admin: true }).firestore();

  // New user create with exact Kotlin ensureProfileInitialized() defaults MUST succeed
  const bobProfileRef = bobDb.collection("users").doc(BOB_UID);
  await assertSucceeds(
    bobProfileRef.set({
      userId: BOB_UID,
      displayName: "Youssef",
      email: "youssef@example.com",
      preferredLanguage: "ary",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 0,
      accountStatus: "active",
      subscriptionTier: "free",
      subscriptionStatus: "none",
      subscriptionExpiresAtMs: 0,
      subscriptionAutoRenew: false,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user CANNOT create profile pre-populated with monthly/annual Premium or non-zero expiry
  await assertFails(
    testEnv.authenticatedContext("carol_uid_789").firestore().collection("users").doc("carol_uid_789").set({
      userId: "carol_uid_789",
      displayName: "Carol",
      preferredLanguage: "ary",
      autoPlayNext: true,
      defaultDarijaSubtitles: true,
      rewardCoins: 0,
      subscriptionTier: "monthly",
      subscriptionStatus: "active",
      subscriptionExpiresAtMs: Date.now() + 86400000,
      subscriptionAutoRenew: true,
      createdAt: ts,
      updatedAt: ts,
    })
  );

  // Regular user can update allowed profile preferences even when server-written subscription fields ('monthly', 'refunded') exist
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "fr",
      updatedAt: new Date(Date.now() - 500),
    })
  );
  await testEnv.withSecurityRulesDisabled(async (context) => {
    await context.firestore().collection("users").doc(ALICE_UID).update({
      subscriptionTier: "monthly",
      subscriptionStatus: "refunded",
      subscriptionExpiresAtMs: 0,
      subscriptionAutoRenew: false,
    });
  });
  await assertSucceeds(
    aliceDb.collection("users").doc(ALICE_UID).update({
      preferredLanguage: "ar",
      updatedAt: new Date(Date.now() - 250),
    })
  );

  // Regular user CANNOT escalate subscriptionTier, subscriptionStatus, or subscriptionExpiresAtMs
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).update({
      subscriptionTier: "annual",
      subscriptionStatus: "active",
      subscriptionExpiresAtMs: Date.now() + 99999999,
      updatedAt: new Date(Date.now() - 100),
    })
  );

  // Regular user reads ONLY active coinPackages; cannot write coinPackages or monetizationConfig
  await assertSucceeds(aliceDb.collection("coinPackages").where("active", "==", true).get());
  await assertFails(aliceDb.collection("coinPackages").doc("pack_inactive").get());
  await assertFails(
    aliceDb.collection("coinPackages").doc("forged_pack").set({
      titleDarija: "Fake",
      titleArabic: "Fake",
      titleFrench: "Fake",
      coins: 99999,
      priceMad: 1,
      active: true,
    })
  );
  await assertFails(
    aliceDb.collection("monetizationConfig").doc("default").set({
      currency: "MAD",
      activePaymentProvider: "sandbox",
      sandboxModeEnabled: true,
      monthlyPriceMad: 1,
      monthlyDurationDays: 30,
      monthlyActive: true,
      annualPriceMad: 1,
      annualDurationDays: 365,
      annualActive: true,
      adsEnabled: false,
      preRollEnabled: false,
      interstitialEnabled: false,
      rewardedEnabled: true,
      preRollFrequency: 1,
      interstitialFrequency: 1,
      rewardedCoinsAmount: 999,
    })
  );

  // paymentSessions: Alice can read her own, Bob cannot read Alice's, neither can write
  await assertSucceeds(aliceDb.collection("paymentSessions").where("userId", "==", ALICE_UID).get());
  await assertSucceeds(aliceDb.collection("paymentSessions").doc("sess_alice_1").get());
  await assertFails(bobDb.collection("paymentSessions").doc("sess_alice_1").get());
  await assertFails(
    aliceDb.collection("paymentSessions").doc("sess_alice_1").update({ status: "paid" })
  );

  // subscriptions & adRewardClaims: Alice read-only, Bob denied, writes denied
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").get());
  await assertSucceeds(aliceDb.collection("users").doc(ALICE_UID).collection("adRewardClaims").get());
  await assertFails(bobDb.collection("users").doc(ALICE_UID).collection("subscriptions").get());
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("subscriptions").doc("sub_fake").set({
      userId: ALICE_UID,
      tier: "annual_premium",
      status: "active",
    })
  );
  await assertFails(
    aliceDb.collection("users").doc(ALICE_UID).collection("adRewardClaims").doc("claim_fake").set({
      userId: ALICE_UID,
      coinsAwarded: 500,
    })
  );

  // webhookEvents: denied to all clients including admin
  await assertFails(aliceDb.collection("webhookEvents").doc("evt_1").get());
  await assertFails(adminDb.collection("webhookEvents").doc("evt_1").get());

  // Admin can manage monetizationConfig, coinPackages, and read paymentSessions
  await assertSucceeds(adminDb.collection("coinPackages").get());
  await assertSucceeds(adminDb.collection("paymentSessions").get());
  await assertSucceeds(
    adminDb.collection("monetizationConfig").doc("default").set({
      currency: "MAD",
      activePaymentProvider: "payzone",
      sandboxModeEnabled: true,
      monthlyPriceMad: 49,
      monthlyDurationDays: 30,
      monthlyActive: true,
      annualPriceMad: 449,
      annualDurationDays: 365,
      annualActive: true,
      adsEnabled: true,
      preRollEnabled: true,
      interstitialEnabled: true,
      rewardedEnabled: true,
      preRollFrequency: 2,
      interstitialFrequency: 3,
      rewardedCoinsAmount: 10,
    })
  );
});
