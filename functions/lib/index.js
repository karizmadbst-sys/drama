"use strict";
Object.defineProperty(exports, "__esModule", { value: true });
exports.adminGetMonetizationAnalytics = exports.adminProcessRefund = exports.adminManageSubscription = exports.adminUpdateAdsConfig = exports.adminUpsertCoinPackage = exports.adminUpdateSubscriptionPlans = exports.adminGetMonetizationOverview = exports.handleAdMobSsvCallback = exports.claimAdReward = exports.claimPromoCode = exports.manageSubscription = exports.getSubscriptionStatus = exports.getWalletBalance = exports.processRefund = exports.processCoinPurchase = exports.activatePremium = exports.handlePaymentWebhook = exports.verifyPayment = exports.sandboxCheckoutPage = exports.createPaymentSession = exports.adminAdjustUserCoins = exports.adminUpsertPromoCampaign = exports.adminUpdateRewardConfig = exports.adminGetRewardsOverview = exports.adminModerateUser = exports.adminGetUserActivity = exports.adminListUsers = exports.adminVerifyVideoSource = exports.adminReorderEpisodes = exports.adminDeleteEpisode = exports.adminUpsertEpisode = exports.adminDeleteDrama = exports.adminSetDramaStatus = exports.adminUpsertDrama = exports.adminListDramas = exports.adminGetAnalytics = exports.syncAdminClaim = exports.claimDailyReward = exports.unlockEpisodeWithCoins = exports.getAuthorizedStream = void 0;
const https_1 = require("firebase-functions/v2/https");
const app_1 = require("firebase-admin/app");
const auth_1 = require("firebase-admin/auth");
const firestore_1 = require("firebase-admin/firestore");
const storage_1 = require("firebase-admin/storage");
const node_crypto_1 = require("node:crypto");
const adminValidation_1 = require("./adminValidation");
const monetization_1 = require("./monetization");
const app = (0, app_1.initializeApp)();
const DATABASE_ID = "ai-studio-android-dramamag-e4b940f9-344a-4333-8e8e-b2f9d13f09d9";
const db = (0, firestore_1.getFirestore)(app, DATABASE_ID);
const auth = (0, auth_1.getAuth)(app);
const storage = (0, storage_1.getStorage)(app);
const DEFAULT_DAILY_CHECKIN_REWARD = 15;
const DEFAULT_UNLOCK_COST = 25;
async function verifyBearerToken(authHeader) {
    if (!authHeader || !authHeader.startsWith("Bearer ")) {
        throw new Error("UNAUTHORIZED");
    }
    const token = authHeader.substring("Bearer ".length).trim();
    const decoded = await auth.verifyIdToken(token, true);
    return {
        uid: decoded.uid,
        email: decoded.email || null,
        isAdmin: (0, adminValidation_1.isAdminClaims)(decoded),
        decoded,
    };
}
async function verifyAdminCaller(authHeader) {
    const caller = await verifyBearerToken(authHeader);
    if (!caller.isAdmin) {
        throw new Error("FORBIDDEN_ADMIN_ONLY");
    }
    return caller;
}
function handleAuthError(res, err) {
    const msg = err instanceof Error ? err.message : "UNAUTHORIZED";
    if (msg === "FORBIDDEN_ADMIN_ONLY") {
        res.status(403).json({ error: "FORBIDDEN_ADMIN_ONLY" });
    }
    else {
        res.status(401).json({ error: "UNAUTHORIZED" });
    }
}
function toEpochMs(value) {
    if (value instanceof firestore_1.Timestamp)
        return value.toMillis();
    if (typeof value === "number" && Number.isFinite(value))
        return value;
    return 0;
}
async function getRewardConfigValues() {
    const snap = await db.collection("rewardConfig").doc("default").get();
    if (!snap.exists) {
        return {
            dailyCheckInRewardCoins: DEFAULT_DAILY_CHECKIN_REWARD,
            defaultUnlockCostCoins: DEFAULT_UNLOCK_COST,
        };
    }
    const data = snap.data() || {};
    return {
        dailyCheckInRewardCoins: Math.max(1, Number(data.dailyCheckInRewardCoins || DEFAULT_DAILY_CHECKIN_REWARD)),
        defaultUnlockCostCoins: Math.max(1, Number(data.defaultUnlockCostCoins || DEFAULT_UNLOCK_COST)),
    };
}
async function recordAuditLog(adminUid, action, targetId, details = {}) {
    await db.collection("adminAuditLogs").add({
        adminUid,
        action,
        targetId,
        details,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
}
function getSandboxSecret() {
    return (process.env.SANDBOX_WEBHOOK_SECRET ||
        process.env.PAYZONE_SECRET_KEY ||
        process.env.GCLOUD_PROJECT ||
        "drama_maghreb_sandbox_signing_key");
}
function isSandboxAllowed() {
    return String(process.env.PAYMENTS_SANDBOX_ENABLED || "true").toLowerCase() !== "false";
}
async function getMonetizationConfig() {
    const snap = await db.collection("monetizationConfig").doc("default").get();
    if (!snap.exists) {
        return { ...monetization_1.DEFAULT_MONETIZATION_CONFIG };
    }
    const d = snap.data() || {};
    const rawProvider = String(d.activePaymentProvider || monetization_1.DEFAULT_MONETIZATION_CONFIG.activePaymentProvider);
    const activePaymentProvider = rawProvider === "cmi" || rawProvider === "sandbox" ? rawProvider : "payzone";
    return {
        currency: "MAD",
        activePaymentProvider,
        sandboxModeEnabled: d.sandboxModeEnabled !== false,
        monthlyPriceMad: Math.max(1, Number(d.monthlyPriceMad ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.monthlyPriceMad)),
        monthlyDurationDays: Math.max(1, Number(d.monthlyDurationDays ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.monthlyDurationDays)),
        monthlyActive: d.monthlyActive !== false,
        annualPriceMad: Math.max(1, Number(d.annualPriceMad ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.annualPriceMad)),
        annualDurationDays: Math.max(1, Number(d.annualDurationDays ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.annualDurationDays)),
        annualActive: d.annualActive !== false,
        adsEnabled: d.adsEnabled !== false,
        preRollEnabled: d.preRollEnabled !== false,
        interstitialEnabled: d.interstitialEnabled !== false,
        rewardedEnabled: d.rewardedEnabled !== false,
        preRollFrequency: Math.max(1, Number(d.preRollFrequency ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.preRollFrequency)),
        interstitialFrequency: Math.max(1, Number(d.interstitialFrequency ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.interstitialFrequency)),
        rewardedCoinsAmount: Math.max(1, Number(d.rewardedCoinsAmount ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.rewardedCoinsAmount)),
        rewardedDailyLimit: Math.max(1, Number(d.rewardedDailyLimit ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.rewardedDailyLimit)),
        rewardedCooldownSeconds: Math.max(0, Number(d.rewardedCooldownSeconds ?? monetization_1.DEFAULT_MONETIZATION_CONFIG.rewardedCooldownSeconds)),
        adMobRewardedUnitId: String(d.adMobRewardedUnitId || monetization_1.DEFAULT_MONETIZATION_CONFIG.adMobRewardedUnitId),
        adMobInterstitialUnitId: String(d.adMobInterstitialUnitId || monetization_1.DEFAULT_MONETIZATION_CONFIG.adMobInterstitialUnitId),
    };
}
async function listCoinPackagesServer(includeInactive) {
    const snap = await db.collection("coinPackages").get();
    if (snap.empty) {
        return monetization_1.DEFAULT_COIN_PACKAGES;
    }
    const items = snap.docs.map((doc) => {
        const d = doc.data();
        return {
            id: doc.id,
            titleDarija: String(d.titleDarija || doc.id),
            titleArabic: String(d.titleArabic || d.titleDarija || doc.id),
            titleFrench: String(d.titleFrench || d.titleDarija || doc.id),
            coins: Math.max(1, Number(d.coins || 100)),
            bonusCoins: Math.max(0, Number(d.bonusCoins || 0)),
            priceMad: Math.max(1, Number(d.priceMad || 19)),
            badge: String(d.badge || ""),
            active: d.active !== false,
            sortOrder: Number(d.sortOrder || 99),
        };
    });
    return items
        .filter((p) => includeInactive || p.active)
        .sort((a, b) => a.sortOrder - b.sortOrder || a.priceMad - b.priceMad);
}
async function syncAndGetUserSubscription(uid) {
    const userRef = db.collection("users").doc(uid);
    const userSnap = await userRef.get();
    const userData = userSnap.data() || {};
    const effective = (0, monetization_1.computeEffectiveSubscription)(userData, Date.now());
    if (userSnap.exists && effective.needsExpirySync) {
        await userRef.update({
            subscriptionTier: "free",
            subscriptionStatus: "expired",
            subscriptionAutoRenew: false,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    return { userSnap, userData, effective };
}
// -----------------------------------------------------------------------------
// PUBLIC PLAYER & REWARDS ENDPOINTS
// -----------------------------------------------------------------------------
exports.getAuthorizedStream = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const { userSnap, userData, effective } = await syncAndGetUserSubscription(caller.uid);
    if (userSnap.exists && userData.accountStatus === "suspended") {
        res.status(403).json({ error: "ACCOUNT_SUSPENDED" });
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const episodeNumber = Number(req.body?.episodeNumber || 0);
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !Number.isInteger(episodeNumber) || episodeNumber < 1) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const dramaDoc = await db.collection("dramas").doc(dramaId).get();
    if (!dramaDoc.exists) {
        res.status(404).json({ error: "DRAMA_NOT_FOUND" });
        return;
    }
    const dramaData = dramaDoc.data() || {};
    const freeEpisodeCount = Number(dramaData.freeEpisodeCount || 3);
    const episodes = Array.isArray(dramaData.episodes) ? dramaData.episodes : [];
    const episodeMeta = episodes.find((e) => Number(e.number) === episodeNumber);
    if (!(0, adminValidation_1.canUserWatchDrama)(dramaData.publishStatus, episodeMeta?.isPublished, caller.isAdmin)) {
        res.status(404).json({ error: "DRAMA_NOT_PUBLISHED" });
        return;
    }
    const isFree = (episodeMeta?.isFree ?? episodeNumber <= freeEpisodeCount) && !episodeMeta?.isPremiumOnly;
    const episodeId = `${dramaId}_ep_${episodeNumber}`;
    if (!isFree && !effective.isPremiumActive && !caller.isAdmin) {
        const unlockDoc = await db
            .collection("users")
            .doc(caller.uid)
            .collection("unlockedEpisodes")
            .doc(episodeId)
            .get();
        if (!unlockDoc.exists) {
            res.status(403).json({ error: "EPISODE_LOCKED" });
            return;
        }
    }
    let streamUrl = episodeMeta?.streamUrl || "";
    if (!streamUrl && episodeMeta?.storagePath) {
        const cleanPath = (0, adminValidation_1.sanitizeStoragePath)(episodeMeta.storagePath);
        if (!cleanPath) {
            res.status(400).json({ error: "INVALID_STORAGE_PATH" });
            return;
        }
        const file = storage.bucket().file(cleanPath);
        const [exists] = await file.exists();
        if (!exists) {
            res.status(404).json({ error: "MEDIA_NOT_FOUND" });
            return;
        }
        const [signedUrl] = await file.getSignedUrl({
            action: "read",
            expires: Date.now() + 30 * 60 * 1000,
        });
        streamUrl = signedUrl;
    }
    if (!streamUrl) {
        res.status(404).json({ error: "STREAM_NOT_CONFIGURED" });
        return;
    }
    const isHls = streamUrl.toLowerCase().includes(".m3u8");
    const mimeType = episodeMeta?.mimeType || (isHls ? "application/x-mpegURL" : "video/mp4");
    res.status(200).json({
        streamUrl,
        mimeType,
        isHls,
        adFree: effective.isPremiumActive || caller.isAdmin,
        subscriptionTier: effective.tier,
        subtitles: Array.isArray(episodeMeta?.subtitles) ? episodeMeta.subtitles : [],
        audioTracks: Array.isArray(episodeMeta?.audioTracks) ? episodeMeta.audioTracks : [],
    });
});
exports.unlockEpisodeWithCoins = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const episodeNumber = Number(req.body?.episodeNumber || 0);
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !Number.isInteger(episodeNumber) || episodeNumber < 1) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const { effective } = await syncAndGetUserSubscription(caller.uid);
    const config = await getRewardConfigValues();
    const episodeId = `${dramaId}_ep_${episodeNumber}`;
    const dramaDoc = await db.collection("dramas").doc(dramaId).get();
    const dramaData = dramaDoc.data();
    const episodes = dramaDoc.exists && Array.isArray(dramaData?.episodes)
        ? dramaData.episodes
        : [];
    const epMeta = episodes.find((e) => Number(e.number) === episodeNumber);
    if (dramaDoc.exists && !(0, adminValidation_1.canUserWatchDrama)(dramaData?.publishStatus, epMeta?.isPublished, caller.isAdmin)) {
        res.status(404).json({ error: "DRAMA_NOT_PUBLISHED" });
        return;
    }
    if (effective.isPremiumActive || caller.isAdmin) {
        res.status(200).json({
            episodeId,
            dramaId,
            episodeNumber,
            unlockMethod: "premium_subscription",
            coinsSpent: 0,
        });
        return;
    }
    const cost = Math.max(1, Number(epMeta?.unlockCostCoins ?? config.defaultUnlockCostCoins));
    const userRef = db.collection("users").doc(caller.uid);
    const unlockRef = userRef.collection("unlockedEpisodes").doc(episodeId);
    const txRef = userRef.collection("rewardTransactions").doc();
    try {
        await db.runTransaction(async (tx) => {
            const existingUnlock = await tx.get(unlockRef);
            if (existingUnlock.exists)
                return;
            const userSnap = await tx.get(userRef);
            if (!userSnap.exists)
                throw new Error("USER_NOT_FOUND");
            if (userSnap.data()?.accountStatus === "suspended")
                throw new Error("ACCOUNT_SUSPENDED");
            const currentCoins = Number(userSnap.data()?.rewardCoins ?? 0);
            if (currentCoins < cost)
                throw new Error("INSUFFICIENT_COINS");
            tx.update(userRef, {
                rewardCoins: currentCoins - cost,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(unlockRef, {
                userId: caller.uid,
                dramaId,
                episodeNumber,
                unlockMethod: "reward_coins",
                coinsSpent: cost,
                unlockedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(txRef, {
                userId: caller.uid,
                amount: -cost,
                type: "episode_unlock",
                reason: episodeId,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
        });
        res.status(200).json({
            episodeId,
            dramaId,
            episodeNumber,
            unlockMethod: "reward_coins",
            coinsSpent: cost,
        });
    }
    catch (err) {
        const code = err instanceof Error ? err.message : "UNLOCK_FAILED";
        if (code === "INSUFFICIENT_COINS")
            res.status(409).json({ error: "INSUFFICIENT_COINS" });
        else if (code === "USER_NOT_FOUND")
            res.status(404).json({ error: "USER_NOT_FOUND" });
        else if (code === "ACCOUNT_SUSPENDED")
            res.status(403).json({ error: "ACCOUNT_SUSPENDED" });
        else
            res.status(500).json({ error: "UNLOCK_FAILED" });
    }
});
exports.claimDailyReward = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const config = await getRewardConfigValues();
    const rewardAmount = config.dailyCheckInRewardCoins;
    const utcDay = new Date().toISOString().slice(0, 10);
    const txId = `checkin_${utcDay}`;
    const userRef = db.collection("users").doc(caller.uid);
    const txRef = userRef.collection("rewardTransactions").doc(txId);
    try {
        const updatedBalance = await db.runTransaction(async (tx) => {
            const existingCheckIn = await tx.get(txRef);
            if (existingCheckIn.exists)
                throw new Error("ALREADY_CLAIMED_TODAY");
            const userSnap = await tx.get(userRef);
            if (!userSnap.exists)
                throw new Error("USER_NOT_FOUND");
            if (userSnap.data()?.accountStatus === "suspended")
                throw new Error("ACCOUNT_SUSPENDED");
            const currentCoins = Number(userSnap.data()?.rewardCoins ?? 0);
            const nextCoins = currentCoins + rewardAmount;
            tx.update(userRef, {
                rewardCoins: nextCoins,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(txRef, {
                userId: caller.uid,
                amount: rewardAmount,
                type: "daily_checkin",
                reason: utcDay,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            return nextCoins;
        });
        res.status(200).json({
            awardedCoins: rewardAmount,
            rewardCoins: updatedBalance,
        });
    }
    catch (err) {
        const code = err instanceof Error ? err.message : "CLAIM_FAILED";
        if (code === "ALREADY_CLAIMED_TODAY")
            res.status(409).json({ error: "ALREADY_CLAIMED_TODAY" });
        else if (code === "USER_NOT_FOUND")
            res.status(404).json({ error: "USER_NOT_FOUND" });
        else if (code === "ACCOUNT_SUSPENDED")
            res.status(403).json({ error: "ACCOUNT_SUSPENDED" });
        else
            res.status(500).json({ error: "CLAIM_FAILED" });
    }
});
// -----------------------------------------------------------------------------
// ADMIN-ONLY ENDPOINTS (STRICT CUSTOM CLAIM: request.auth.token.admin === true)
// -----------------------------------------------------------------------------
const DEFAULT_ADMIN_EMAIL = "faridamzil22@gmail.com";
const DEFAULT_ADMIN_UID = "SuT1NKFNTqQpT2rXt0tPbKcrRI83";
exports.syncAdminClaim = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const allowlist = (0, adminValidation_1.parseAdminAllowlist)((process.env.ADMIN_EMAILS ?? "").trim() || DEFAULT_ADMIN_EMAIL, (process.env.ADMIN_UIDS ?? "").trim() || DEFAULT_ADMIN_UID);
    // Security: NEVER accept target email, UID, or role flags from request body.
    // Eligibility is determined strictly from the verified Firebase ID token and server env allowlist.
    const isAllowlisted = (0, adminValidation_1.isConfiguredAdminCaller)(caller.decoded, allowlist);
    if (!isAllowlisted) {
        res.status(200).json({
            isAdmin: caller.isAdmin,
            claimAssigned: false,
        });
        return;
    }
    if (caller.isAdmin) {
        res.status(200).json({
            isAdmin: true,
            claimAssigned: false,
        });
        return;
    }
    const userRecord = await auth.getUser(caller.uid);
    const existingClaims = userRecord.customClaims || {};
    await auth.setCustomUserClaims(caller.uid, {
        ...existingClaims,
        admin: true,
    });
    await recordAuditLog(caller.uid, "sync_admin_claim", caller.uid, {
        email: caller.email,
    });
    res.status(200).json({
        isAdmin: true,
        claimAssigned: true,
    });
});
exports.adminGetAnalytics = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const [usersSnap, dramasSnap, watchSnap, epProgressSnap, txSnap] = await Promise.all([
        db.collection("users").get(),
        db.collection("dramas").get(),
        db.collectionGroup("watchProgress").get(),
        db.collectionGroup("episodeProgress").get(),
        db.collectionGroup("rewardTransactions").get(),
    ]);
    const analytics = (0, adminValidation_1.computeAdminAnalytics)({
        nowMs: Date.now(),
        users: usersSnap.docs.map((d) => ({
            accountStatus: d.data().accountStatus,
            updatedAtMs: toEpochMs(d.data().updatedAt || d.data().createdAt),
        })),
        dramas: dramasSnap.docs.map((d) => ({
            id: d.id,
            titleDarija: d.data().titleDarija,
            titleArabic: d.data().titleArabic,
            titleFrench: d.data().titleFrench,
            publishStatus: d.data().publishStatus || "published",
            episodes: Array.isArray(d.data().episodes) ? d.data().episodes : [],
        })),
        watchDocs: watchSnap.docs.map((d) => ({
            dramaId: String(d.data().dramaId || d.id),
            episodeNumber: Number(d.data().episodeNumber || 1),
        })),
        episodeProgressDocs: epProgressSnap.docs.map((d) => ({
            dramaId: String(d.data().dramaId || ""),
            episodeNumber: Number(d.data().episodeNumber || 1),
            completed: Boolean(d.data().completed),
        })),
        transactions: txSnap.docs.map((d) => ({
            amount: Number(d.data().amount || 0),
            type: String(d.data().type || ""),
        })),
    });
    res.status(200).json(analytics);
});
exports.adminListDramas = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const snap = await db.collection("dramas").get();
    const dramas = snap.docs.map((doc) => ({ id: doc.id, ...doc.data() }));
    res.status(200).json({ dramas });
});
exports.adminUpsertDrama = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const drama = req.body?.drama;
    const dramaId = String(drama?.id || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId)) {
        res.status(400).json({ error: "INVALID_DRAMA_ID" });
        return;
    }
    const rawDarija = String(drama?.titleDarija || "").trim();
    const rawArabic = String(drama?.titleArabic || "").trim();
    const rawFrench = String(drama?.titleFrench || "").trim();
    const titleDarija = rawDarija || rawArabic || rawFrench;
    const titleArabic = rawArabic || rawDarija || rawFrench;
    const titleFrench = rawFrench || rawDarija || rawArabic;
    if (!titleDarija || !titleArabic || !titleFrench) {
        res.status(400).json({ error: "MISSING_LOCALIZED_TITLES" });
        return;
    }
    const allowedStatuses = new Set(["draft", "published", "archived"]);
    const publishStatus = allowedStatuses.has(String(drama?.publishStatus)) ? String(drama.publishStatus) : "draft";
    const docRef = db.collection("dramas").doc(dramaId);
    const existingSnap = await docRef.get();
    const existingEpisodes = existingSnap.exists && Array.isArray(existingSnap.data()?.episodes)
        ? existingSnap.data()?.episodes
        : [];
    const rawIncomingEpisodes = Array.isArray(drama?.episodes)
        ? drama.episodes
        : existingEpisodes;
    const normalizedEpisodes = rawIncomingEpisodes
        .map((ep, idx) => ({
        ...ep,
        dramaId: String(ep?.dramaId || dramaId),
        id: String(ep?.id ||
            (Math.max(1, Number(ep?.seasonNumber || 1)) > 1
                ? `${dramaId}_s${Math.max(1, Number(ep?.seasonNumber || 1))}_ep_${Number(ep?.number || idx + 1)}`
                : `${dramaId}_ep_${Number(ep?.number || idx + 1)}`)),
        isPremiumOnly: Boolean(ep?.isPremiumOnly),
        isFree: !Boolean(ep?.isPremiumOnly) && Boolean(ep?.isFree),
        isPublished: ep?.isPublished !== false,
    }))
        .sort((a, b) => Math.max(1, Number(a.seasonNumber || 1)) - Math.max(1, Number(b.seasonNumber || 1)) ||
        Number(a.number || 0) - Number(b.number || 0));
    const payload = {
        id: dramaId,
        titleDarija: titleDarija.slice(0, 160),
        titleArabic: titleArabic.slice(0, 160),
        titleFrench: titleFrench.slice(0, 160),
        synopsisDarija: String(drama?.synopsisDarija || "").slice(0, 1500),
        synopsisArabic: String(drama?.synopsisArabic || "").slice(0, 1500),
        synopsisFrench: String(drama?.synopsisFrench || "").slice(0, 1500),
        countryOfOrigin: String(drama?.countryOfOrigin || "Morocco").slice(0, 80),
        category: String(drama?.category || "ROMANCE"),
        originFormat: String(drama?.originFormat || "MOROCCAN_EXCLUSIVE"),
        audioLanguageDarija: String(drama?.audioLanguageDarija || "الدارجة المغربية"),
        audioLanguageArabic: String(drama?.audioLanguageArabic || "الدارجة المغربية"),
        audioLanguageFrench: String(drama?.audioLanguageFrench || "Darija Marocaine"),
        releaseYear: Number(drama?.releaseYear || 2026),
        rating: Number(drama?.rating || 4.8),
        viewsLabel: String(drama?.viewsLabel || "0"),
        featured: Boolean(drama?.featured),
        trending: Boolean(drama?.trending),
        trendingRank: drama?.trendingRank ? Number(drama.trendingRank) : null,
        popular: Boolean(drama?.popular),
        posterKey: String(drama?.posterKey || "img_poster_riad_secrets"),
        posterUrl: drama?.posterUrl ? String(drama.posterUrl) : null,
        bannerKey: String(drama?.bannerKey || "img_hero_casablanca_nights"),
        bannerUrl: drama?.bannerUrl ? String(drama.bannerUrl) : null,
        accentTintHex: Number(drama?.accentTintHex || 0xFF8F1532),
        publishStatus,
        freeEpisodeCount: normalizedEpisodes.length > 0
            ? normalizedEpisodes.filter((item) => item.isFree && !item.isPremiumOnly && item.isPublished !== false).length
            : Math.max(0, Number(drama?.freeEpisodeCount ?? 3)),
        episodeCount: normalizedEpisodes.length,
        episodes: normalizedEpisodes,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    };
    if (!existingSnap.exists) {
        payload.createdAt = firestore_1.FieldValue.serverTimestamp();
    }
    await docRef.set(payload, { merge: true });
    await recordAuditLog(caller.uid, existingSnap.exists ? "update_drama" : "create_drama", dramaId, { publishStatus });
    res.status(200).json({ dramaId, publishStatus });
});
exports.adminSetDramaStatus = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const publishStatus = String(req.body?.publishStatus || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !["draft", "published", "archived"].includes(publishStatus)) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const updates = {
        publishStatus,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    };
    if (typeof req.body?.featured === "boolean") {
        updates.featured = req.body.featured;
    }
    await db.collection("dramas").doc(dramaId).update(updates);
    await recordAuditLog(caller.uid, "set_drama_status", dramaId, { publishStatus });
    res.status(200).json({ dramaId, publishStatus });
});
exports.adminDeleteDrama = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId)) {
        res.status(400).json({ error: "INVALID_DRAMA_ID" });
        return;
    }
    await db.collection("dramas").doc(dramaId).delete();
    await recordAuditLog(caller.uid, "delete_drama", dramaId);
    res.status(200).json({ deleted: true, dramaId });
});
exports.adminUpsertEpisode = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const ep = req.body?.episode;
    const number = Number(ep?.number || 0);
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !Number.isInteger(number) || number < 1) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const dramaRef = db.collection("dramas").doc(dramaId);
    const snap = await dramaRef.get();
    if (!snap.exists) {
        res.status(404).json({ error: "DRAMA_NOT_FOUND" });
        return;
    }
    const dramaData = snap.data() || {};
    const currentList = Array.isArray(dramaData.episodes)
        ? [...dramaData.episodes]
        : [];
    const merged = (0, adminValidation_1.mergeAndSortUpsertedEpisode)({
        dramaId,
        currentEpisodes: currentList,
        incomingEpisode: ep,
        fallbackDramaPosterUrl: dramaData.posterUrl ? String(dramaData.posterUrl) : null,
        fallbackDramaBannerUrl: dramaData.bannerUrl ? String(dramaData.bannerUrl) : null,
        defaultUnlockCost: DEFAULT_UNLOCK_COST,
    });
    await dramaRef.update({
        episodes: merged.episodes,
        episodeCount: merged.episodes.length,
        freeEpisodeCount: merged.freeEpisodeCount,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await recordAuditLog(caller.uid, "upsert_episode", merged.upsertedEpisode.id || `${dramaId}_ep_${number}`, {
        dramaId,
        number,
        seasonNumber: merged.upsertedEpisode.seasonNumber,
        isPublished: merged.upsertedEpisode.isPublished,
    });
    res.status(200).json({ dramaId, episode: merged.upsertedEpisode });
});
exports.adminDeleteEpisode = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const episodeId = String(req.body?.episodeId || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !episodeId || episodeId.length > 160) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const dramaRef = db.collection("dramas").doc(dramaId);
    const snap = await dramaRef.get();
    if (!snap.exists) {
        res.status(404).json({ error: "DRAMA_NOT_FOUND" });
        return;
    }
    const currentList = Array.isArray(snap.data()?.episodes)
        ? [...snap.data().episodes]
        : [];
    const result = (0, adminValidation_1.removeEpisodeFromDrama)({
        dramaId,
        currentEpisodes: currentList,
        episodeId,
    });
    if (!result.removed) {
        res.status(404).json({ error: "EPISODE_NOT_FOUND" });
        return;
    }
    await dramaRef.update({
        episodes: result.episodes,
        episodeCount: result.episodes.length,
        freeEpisodeCount: result.freeEpisodeCount,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await recordAuditLog(caller.uid, "delete_episode", episodeId, {
        dramaId,
        remainingEpisodes: result.episodes.length,
    });
    res.status(200).json({
        deleted: true,
        dramaId,
        episodeId,
        episodeCount: result.episodes.length,
    });
});
exports.adminReorderEpisodes = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const orderedIds = Array.isArray(req.body?.orderedEpisodeIds)
        ? req.body.orderedEpisodeIds.map((v) => String(v))
        : [];
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || orderedIds.length === 0) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const dramaRef = db.collection("dramas").doc(dramaId);
    const snap = await dramaRef.get();
    if (!snap.exists) {
        res.status(404).json({ error: "DRAMA_NOT_FOUND" });
        return;
    }
    const existing = Array.isArray(snap.data()?.episodes) ? snap.data().episodes : [];
    const byId = new Map(existing.map((e, idx) => [e.id || `${dramaId}_ep_${e.number || idx + 1}`, e]));
    const reordered = [];
    const used = new Set();
    for (const id of orderedIds) {
        const match = byId.get(id);
        if (match) {
            used.add(id);
            reordered.push(match);
        }
    }
    for (const [id, ep] of byId.entries()) {
        if (!used.has(id))
            reordered.push(ep);
    }
    const numbered = reordered.map((ep, index) => ({
        ...ep,
        dramaId: ep.dramaId || dramaId,
        number: index + 1,
    }));
    await dramaRef.update({
        episodes: numbered,
        episodeCount: numbered.length,
        freeEpisodeCount: numbered.filter((item) => Boolean(item.isFree) && !Boolean(item.isPremiumOnly) && item.isPublished !== false).length,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await recordAuditLog(caller.uid, "reorder_episodes", dramaId, { count: numbered.length });
    res.status(200).json({ dramaId, episodeCount: numbered.length });
});
exports.adminVerifyVideoSource = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dramaId = String(req.body?.dramaId || "").trim();
    const episodeNumber = Number(req.body?.episodeNumber || 0);
    const rawStreamUrl = String(req.body?.streamUrl || "").trim();
    const rawStoragePath = String(req.body?.storagePath || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(dramaId) || !Number.isInteger(episodeNumber) || episodeNumber < 1) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    let verified = false;
    let detectedMimeType = "video/mp4";
    let detail = "";
    if (rawStoragePath) {
        const cleanPath = (0, adminValidation_1.sanitizeStoragePath)(rawStoragePath);
        if (!cleanPath) {
            res.status(400).json({ error: "INVALID_STORAGE_PATH" });
            return;
        }
        try {
            const file = storage.bucket().file(cleanPath);
            const [exists] = await file.exists();
            if (!exists) {
                detail = "STORAGE_OBJECT_NOT_FOUND";
            }
            else {
                const [metadata] = await file.getMetadata();
                const size = Number(metadata.size || 0);
                const contentType = String(metadata.contentType || "");
                const isHls = cleanPath.toLowerCase().endsWith(".m3u8") || contentType.toLowerCase().includes("mpegurl");
                detectedMimeType = isHls ? "application/x-mpegURL" : (contentType || "video/mp4");
                if (size > 0) {
                    verified = true;
                    detail = `Verified in Storage (${detectedMimeType}, ${size} bytes)`;
                }
                else {
                    detail = "EMPTY_STORAGE_OBJECT";
                }
            }
        }
        catch (err) {
            detail = err instanceof Error ? err.message : "STORAGE_VERIFICATION_FAILED";
        }
    }
    else if (rawStreamUrl) {
        if (!(0, adminValidation_1.isSafeHttpsStreamUrl)(rawStreamUrl)) {
            res.status(400).json({ error: "UNSAFE_OR_NON_HTTPS_URL" });
            return;
        }
        try {
            const controller = new AbortController();
            const timeout = setTimeout(() => controller.abort(), 8000);
            const isM3u8 = rawStreamUrl.toLowerCase().split("?")[0].endsWith(".m3u8");
            const probeRes = await fetch(rawStreamUrl, {
                method: isM3u8 ? "GET" : "HEAD",
                headers: isM3u8 ? { Range: "bytes=0-1023" } : undefined,
                redirect: "error",
                signal: controller.signal,
            });
            clearTimeout(timeout);
            const contentType = (probeRes.headers.get("content-type") || "").toLowerCase();
            if (!probeRes.ok) {
                detail = `HTTP_${probeRes.status}`;
            }
            else if (isM3u8) {
                const bodySnippet = await probeRes.text();
                if (bodySnippet.includes("#EXTM3U")) {
                    verified = true;
                    detectedMimeType = "application/x-mpegURL";
                    detail = "Verified HLS #EXTM3U manifest";
                }
                else {
                    detail = "INVALID_HLS_MANIFEST_HEADER";
                }
            }
            else if (contentType.startsWith("video/") || contentType.includes("mpegurl") || contentType.includes("octet-stream")) {
                verified = true;
                detectedMimeType = contentType.includes("mpegurl") ? "application/x-mpegURL" : "video/mp4";
                detail = `Verified HTTPS stream (${contentType || detectedMimeType})`;
            }
            else {
                detail = `UNEXPECTED_CONTENT_TYPE_${contentType || "unknown"}`;
            }
        }
        catch (err) {
            detail = err instanceof Error ? err.message : "STREAM_PROBE_FAILED";
        }
    }
    else {
        res.status(400).json({ error: "MISSING_VIDEO_SOURCE" });
        return;
    }
    const dramaRef = db.collection("dramas").doc(dramaId);
    const snap = await dramaRef.get();
    if (snap.exists && Array.isArray(snap.data()?.episodes)) {
        const updatedEpisodes = snap.data().episodes.map((ep) => {
            if (Number(ep.number) !== episodeNumber)
                return ep;
            return {
                ...ep,
                mimeType: verified ? detectedMimeType : ep.mimeType,
                videoStatus: verified ? "verified_ready" : "verification_failed",
                videoVerificationDetail: detail,
                videoVerifiedAtEpochMs: verified ? Date.now() : null,
            };
        });
        await dramaRef.update({
            episodes: updatedEpisodes,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
    }
    await recordAuditLog(caller.uid, "verify_video_source", `${dramaId}_ep_${episodeNumber}`, {
        verified,
        detail,
    });
    if (!verified) {
        res.status(422).json({
            verified: false,
            videoStatus: "verification_failed",
            detail,
        });
        return;
    }
    res.status(200).json({
        verified: true,
        videoStatus: "verified_ready",
        mimeType: detectedMimeType,
        detail,
    });
});
exports.adminListUsers = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const nowMs = Date.now();
    const snap = await db.collection("users").limit(200).get();
    const users = snap.docs.map((doc) => {
        const d = doc.data();
        const sub = (0, monetization_1.computeEffectiveSubscription)(d, nowMs);
        return {
            userId: d.userId || doc.id,
            displayName: String(d.displayName || "Member"),
            email: d.email ? String(d.email) : null,
            preferredLanguage: String(d.preferredLanguage || "ary"),
            rewardCoins: Number(d.rewardCoins || 0),
            accountStatus: String(d.accountStatus || "active"),
            subscriptionTier: sub.tier,
            subscriptionStatus: sub.status,
            subscriptionExpiresAtMs: sub.expiresAtMs,
            createdAtEpochMs: toEpochMs(d.createdAt),
            updatedAtEpochMs: toEpochMs(d.updatedAt),
        };
    });
    res.status(200).json({ users });
});
exports.adminGetUserActivity = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const targetUserId = String(req.body?.targetUserId || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(targetUserId)) {
        res.status(400).json({ error: "INVALID_USER_ID" });
        return;
    }
    const userRef = db.collection("users").doc(targetUserId);
    const [favSnap, watchSnap, epSnap, unlockedSnap, txSnap] = await Promise.all([
        userRef.collection("favorites").get(),
        userRef.collection("watchProgress").get(),
        userRef.collection("episodeProgress").get(),
        userRef.collection("unlockedEpisodes").get(),
        userRef.collection("rewardTransactions").orderBy("createdAt", "desc").limit(25).get(),
    ]);
    res.status(200).json({
        targetUserId,
        favoritesCount: favSnap.size,
        unlockedCount: unlockedSnap.size,
        completedEpisodesCount: epSnap.docs.filter((d) => d.data().completed === true).length,
        recentWatchProgress: watchSnap.docs.map((d) => ({
            dramaId: String(d.data().dramaId || d.id),
            episodeNumber: Number(d.data().episodeNumber || 1),
            progressFraction: Number(d.data().progressFraction || 0),
            updatedAtEpochMs: toEpochMs(d.data().updatedAt),
        })),
        recentTransactions: txSnap.docs.map((d) => ({
            id: d.id,
            amount: Number(d.data().amount || 0),
            type: String(d.data().type || ""),
            reason: String(d.data().reason || ""),
            createdAtEpochMs: toEpochMs(d.data().createdAt),
        })),
    });
});
exports.adminModerateUser = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const targetUserId = String(req.body?.targetUserId || "").trim();
    const accountStatus = String(req.body?.accountStatus || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(targetUserId) || !["active", "suspended"].includes(accountStatus)) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    if (targetUserId === caller.uid && accountStatus === "suspended") {
        res.status(400).json({ error: "CANNOT_SUSPEND_SELF" });
        return;
    }
    const userRef = db.collection("users").doc(targetUserId);
    const snap = await userRef.get();
    if (!snap.exists) {
        res.status(404).json({ error: "USER_NOT_FOUND" });
        return;
    }
    await userRef.update({
        accountStatus,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    // Enforce at Firebase Auth level too
    await auth.updateUser(targetUserId, { disabled: accountStatus === "suspended" });
    if (accountStatus === "suspended") {
        await auth.revokeRefreshTokens(targetUserId);
    }
    await recordAuditLog(caller.uid, "moderate_user", targetUserId, { accountStatus });
    res.status(200).json({ targetUserId, accountStatus });
});
exports.adminGetRewardsOverview = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const [config, campaignsSnap, txSnap] = await Promise.all([
        getRewardConfigValues(),
        db.collection("promoCampaigns").get(),
        db.collectionGroup("rewardTransactions").orderBy("createdAt", "desc").limit(50).get(),
    ]);
    res.status(200).json({
        config,
        campaigns: campaignsSnap.docs.map((d) => ({
            id: d.id,
            ...d.data(),
        })),
        transactions: txSnap.docs.map((d) => ({
            id: d.id,
            userId: String(d.data().userId || ""),
            amount: Number(d.data().amount || 0),
            type: String(d.data().type || ""),
            reason: String(d.data().reason || ""),
            createdAtEpochMs: toEpochMs(d.data().createdAt),
        })),
    });
});
exports.adminUpdateRewardConfig = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const dailyCheckInRewardCoins = Number(req.body?.dailyCheckInRewardCoins || 0);
    const defaultUnlockCostCoins = Number(req.body?.defaultUnlockCostCoins || 0);
    if (!Number.isInteger(dailyCheckInRewardCoins) ||
        dailyCheckInRewardCoins < 1 ||
        dailyCheckInRewardCoins > 1000 ||
        !Number.isInteger(defaultUnlockCostCoins) ||
        defaultUnlockCostCoins < 1 ||
        defaultUnlockCostCoins > 10000) {
        res.status(400).json({ error: "INVALID_REWARD_CONFIG" });
        return;
    }
    await db.collection("rewardConfig").doc("default").set({
        dailyCheckInRewardCoins,
        defaultUnlockCostCoins,
        updatedBy: caller.uid,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await recordAuditLog(caller.uid, "update_reward_config", "default", {
        dailyCheckInRewardCoins,
        defaultUnlockCostCoins,
    });
    res.status(200).json({ dailyCheckInRewardCoins, defaultUnlockCostCoins });
});
exports.adminUpsertPromoCampaign = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const campaign = req.body?.campaign;
    const id = String(campaign?.id || "").trim();
    const bonusCoins = Number(campaign?.bonusCoins || 0);
    if (!(0, adminValidation_1.isValidDocumentId)(id) || !Number.isInteger(bonusCoins) || bonusCoins < 1 || bonusCoins > 10000) {
        res.status(400).json({ error: "INVALID_CAMPAIGN" });
        return;
    }
    await db.collection("promoCampaigns").doc(id).set({
        id,
        titleDarija: String(campaign?.titleDarija || "").slice(0, 120),
        titleArabic: String(campaign?.titleArabic || "").slice(0, 120),
        titleFrench: String(campaign?.titleFrench || "").slice(0, 120),
        code: String(campaign?.code || id).toUpperCase().slice(0, 32),
        bonusCoins,
        active: Boolean(campaign?.active),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await recordAuditLog(caller.uid, "upsert_promo_campaign", id, { bonusCoins, active: Boolean(campaign?.active) });
    res.status(200).json({ id, bonusCoins });
});
exports.adminAdjustUserCoins = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const targetUserId = String(req.body?.targetUserId || "").trim();
    const deltaCoins = Number(req.body?.deltaCoins || 0);
    const reason = String(req.body?.reason || "admin_adjustment").trim().slice(0, 120);
    if (!(0, adminValidation_1.isValidDocumentId)(targetUserId) ||
        !Number.isInteger(deltaCoins) ||
        deltaCoins === 0 ||
        Math.abs(deltaCoins) > 100000) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const userRef = db.collection("users").doc(targetUserId);
    const txRef = userRef.collection("rewardTransactions").doc();
    try {
        const newBalance = await db.runTransaction(async (tx) => {
            const snap = await tx.get(userRef);
            if (!snap.exists)
                throw new Error("USER_NOT_FOUND");
            const current = Number(snap.data()?.rewardCoins || 0);
            const updated = Math.max(0, current + deltaCoins);
            const actualDelta = updated - current;
            tx.update(userRef, {
                rewardCoins: updated,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(txRef, {
                userId: targetUserId,
                amount: actualDelta,
                type: deltaCoins > 0 ? "admin_grant" : "admin_adjustment",
                reason: reason || "admin_adjustment",
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            return updated;
        });
        await recordAuditLog(caller.uid, "adjust_user_coins", targetUserId, { deltaCoins, reason, newBalance });
        res.status(200).json({ targetUserId, rewardCoins: newBalance });
    }
    catch (err) {
        const code = err instanceof Error ? err.message : "ADJUST_FAILED";
        if (code === "USER_NOT_FOUND")
            res.status(404).json({ error: "USER_NOT_FOUND" });
        else
            res.status(500).json({ error: "ADJUST_FAILED" });
    }
});
// -----------------------------------------------------------------------------
// PHASE 5: APK-ONLY MONETIZATION (PAYZONE / CMI / SANDBOX + WALLET + SUBS + ADS)
// -----------------------------------------------------------------------------
function sanitizeHtmlAttr(value) {
    return value
        .replace(/&/g, "&amp;")
        .replace(/"/g, "&quot;")
        .replace(/</g, "&lt;")
        .replace(/>/g, "&gt;");
}
function getFunctionSelfBaseUrl(req) {
    const host = String(req.headers["x-forwarded-host"] || req.headers.host || "").trim();
    const proto = String(req.headers["x-forwarded-proto"] || req.protocol || "https").split(",")[0].trim();
    if (host) {
        return `${proto}://${host}`;
    }
    return String(process.env.PAYMENT_RETURN_BASE_URL || "https://dramamaghreb.ma");
}
function buildAppReturnDeepLink(sessionId, status, provider) {
    const params = new URLSearchParams({
        sessionId,
        status,
        provider,
    });
    return `dramamaghreb://payment-return?${params.toString()}`;
}
async function fulfillPaidSession(sessionId, providerRef, verificationSource) {
    const sessionRef = db.collection("paymentSessions").doc(sessionId);
    return db.runTransaction(async (tx) => {
        const sessionSnap = await tx.get(sessionRef);
        if (!sessionSnap.exists) {
            throw new Error("PAYMENT_SESSION_NOT_FOUND");
        }
        const session = sessionSnap.data() || {};
        const uid = String(session.userId || "");
        const userRef = db.collection("users").doc(uid);
        const userSnap = await tx.get(userRef);
        if (!userSnap.exists) {
            throw new Error("USER_NOT_FOUND");
        }
        const userData = userSnap.data() || {};
        const currentStatus = String(session.status || "pending");
        const currentCoins = Number(userData.rewardCoins || 0);
        const currentEffective = (0, monetization_1.computeEffectiveSubscription)(userData, Date.now());
        if (currentStatus === "paid") {
            return {
                sessionId,
                alreadyProcessed: true,
                status: "paid",
                rewardCoins: currentCoins,
                subscriptionTier: currentEffective.tier,
                subscriptionStatus: currentEffective.status,
                subscriptionExpiresAtMs: currentEffective.expiresAtMs,
            };
        }
        if (currentStatus === "refunded") {
            throw new Error("SESSION_ALREADY_REFUNDED");
        }
        const kind = String(session.kind || "coins");
        const nowMs = Date.now();
        let newCoins = currentCoins;
        let nextTier = currentEffective.tier;
        let nextSubStatus = currentEffective.status;
        let nextExpiresAtMs = currentEffective.expiresAtMs;
        if (kind === "coins") {
            const grantedCoins = Math.max(1, Number(session.coinsToCredit || 0));
            newCoins = currentCoins + grantedCoins;
            tx.update(userRef, {
                rewardCoins: newCoins,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            const txRef = userRef.collection("rewardTransactions").doc(`pay_${sessionId}`);
            tx.set(txRef, {
                userId: uid,
                amount: grantedCoins,
                type: "coin_purchase",
                reason: `${String(session.title || session.itemId)} (${String(session.provider || "payzone")})`,
                sessionId,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        else if (kind === "subscription") {
            const planId = String(session.itemId || "premium_monthly");
            const tier = planId === "premium_annual" ? "annual" : "monthly";
            const durationDays = Math.max(1, Number(session.durationDays || (tier === "annual" ? 365 : 30)));
            nextExpiresAtMs = (0, monetization_1.computeNextSubscriptionExpiry)(currentEffective.expiresAtMs, durationDays, nowMs);
            nextTier = tier;
            nextSubStatus = "active";
            tx.update(userRef, {
                subscriptionTier: tier,
                subscriptionStatus: "active",
                subscriptionExpiresAtMs: nextExpiresAtMs,
                subscriptionAutoRenew: String(session.provider || "") !== "cmi",
                subscriptionProvider: String(session.provider || "payzone"),
                subscriptionPlanId: planId,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            const subDocRef = userRef.collection("subscriptions").doc(sessionId);
            tx.set(subDocRef, {
                id: sessionId,
                userId: uid,
                planId,
                tier,
                status: "active",
                provider: String(session.provider || "payzone"),
                amountMad: Number(session.amountMad || 0),
                startedAtMs: nowMs,
                expiresAtMs: nextExpiresAtMs,
                autoRenew: String(session.provider || "") !== "cmi",
                paymentSessionId: sessionId,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
        }
        tx.update(sessionRef, {
            status: "paid",
            providerReference: providerRef || String(session.providerReference || sessionId),
            verificationSource,
            paidAtMs: nowMs,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        return {
            sessionId,
            alreadyProcessed: false,
            status: "paid",
            rewardCoins: newCoins,
            subscriptionTier: nextTier,
            subscriptionStatus: nextSubStatus,
            subscriptionExpiresAtMs: nextExpiresAtMs,
        };
    });
}
async function reverseRefundedSession(sessionId, reason, actorUid) {
    const sessionRef = db.collection("paymentSessions").doc(sessionId);
    return db.runTransaction(async (tx) => {
        const sessionSnap = await tx.get(sessionRef);
        if (!sessionSnap.exists)
            throw new Error("PAYMENT_SESSION_NOT_FOUND");
        const session = sessionSnap.data() || {};
        if (String(session.status || "") === "refunded") {
            throw new Error("SESSION_ALREADY_REFUNDED");
        }
        if (String(session.status || "") !== "paid") {
            throw new Error("ONLY_PAID_SESSIONS_REFUNDABLE");
        }
        const uid = String(session.userId || "");
        const userRef = db.collection("users").doc(uid);
        const userSnap = await tx.get(userRef);
        if (!userSnap.exists)
            throw new Error("USER_NOT_FOUND");
        const userData = userSnap.data() || {};
        let coinsReversed = 0;
        let newBalance = Number(userData.rewardCoins || 0);
        if (String(session.kind || "") === "coins") {
            const credited = Math.max(0, Number(session.coinsToCredit || 0));
            const reversal = (0, monetization_1.computeCoinRefundReversal)(newBalance, credited);
            coinsReversed = reversal.reversedAmount;
            newBalance = reversal.nextCoins;
            tx.update(userRef, {
                rewardCoins: newBalance,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            if (coinsReversed > 0) {
                tx.set(userRef.collection("rewardTransactions").doc(`refund_${sessionId}`), {
                    userId: uid,
                    amount: -coinsReversed,
                    type: "refund_reversal",
                    reason: reason || `Refund reversal (${sessionId})`,
                    sessionId,
                    createdAt: firestore_1.FieldValue.serverTimestamp(),
                });
            }
        }
        else if (String(session.kind || "") === "subscription") {
            tx.update(userRef, {
                subscriptionTier: "free",
                subscriptionStatus: "refunded",
                subscriptionAutoRenew: false,
                subscriptionExpiresAtMs: Date.now(),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(userRef.collection("subscriptions").doc(sessionId), {
                status: "refunded",
                autoRenew: false,
                refundedAtMs: Date.now(),
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
        }
        tx.update(sessionRef, {
            status: "refunded",
            refundReason: reason || "Refund processed",
            refundedBy: actorUid,
            refundedAtMs: Date.now(),
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        return { sessionId, status: "refunded", coinsReversed, newBalance };
    });
}
exports.createPaymentSession = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const kind = String(req.body?.kind || "").trim();
    const itemId = String(req.body?.itemId || "").trim();
    const requestedProvider = String(req.body?.provider || "").trim().toLowerCase();
    const idempotencyKey = String(req.body?.idempotencyKey || "").trim().slice(0, 80);
    if (!["coins", "subscription"].includes(kind) || !(0, adminValidation_1.isValidDocumentId)(itemId)) {
        res.status(400).json({ error: "INVALID_PAYMENT_REQUEST" });
        return;
    }
    const userRef = db.collection("users").doc(caller.uid);
    const userSnap = await userRef.get();
    if (userSnap.exists && userSnap.data()?.accountStatus === "suspended") {
        res.status(403).json({ error: "ACCOUNT_SUSPENDED" });
        return;
    }
    const config = await getMonetizationConfig();
    let amountMad = 0;
    let coinsToCredit = 0;
    let durationDays = 0;
    let title = itemId;
    if (kind === "coins") {
        const packages = await listCoinPackagesServer(false);
        const pkg = packages.find((p) => p.id === itemId);
        if (!pkg) {
            res.status(404).json({ error: "COIN_PACKAGE_NOT_FOUND" });
            return;
        }
        amountMad = pkg.priceMad;
        coinsToCredit = pkg.coins + pkg.bonusCoins;
        title = pkg.titleFrench || pkg.titleDarija || pkg.id;
    }
    else {
        if (itemId === "premium_monthly" && config.monthlyActive) {
            amountMad = config.monthlyPriceMad;
            durationDays = config.monthlyDurationDays;
            title = "Monthly Premium";
        }
        else if (itemId === "premium_annual" && config.annualActive) {
            amountMad = config.annualPriceMad;
            durationDays = config.annualDurationDays;
            title = "Annual Premium";
        }
        else {
            res.status(404).json({ error: "SUBSCRIPTION_PLAN_UNAVAILABLE" });
            return;
        }
    }
    const provider = requestedProvider === "payzone" || requestedProvider === "cmi" || requestedProvider === "sandbox"
        ? requestedProvider
        : config.activePaymentProvider;
    // Enforce idempotency if caller retries session creation
    if (idempotencyKey) {
        const existingSnap = await db
            .collection("paymentSessions")
            .where("userId", "==", caller.uid)
            .where("idempotencyKey", "==", idempotencyKey)
            .limit(1)
            .get();
        if (!existingSnap.empty) {
            const existing = existingSnap.docs[0];
            const ed = existing.data();
            res.status(200).json({
                sessionId: existing.id,
                provider: ed.provider,
                status: ed.status,
                amountMad: Number(ed.amountMad || amountMad),
                currency: "MAD",
                checkoutUrl: String(ed.checkoutUrl || ""),
                returnDeepLink: String(ed.returnDeepLink || buildAppReturnDeepLink(existing.id, "paid", String(ed.provider || provider))),
                isSandbox: Boolean(ed.isSandbox),
            });
            return;
        }
    }
    const sessionRef = db.collection("paymentSessions").doc();
    const sessionId = sessionRef.id;
    const selfBaseUrl = getFunctionSelfBaseUrl(req);
    const returnDeepLink = buildAppReturnDeepLink(sessionId, "completed", provider);
    let checkoutUrl = "";
    let usedSandbox = false;
    const payzoneSecret = process.env.PAYZONE_SECRET_KEY || "";
    const payzoneMerchant = process.env.PAYZONE_MERCHANT_ID || "";
    const payzoneUrl = process.env.PAYZONE_PAYWALL_URL || "";
    const cmiStoreKey = process.env.CMI_STORE_KEY || "";
    const cmiClientId = process.env.CMI_CLIENT_ID || "";
    const cmiGatewayUrl = process.env.CMI_GATEWAY_URL || "";
    if (provider === "payzone" && payzoneSecret && payzoneMerchant && payzoneUrl) {
        const payload = JSON.stringify({
            merchantAccount: payzoneMerchant,
            orderId: sessionId,
            amount: amountMad.toFixed(2),
            currency: "MAD",
            customerId: caller.uid,
            description: title,
            returnUrl: returnDeepLink,
            callbackUrl: `${selfBaseUrl}/handlePaymentWebhook?provider=payzone`,
        });
        const sig = (0, monetization_1.computePayzoneHmac)(payload, payzoneSecret);
        checkoutUrl = `${payzoneUrl}?orderId=${encodeURIComponent(sessionId)}&merchant=${encodeURIComponent(payzoneMerchant)}&amount=${encodeURIComponent(amountMad.toFixed(2))}&currency=MAD&signature=${encodeURIComponent(sig)}`;
    }
    else if (provider === "cmi" && cmiStoreKey && cmiClientId && cmiGatewayUrl) {
        const cmiParams = {
            clientid: cmiClientId,
            amount: amountMad.toFixed(2),
            currency: "504",
            oid: sessionId,
            okUrl: `${selfBaseUrl}/sandboxCheckoutPage?sessionId=${encodeURIComponent(sessionId)}&action=return`,
            failUrl: `${selfBaseUrl}/sandboxCheckoutPage?sessionId=${encodeURIComponent(sessionId)}&action=fail`,
            callbackUrl: `${selfBaseUrl}/handlePaymentWebhook?provider=cmi`,
            storetype: "3D_PAY_HOSTING",
            hashAlgorithm: "ver3",
            lang: "fr",
        };
        const hash = (0, monetization_1.computeCmiVer3Hash)(cmiParams, cmiStoreKey);
        const qs = new URLSearchParams({ ...cmiParams, HASH: hash });
        checkoutUrl = `${cmiGatewayUrl}?${qs.toString()}`;
    }
    else {
        if (!isSandboxAllowed() || !config.sandboxModeEnabled) {
            res.status(503).json({
                error: "PAYMENT_PROVIDER_NOT_CONFIGURED",
                message: "Live Payzone/CMI secrets are not configured and sandbox mode is disabled.",
            });
            return;
        }
        usedSandbox = true;
        const token = (0, monetization_1.computeSandboxSignature)(sessionId, caller.uid, amountMad, getSandboxSecret());
        checkoutUrl = `${selfBaseUrl}/sandboxCheckoutPage?sessionId=${encodeURIComponent(sessionId)}&token=${encodeURIComponent(token)}`;
    }
    await sessionRef.set({
        id: sessionId,
        userId: caller.uid,
        kind,
        itemId,
        title,
        provider,
        isSandbox: usedSandbox,
        amountMad,
        currency: "MAD",
        coinsToCredit,
        durationDays,
        status: "pending",
        idempotencyKey: idempotencyKey || sessionId,
        checkoutUrl,
        returnDeepLink,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    res.status(200).json({
        sessionId,
        provider,
        status: "pending",
        amountMad,
        currency: "MAD",
        checkoutUrl,
        returnDeepLink,
        isSandbox: usedSandbox,
    });
});
exports.sandboxCheckoutPage = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (!isSandboxAllowed()) {
        res.status(403).send("Sandbox checkout disabled.");
        return;
    }
    const sessionId = String(req.query.sessionId || req.body?.sessionId || "").trim();
    const action = String(req.query.action || req.body?.action || "view").trim();
    const token = String(req.query.token || req.body?.token || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).send("Invalid payment session.");
        return;
    }
    const sessionRef = db.collection("paymentSessions").doc(sessionId);
    const snap = await sessionRef.get();
    if (!snap.exists) {
        res.status(404).send("Payment session not found.");
        return;
    }
    const s = snap.data() || {};
    const uid = String(s.userId || "");
    const amountMad = Number(s.amountMad || 0);
    const isTokenValid = (0, monetization_1.verifySandboxSignature)(sessionId, uid, amountMad, token, getSandboxSecret());
    if (req.method === "POST") {
        if (!isTokenValid) {
            res.status(403).send("Invalid sandbox checkout signature.");
            return;
        }
        const decision = String(req.body?.decision || "").trim();
        if (decision === "approve") {
            await fulfillPaidSession(sessionId, `SBX-${sessionId.slice(0, 8)}`, "sandbox_checkout");
            res.redirect(302, buildAppReturnDeepLink(sessionId, "paid", String(s.provider || "sandbox")));
            return;
        }
        const nextStatus = decision === "cancel" ? "cancelled" : "failed";
        await sessionRef.update({
            status: nextStatus,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        });
        res.redirect(302, buildAppReturnDeepLink(sessionId, nextStatus, String(s.provider || "sandbox")));
        return;
    }
    if (action === "fail") {
        await sessionRef.update({ status: "failed", updatedAt: firestore_1.FieldValue.serverTimestamp() });
        res.redirect(302, buildAppReturnDeepLink(sessionId, "failed", String(s.provider || "sandbox")));
        return;
    }
    const deepPaid = buildAppReturnDeepLink(sessionId, "paid", String(s.provider || "sandbox"));
    const safeTitle = sanitizeHtmlAttr(String(s.title || s.itemId || "DRAMA MAGHREB"));
    const safeProvider = sanitizeHtmlAttr(String(s.provider || "sandbox").toUpperCase());
    const safeAmount = `${amountMad.toFixed(2)} MAD`;
    res.status(200).type("html").send(`<!DOCTYPE html>
<html lang="fr">
<head>
  <meta charset="utf-8"/>
  <meta name="viewport" content="width=device-width,initial-scale=1"/>
  <title>DRAMA MAGHREB Checkout Sandbox</title>
  <style>
    body{margin:0;background:#0A0708;color:#FAF6F0;font-family:system-ui,-apple-system,sans-serif;display:flex;align-items:center;justify-content:center;min-height:100vh;padding:16px}
    .card{max-width:420px;width:100%;background:#181014;border:1px solid #C89B3C;border-radius:20px;padding:24px;box-sizing:border-box}
    .badge{display:inline-block;background:#3A0D16;color:#E7C675;border:1px solid #C89B3C;padding:4px 10px;border-radius:999px;font-size:12px;font-weight:700}
    h1{font-size:20px;margin:14px 0 6px}
    .meta{color:#C5B6AF;font-size:14px;margin-bottom:18px}
    .row{display:flex;justify-content:space-between;padding:10px 0;border-bottom:1px solid #2B1A20;font-size:14px}
    .btn{width:100%;padding:14px;border:none;border-radius:12px;font-weight:700;font-size:15px;cursor:pointer;margin-top:12px}
    .pay{background:#7A1627;color:#FAF6F0}
    .fail{background:#2B1A20;color:#EF6A7B}
    .cancel{background:transparent;color:#C5B6AF;border:1px solid #3C2830}
    a.back{display:block;text-align:center;color:#E7C675;margin-top:16px;text-decoration:none;font-size:13px}
  </style>
</head>
<body>
  <div class="card">
    <span class="badge">SANDBOX TEST CHECKOUT • ${safeProvider}</span>
    <h1>DRAMA MAGHREB</h1>
    <div class="meta">Simulated Moroccan payment gateway for pre-merchant APK testing.</div>
    <div class="row"><span>Article</span><strong>${safeTitle}</strong></div>
    <div class="row"><span>Montant</span><strong>${safeAmount}</strong></div>
    <div class="row"><span>Session</span><strong>${sanitizeHtmlAttr(sessionId)}</strong></div>
    <form method="POST">
      <input type="hidden" name="sessionId" value="${sanitizeHtmlAttr(sessionId)}"/>
      <input type="hidden" name="token" value="${sanitizeHtmlAttr(token)}"/>
      <button class="btn pay" type="submit" name="decision" value="approve">Confirmer le paiement (${safeAmount})</button>
      <button class="btn fail" type="submit" name="decision" value="fail">Simuler échec paiement</button>
      <button class="btn cancel" type="submit" name="decision" value="cancel">Annuler</button>
    </form>
    <a class="back" href="${sanitizeHtmlAttr(deepPaid)}">Retourner à DRAMA MAGHREB</a>
  </div>
</body>
</html>`);
});
exports.verifyPayment = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const sessionId = String(req.body?.sessionId || "").trim();
    const providerReference = String(req.body?.providerReference || "").trim().slice(0, 120);
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).json({ error: "INVALID_SESSION_ID" });
        return;
    }
    const sessionSnap = await db.collection("paymentSessions").doc(sessionId).get();
    if (!sessionSnap.exists) {
        res.status(404).json({ error: "PAYMENT_SESSION_NOT_FOUND" });
        return;
    }
    const s = sessionSnap.data() || {};
    if (String(s.userId || "") !== caller.uid && !caller.isAdmin) {
        res.status(403).json({ error: "FORBIDDEN" });
        return;
    }
    if (String(s.status || "") === "paid") {
        const result = await fulfillPaidSession(sessionId, String(s.providerReference || ""), "already_paid");
        res.status(200).json(result);
        return;
    }
    // Only auto-fulfill in Sandbox verification if signature matches; live providers require verified webhook or admin/gateway check
    const sandboxSig = String(req.body?.sandboxSignature || "").trim();
    if (s.isSandbox === true && sandboxSig && (0, monetization_1.verifySandboxSignature)(sessionId, String(s.userId || ""), Number(s.amountMad || 0), sandboxSig, getSandboxSecret())) {
        const result = await fulfillPaidSession(sessionId, providerReference || `SBX-${sessionId.slice(0, 8)}`, "sandbox_verified");
        res.status(200).json(result);
        return;
    }
    const { userData, effective } = await syncAndGetUserSubscription(String(s.userId || caller.uid));
    res.status(200).json({
        sessionId,
        alreadyProcessed: false,
        status: String(s.status || "pending"),
        rewardCoins: Number(userData.rewardCoins || 0),
        subscriptionTier: effective.tier,
        subscriptionStatus: effective.status,
        subscriptionExpiresAtMs: effective.expiresAtMs,
    });
});
exports.handlePaymentWebhook = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    const queryProvider = String(req.query.provider || req.body?.provider || "").trim().toLowerCase();
    const rawBody = req.rawBody
        ? req.rawBody.toString("utf8")
        : JSON.stringify(req.body || {});
    let sessionId = "";
    let providerRef = "";
    let isPaidEvent = false;
    let isCmi = false;
    if (queryProvider === "cmi" || (req.body && req.body.HASH && req.body.oid)) {
        isCmi = true;
        const cmiStoreKey = process.env.CMI_STORE_KEY || "";
        const params = {};
        for (const [k, v] of Object.entries((req.body || {}))) {
            params[k] = String(v ?? "");
        }
        const check = (0, monetization_1.verifyCmiCallback)(params, cmiStoreKey);
        if (!check.valid) {
            res.status(403).send("FAILURE");
            return;
        }
        sessionId = String(params.oid || params.ReturnOid || "").trim();
        providerRef = String(params.TransId || params.transid || sessionId);
        isPaidEvent = check.approved;
    }
    else if (queryProvider === "sandbox") {
        if (!isSandboxAllowed()) {
            res.status(403).json({ error: "SANDBOX_DISABLED" });
            return;
        }
        sessionId = String(req.body?.sessionId || "").trim();
        const sig = String(req.headers["x-sandbox-signature"] || req.body?.signature || "").trim();
        const uid = String(req.body?.userId || "").trim();
        const amountMad = Number(req.body?.amountMad || 0);
        if (!(0, monetization_1.verifySandboxSignature)(sessionId, uid, amountMad, sig, getSandboxSecret())) {
            res.status(403).json({ error: "INVALID_WEBHOOK_SIGNATURE" });
            return;
        }
        providerRef = String(req.body?.providerReference || `SBX-${sessionId}`);
        isPaidEvent = String(req.body?.status || "paid").toLowerCase() === "paid";
    }
    else {
        // Payzone Morocco callback
        const payzoneSecret = process.env.PAYZONE_SECRET_KEY || "";
        const signature = String(req.headers["x-callback-signature"] || req.body?.signature || "").trim();
        if (!(0, monetization_1.verifyPayzoneSignature)(rawBody, signature, payzoneSecret)) {
            res.status(403).json({ error: "INVALID_PAYZONE_SIGNATURE" });
            return;
        }
        sessionId = String(req.body?.orderId || req.body?.sessionId || req.body?.merchantPaymentId || "").trim();
        providerRef = String(req.body?.transactionId || req.body?.chargeId || sessionId).trim();
        const txStatus = String(req.body?.status || req.body?.state || "").toUpperCase();
        isPaidEvent = ["CHARGED", "PAID", "APPROVED", "COMPLETED", "SUCCEEDED"].includes(txStatus);
    }
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).send(isCmi ? "FAILURE" : JSON.stringify({ error: "INVALID_ORDER_ID" }));
        return;
    }
    const eventHash = (0, node_crypto_1.createHash)("sha256").update(`${queryProvider || "payzone"}:${sessionId}:${providerRef}:${isPaidEvent}`).digest("hex");
    const eventRef = db.collection("webhookEvents").doc(eventHash);
    const existingEvent = await eventRef.get();
    if (existingEvent.exists) {
        if (isCmi)
            res.status(200).send("ACTION=POSTAUTH");
        else
            res.status(200).json({ received: true, deduplicated: true });
        return;
    }
    if (isPaidEvent) {
        try {
            await fulfillPaidSession(sessionId, providerRef, `webhook_${queryProvider || "payzone"}`);
        }
        catch (err) {
            const msg = err instanceof Error ? err.message : "FULFILL_ERROR";
            if (msg === "PAYMENT_SESSION_NOT_FOUND") {
                res.status(404).send(isCmi ? "FAILURE" : JSON.stringify({ error: msg }));
                return;
            }
        }
    }
    else {
        await db.collection("paymentSessions").doc(sessionId).set({
            status: "failed",
            providerReference: providerRef,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    }
    await eventRef.set({
        id: eventHash,
        provider: queryProvider || (isCmi ? "cmi" : "payzone"),
        sessionId,
        isPaidEvent,
        processedAtMs: Date.now(),
        createdAt: firestore_1.FieldValue.serverTimestamp(),
    });
    if (isCmi) {
        res.status(200).type("text/plain").send(isPaidEvent ? "ACTION=POSTAUTH" : "APPROVED");
    }
    else {
        res.status(200).json({ received: true, sessionId, paid: isPaidEvent });
    }
});
exports.activatePremium = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const sessionId = String(req.body?.sessionId || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).json({ error: "INVALID_SESSION_ID" });
        return;
    }
    const snap = await db.collection("paymentSessions").doc(sessionId).get();
    if (!snap.exists) {
        res.status(404).json({ error: "PAYMENT_SESSION_NOT_FOUND" });
        return;
    }
    const s = snap.data() || {};
    if (String(s.kind || "") !== "subscription") {
        res.status(400).json({ error: "NOT_A_SUBSCRIPTION_SESSION" });
        return;
    }
    if (String(s.userId || "") !== caller.uid && !caller.isAdmin) {
        res.status(403).json({ error: "FORBIDDEN" });
        return;
    }
    if (String(s.status || "") !== "paid" && !caller.isAdmin) {
        res.status(402).json({ error: "PAYMENT_NOT_VERIFIED", status: String(s.status || "pending") });
        return;
    }
    const result = await fulfillPaidSession(sessionId, String(s.providerReference || sessionId), caller.isAdmin ? "admin_activate" : "verified_session");
    res.status(200).json(result);
});
exports.processCoinPurchase = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const sessionId = String(req.body?.sessionId || "").trim();
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).json({ error: "INVALID_SESSION_ID" });
        return;
    }
    const snap = await db.collection("paymentSessions").doc(sessionId).get();
    if (!snap.exists) {
        res.status(404).json({ error: "PAYMENT_SESSION_NOT_FOUND" });
        return;
    }
    const s = snap.data() || {};
    if (String(s.kind || "") !== "coins") {
        res.status(400).json({ error: "NOT_A_COIN_SESSION" });
        return;
    }
    if (String(s.userId || "") !== caller.uid && !caller.isAdmin) {
        res.status(403).json({ error: "FORBIDDEN" });
        return;
    }
    if (String(s.status || "") !== "paid" && !caller.isAdmin) {
        res.status(402).json({ error: "PAYMENT_NOT_VERIFIED", status: String(s.status || "pending") });
        return;
    }
    const result = await fulfillPaidSession(sessionId, String(s.providerReference || sessionId), caller.isAdmin ? "admin_process_coins" : "verified_session");
    res.status(200).json(result);
});
exports.processRefund = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const sessionId = String(req.body?.sessionId || "").trim();
    const reason = String(req.body?.reason || "Admin refund").trim().slice(0, 140);
    if (!(0, adminValidation_1.isValidDocumentId)(sessionId)) {
        res.status(400).json({ error: "INVALID_SESSION_ID" });
        return;
    }
    try {
        const result = await reverseRefundedSession(sessionId, reason, caller.uid);
        await recordAuditLog(caller.uid, "process_refund", sessionId, { reason, ...result });
        res.status(200).json(result);
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "REFUND_FAILED";
        if (msg === "PAYMENT_SESSION_NOT_FOUND")
            res.status(404).json({ error: msg });
        else if (msg === "SESSION_ALREADY_REFUNDED" || msg === "ONLY_PAID_SESSIONS_REFUNDABLE")
            res.status(400).json({ error: msg });
        else
            res.status(500).json({ error: "REFUND_FAILED" });
    }
});
exports.getWalletBalance = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const { userData, effective } = await syncAndGetUserSubscription(caller.uid);
    const txSnap = await db
        .collection("users")
        .doc(caller.uid)
        .collection("rewardTransactions")
        .orderBy("createdAt", "desc")
        .limit(30)
        .get();
    res.status(200).json({
        rewardCoins: Number(userData.rewardCoins || 0),
        subscriptionTier: effective.tier,
        subscriptionStatus: effective.status,
        subscriptionExpiresAtMs: effective.expiresAtMs,
        isPremiumActive: effective.isPremiumActive,
        transactions: txSnap.docs.map((d) => ({
            id: d.id,
            amount: Number(d.data().amount || 0),
            type: String(d.data().type || ""),
            reason: String(d.data().reason || ""),
            createdAtEpochMs: toEpochMs(d.data().createdAt),
        })),
    });
});
exports.getSubscriptionStatus = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const { userData, effective } = await syncAndGetUserSubscription(caller.uid);
    const subsSnap = await db
        .collection("users")
        .doc(caller.uid)
        .collection("subscriptions")
        .orderBy("createdAt", "desc")
        .limit(20)
        .get();
    res.status(200).json({
        tier: effective.tier,
        status: effective.status,
        isPremiumActive: effective.isPremiumActive,
        expiresAtMs: effective.expiresAtMs,
        autoRenew: Boolean(userData.subscriptionAutoRenew),
        provider: String(userData.subscriptionProvider || ""),
        planId: String(userData.subscriptionPlanId || ""),
        history: subsSnap.docs.map((d) => ({
            id: d.id,
            ...d.data(),
        })),
    });
});
exports.manageSubscription = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const action = String(req.body?.action || "").trim();
    if (!["cancel", "enable_auto_renew"].includes(action)) {
        res.status(400).json({ error: "INVALID_SUBSCRIPTION_ACTION" });
        return;
    }
    const userRef = db.collection("users").doc(caller.uid);
    const { userSnap, effective } = await syncAndGetUserSubscription(caller.uid);
    if (!userSnap.exists || !effective.isPremiumActive) {
        res.status(400).json({ error: "NO_ACTIVE_SUBSCRIPTION" });
        return;
    }
    const nextStatus = action === "cancel" ? "cancelled" : "active";
    const nextAutoRenew = action === "enable_auto_renew";
    await userRef.update({
        subscriptionStatus: nextStatus,
        subscriptionAutoRenew: nextAutoRenew,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    const latestSub = await userRef.collection("subscriptions").orderBy("createdAt", "desc").limit(1).get();
    if (!latestSub.empty) {
        await latestSub.docs[0].ref.set({
            status: nextStatus,
            autoRenew: nextAutoRenew,
            updatedAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
    }
    res.status(200).json({
        tier: effective.tier,
        status: nextStatus,
        autoRenew: nextAutoRenew,
        expiresAtMs: effective.expiresAtMs,
    });
});
exports.claimPromoCode = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const rawCode = String(req.body?.code || "").trim().toUpperCase().slice(0, 32);
    if (!rawCode) {
        res.status(400).json({ error: "INVALID_PROMO_CODE" });
        return;
    }
    const campaignsSnap = await db
        .collection("promoCampaigns")
        .where("code", "==", rawCode)
        .where("active", "==", true)
        .limit(1)
        .get();
    if (campaignsSnap.empty) {
        res.status(404).json({ error: "PROMO_CODE_NOT_FOUND" });
        return;
    }
    const campaignDoc = campaignsSnap.docs[0];
    const campaign = campaignDoc.data();
    const bonusCoins = Math.max(1, Number(campaign.bonusCoins || 0));
    const userRef = db.collection("users").doc(caller.uid);
    const txId = `promo_${campaignDoc.id}`;
    const txRef = userRef.collection("rewardTransactions").doc(txId);
    try {
        const newBalance = await db.runTransaction(async (tx) => {
            const existingClaim = await tx.get(txRef);
            if (existingClaim.exists) {
                throw new Error("PROMO_ALREADY_CLAIMED");
            }
            const userSnap = await tx.get(userRef);
            if (!userSnap.exists)
                throw new Error("USER_NOT_FOUND");
            const current = Number(userSnap.data()?.rewardCoins || 0);
            const updated = current + bonusCoins;
            tx.update(userRef, {
                rewardCoins: updated,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(txRef, {
                userId: caller.uid,
                amount: bonusCoins,
                type: "promo_bonus",
                reason: `Promo ${rawCode}`,
                campaignId: campaignDoc.id,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            return updated;
        });
        res.status(200).json({
            code: rawCode,
            bonusCoins,
            rewardCoins: newBalance,
        });
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "PROMO_CLAIM_FAILED";
        if (msg === "PROMO_ALREADY_CLAIMED")
            res.status(409).json({ error: msg });
        else if (msg === "USER_NOT_FOUND")
            res.status(404).json({ error: msg });
        else
            res.status(500).json({ error: "PROMO_CLAIM_FAILED" });
    }
});
exports.claimAdReward = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyBearerToken(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const claimNonce = String(req.body?.claimNonce || "").trim();
    const adUnitId = String(req.body?.adUnitId || "").trim().slice(0, 120);
    if (!(0, adminValidation_1.isValidDocumentId)(claimNonce)) {
        res.status(400).json({ error: "INVALID_AD_CLAIM_NONCE" });
        return;
    }
    const config = await getMonetizationConfig();
    if (!config.adsEnabled || !config.rewardedEnabled) {
        res.status(403).json({ error: "REWARDED_ADS_DISABLED" });
        return;
    }
    const userRef = db.collection("users").doc(caller.uid);
    const claimRef = userRef.collection("adRewardClaims").doc(claimNonce);
    const nowMs = Date.now();
    const todayKey = new Date(nowMs).toISOString().slice(0, 10);
    if (String(process.env.ADMOB_SSV_ENABLED || "false").toLowerCase() === "true") {
        const existingClaim = await claimRef.get();
        if (!existingClaim.exists || existingClaim.data()?.ssvVerified !== true) {
            res.status(409).json({ error: "ADMOB_SSV_PENDING" });
            return;
        }
    }
    const userSnapBefore = await userRef.get();
    if (!userSnapBefore.exists) {
        res.status(404).json({ error: "USER_NOT_FOUND" });
        return;
    }
    const uData = userSnapBefore.data() || {};
    const todayCount = String(uData.adRewardDateKey || "") === todayKey ? Number(uData.adRewardTodayCount || 0) : 0;
    const lastClaimMs = Number(uData.lastAdRewardAtMs || 0);
    const eligibility = (0, monetization_1.validateAdRewardClaimEligibility)({
        adsEnabled: config.adsEnabled,
        rewardedEnabled: config.rewardedEnabled,
        dailyClaimsCount: todayCount,
        dailyLimit: config.rewardedDailyLimit,
        lastClaimAtMs: lastClaimMs,
        cooldownSeconds: config.rewardedCooldownSeconds,
        nowMs,
    });
    if (!eligibility.allowed) {
        const retryAfterSeconds = eligibility.error === "AD_COOLDOWN_ACTIVE" && lastClaimMs > 0
            ? Math.max(0, Math.ceil((lastClaimMs + config.rewardedCooldownSeconds * 1000 - nowMs) / 1000))
            : 0;
        res.status(429).json({
            error: eligibility.error || "AD_REWARD_RATE_LIMITED",
            retryAfterSeconds,
        });
        return;
    }
    try {
        const result = await db.runTransaction(async (tx) => {
            const existingNonce = await tx.get(claimRef);
            if (existingNonce.exists && existingNonce.data()?.credited === true) {
                throw new Error("AD_CLAIM_ALREADY_CREDITED");
            }
            const userSnap = await tx.get(userRef);
            if (!userSnap.exists)
                throw new Error("USER_NOT_FOUND");
            const data = userSnap.data() || {};
            const currentCoins = Number(data.rewardCoins || 0);
            const rewardCoins = config.rewardedCoinsAmount;
            const newBalance = currentCoins + rewardCoins;
            const curTodayCount = String(data.adRewardDateKey || "") === todayKey ? Number(data.adRewardTodayCount || 0) : 0;
            tx.update(userRef, {
                rewardCoins: newBalance,
                adRewardDateKey: todayKey,
                adRewardTodayCount: curTodayCount + 1,
                lastAdRewardAtMs: nowMs,
                updatedAt: firestore_1.FieldValue.serverTimestamp(),
            });
            tx.set(claimRef, {
                id: claimNonce,
                userId: caller.uid,
                adUnitId: adUnitId || config.adMobRewardedUnitId,
                rewardCoins,
                credited: true,
                claimedAtMs: nowMs,
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            }, { merge: true });
            tx.set(userRef.collection("rewardTransactions").doc(`ad_${claimNonce}`), {
                userId: caller.uid,
                amount: rewardCoins,
                type: "ad_reward",
                reason: "Rewarded Video Ad Bonus",
                createdAt: firestore_1.FieldValue.serverTimestamp(),
            });
            return { rewardCoins, newBalance, remainingToday: Math.max(0, config.rewardedDailyLimit - (curTodayCount + 1)) };
        });
        res.status(200).json(result);
    }
    catch (err) {
        const msg = err instanceof Error ? err.message : "AD_CLAIM_FAILED";
        if (msg === "AD_CLAIM_ALREADY_CREDITED")
            res.status(409).json({ error: msg });
        else
            res.status(500).json({ error: "AD_CLAIM_FAILED" });
    }
});
exports.handleAdMobSsvCallback = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "GET") {
        res.status(405).send("METHOD_NOT_ALLOWED");
        return;
    }
    const rawUrl = req.originalUrl || "";
    const queryIndex = rawUrl.indexOf("?");
    const rawQuery = queryIndex >= 0 ? rawUrl.substring(queryIndex + 1) : "";
    const keyId = String(req.query.key_id || "");
    const uid = String(req.query.user_id || "").trim();
    const claimNonce = String(req.query.custom_data || "").trim();
    if (!rawQuery || !keyId || !(0, adminValidation_1.isValidDocumentId)(uid) || !(0, adminValidation_1.isValidDocumentId)(claimNonce)) {
        res.status(400).send("INVALID_SSV_PARAMS");
        return;
    }
    try {
        const keysResp = await fetch("https://gstatic.com/admob/reward/verifier-keys.json");
        if (!keysResp.ok) {
            res.status(502).send("FAILED_TO_FETCH_KEYS");
            return;
        }
        const keysJson = (await keysResp.json());
        const matched = keysJson.keys?.find((k) => String(k.keyId) === keyId);
        const signatureBase64 = String(req.query.signature || "");
        const sigParamIdx = rawQuery.indexOf("&signature=");
        const queryWithoutSignature = sigParamIdx >= 0 ? rawQuery.substring(0, sigParamIdx) : rawQuery;
        if (!matched ||
            !signatureBase64 ||
            !(0, monetization_1.verifyAdMobSsvEcdsa)({
                queryWithoutSignature,
                signatureBase64,
                publicKeyPem: matched.pem,
            })) {
            res.status(403).send("INVALID_SSV_SIGNATURE");
            return;
        }
        await db.collection("users").doc(uid).collection("adRewardClaims").doc(claimNonce).set({
            id: claimNonce,
            userId: uid,
            ssvVerified: true,
            keyId,
            verifiedAtMs: Date.now(),
            createdAt: firestore_1.FieldValue.serverTimestamp(),
        }, { merge: true });
        res.status(200).send("OK");
    }
    catch {
        res.status(500).send("SSV_ERROR");
    }
});
// -----------------------------------------------------------------------------
// PHASE 5 ADMIN MONETIZATION ENDPOINTS
// -----------------------------------------------------------------------------
exports.adminGetMonetizationOverview = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const [config, coinPackages, sessionsSnap, usersSnap] = await Promise.all([
        getMonetizationConfig(),
        listCoinPackagesServer(true),
        db.collection("paymentSessions").orderBy("createdAt", "desc").limit(100).get(),
        db.collection("users").limit(300).get(),
    ]);
    const sessions = sessionsSnap.docs.map((d) => {
        const data = d.data();
        return {
            id: d.id,
            userId: String(data.userId || ""),
            kind: String(data.kind || "coins"),
            itemId: String(data.itemId || ""),
            title: String(data.title || data.itemId || ""),
            provider: String(data.provider || "payzone"),
            isSandbox: Boolean(data.isSandbox),
            amountMad: Number(data.amountMad || 0),
            currency: "MAD",
            coinsToCredit: Number(data.coinsToCredit || 0),
            status: String(data.status || "pending"),
            providerReference: String(data.providerReference || ""),
            createdAtEpochMs: toEpochMs(data.createdAt),
        };
    });
    const nowMs = Date.now();
    const subscribers = usersSnap.docs
        .map((doc) => {
        const u = doc.data();
        const sub = (0, monetization_1.computeEffectiveSubscription)(u, nowMs);
        return {
            userId: String(u.userId || doc.id),
            displayName: String(u.displayName || "Member"),
            email: u.email ? String(u.email) : null,
            tier: sub.tier,
            status: sub.status,
            expiresAtMs: sub.expiresAtMs,
            autoRenew: Boolean(u.subscriptionAutoRenew),
            provider: String(u.subscriptionProvider || ""),
        };
    })
        .filter((s) => s.tier !== "free" || s.status !== "none");
    const analytics = (0, monetization_1.buildPaymentAnalytics)(sessions.map((s) => ({
        amountMad: s.amountMad,
        status: s.status,
        kind: s.kind,
        provider: s.provider,
    })), subscribers.map((s) => ({
        tier: s.tier,
        status: s.status,
        expiresAtMs: s.expiresAtMs,
    })), nowMs);
    res.status(200).json({
        config,
        coinPackages,
        sessions,
        subscribers,
        analytics,
    });
});
exports.adminUpdateSubscriptionPlans = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const monthlyPriceMad = Number(req.body?.monthlyPriceMad || 0);
    const monthlyDurationDays = Number(req.body?.monthlyDurationDays || 30);
    const monthlyActive = req.body?.monthlyActive !== false;
    const annualPriceMad = Number(req.body?.annualPriceMad || 0);
    const annualDurationDays = Number(req.body?.annualDurationDays || 365);
    const annualActive = req.body?.annualActive !== false;
    const activePaymentProvider = String(req.body?.activePaymentProvider || "payzone").toLowerCase();
    const sandboxModeEnabled = req.body?.sandboxModeEnabled !== false;
    if (!Number.isFinite(monthlyPriceMad) ||
        monthlyPriceMad <= 0 ||
        !Number.isFinite(annualPriceMad) ||
        annualPriceMad <= 0 ||
        !["payzone", "cmi", "sandbox"].includes(activePaymentProvider)) {
        res.status(400).json({ error: "INVALID_PLAN_CONFIGURATION" });
        return;
    }
    await db.collection("monetizationConfig").doc("default").set({
        currency: "MAD",
        monthlyPriceMad,
        monthlyDurationDays: Math.max(1, Math.round(monthlyDurationDays)),
        monthlyActive,
        annualPriceMad,
        annualDurationDays: Math.max(1, Math.round(annualDurationDays)),
        annualActive,
        activePaymentProvider,
        sandboxModeEnabled,
        updatedBy: caller.uid,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await recordAuditLog(caller.uid, "update_subscription_plans", "default", {
        monthlyPriceMad,
        annualPriceMad,
        activePaymentProvider,
        sandboxModeEnabled,
    });
    res.status(200).json(await getMonetizationConfig());
});
exports.adminUpsertCoinPackage = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const pkg = req.body?.coinPackage || req.body;
    const id = String(pkg?.id || "").trim();
    const coins = Number(pkg?.coins || 0);
    const bonusCoins = Number(pkg?.bonusCoins || 0);
    const priceMad = Number(pkg?.priceMad || 0);
    if (!(0, adminValidation_1.isValidDocumentId)(id) || !Number.isInteger(coins) || coins < 1 || !Number.isFinite(priceMad) || priceMad <= 0) {
        res.status(400).json({ error: "INVALID_COIN_PACKAGE" });
        return;
    }
    await db.collection("coinPackages").doc(id).set({
        id,
        titleDarija: String(pkg?.titleDarija || id).slice(0, 120),
        titleArabic: String(pkg?.titleArabic || pkg?.titleDarija || id).slice(0, 120),
        titleFrench: String(pkg?.titleFrench || pkg?.titleDarija || id).slice(0, 120),
        coins,
        bonusCoins: Math.max(0, Math.round(bonusCoins)),
        priceMad,
        badge: String(pkg?.badge || "").slice(0, 40),
        active: pkg?.active !== false,
        sortOrder: Number(pkg?.sortOrder || 10),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await recordAuditLog(caller.uid, "upsert_coin_package", id, { coins, bonusCoins, priceMad });
    res.status(200).json({ id, coins, bonusCoins, priceMad });
});
exports.adminUpdateAdsConfig = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const adsEnabled = req.body?.adsEnabled !== false;
    const preRollEnabled = req.body?.preRollEnabled !== false;
    const interstitialEnabled = req.body?.interstitialEnabled !== false;
    const rewardedEnabled = req.body?.rewardedEnabled !== false;
    const preRollFrequency = Math.max(1, Math.round(Number(req.body?.preRollFrequency || 1)));
    const interstitialFrequency = Math.max(1, Math.round(Number(req.body?.interstitialFrequency || 3)));
    const rewardedCoinsAmount = Math.max(1, Math.round(Number(req.body?.rewardedCoinsAmount || 15)));
    const rewardedDailyLimit = Math.max(1, Math.round(Number(req.body?.rewardedDailyLimit || 5)));
    const rewardedCooldownSeconds = Math.max(0, Math.round(Number(req.body?.rewardedCooldownSeconds || 60)));
    const adMobRewardedUnitId = String(req.body?.adMobRewardedUnitId || monetization_1.DEFAULT_MONETIZATION_CONFIG.adMobRewardedUnitId).slice(0, 120);
    const adMobInterstitialUnitId = String(req.body?.adMobInterstitialUnitId || monetization_1.DEFAULT_MONETIZATION_CONFIG.adMobInterstitialUnitId).slice(0, 120);
    await db.collection("monetizationConfig").doc("default").set({
        adsEnabled,
        preRollEnabled,
        interstitialEnabled,
        rewardedEnabled,
        preRollFrequency,
        interstitialFrequency,
        rewardedCoinsAmount,
        rewardedDailyLimit,
        rewardedCooldownSeconds,
        adMobRewardedUnitId,
        adMobInterstitialUnitId,
        updatedBy: caller.uid,
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    }, { merge: true });
    await recordAuditLog(caller.uid, "update_ads_config", "default", {
        adsEnabled,
        preRollFrequency,
        interstitialFrequency,
        rewardedCoinsAmount,
        rewardedDailyLimit,
    });
    res.status(200).json(await getMonetizationConfig());
});
exports.adminManageSubscription = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    let caller;
    try {
        caller = await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const targetUserId = String(req.body?.targetUserId || "").trim();
    const action = String(req.body?.action || "").trim();
    const tier = String(req.body?.tier || "monthly").trim();
    const durationDays = Math.max(1, Math.round(Number(req.body?.durationDays || (tier === "annual" ? 365 : 30))));
    if (!(0, adminValidation_1.isValidDocumentId)(targetUserId) || !["grant", "extend", "cancel", "expire"].includes(action)) {
        res.status(400).json({ error: "INVALID_ARGUMENTS" });
        return;
    }
    const userRef = db.collection("users").doc(targetUserId);
    const userSnap = await userRef.get();
    if (!userSnap.exists) {
        res.status(404).json({ error: "USER_NOT_FOUND" });
        return;
    }
    const nowMs = Date.now();
    const uData = userSnap.data() || {};
    const current = (0, monetization_1.computeEffectiveSubscription)(uData, nowMs);
    let nextTier = current.tier;
    let nextStatus = current.status;
    let nextExpiresAtMs = current.expiresAtMs;
    let autoRenew = false;
    if (action === "grant" || action === "extend") {
        nextTier = tier === "annual" ? "annual" : "monthly";
        nextStatus = "active";
        nextExpiresAtMs = (0, monetization_1.computeNextSubscriptionExpiry)(action === "extend" ? current.expiresAtMs : 0, durationDays, nowMs);
    }
    else if (action === "cancel") {
        nextStatus = "cancelled";
        autoRenew = false;
    }
    else if (action === "expire") {
        nextTier = "free";
        nextStatus = "expired";
        nextExpiresAtMs = nowMs;
        autoRenew = false;
    }
    await userRef.update({
        subscriptionTier: nextTier,
        subscriptionStatus: nextStatus,
        subscriptionExpiresAtMs: nextExpiresAtMs,
        subscriptionAutoRenew: autoRenew,
        subscriptionProvider: "admin_grant",
        subscriptionPlanId: nextTier === "annual" ? "premium_annual" : nextTier === "monthly" ? "premium_monthly" : "free",
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await userRef.collection("subscriptions").add({
        userId: targetUserId,
        planId: nextTier === "annual" ? "premium_annual" : "premium_monthly",
        tier: nextTier,
        status: nextStatus,
        provider: "admin_grant",
        amountMad: 0,
        startedAtMs: nowMs,
        expiresAtMs: nextExpiresAtMs,
        autoRenew,
        createdAt: firestore_1.FieldValue.serverTimestamp(),
        updatedAt: firestore_1.FieldValue.serverTimestamp(),
    });
    await recordAuditLog(caller.uid, "admin_manage_subscription", targetUserId, {
        action,
        nextTier,
        nextStatus,
        nextExpiresAtMs,
    });
    res.status(200).json({
        targetUserId,
        tier: nextTier,
        status: nextStatus,
        expiresAtMs: nextExpiresAtMs,
    });
});
exports.adminProcessRefund = exports.processRefund;
exports.adminGetMonetizationAnalytics = (0, https_1.onRequest)({ cors: false }, async (req, res) => {
    if (req.method !== "POST") {
        res.status(405).json({ error: "METHOD_NOT_ALLOWED" });
        return;
    }
    try {
        await verifyAdminCaller(req.headers.authorization);
    }
    catch (err) {
        handleAuthError(res, err);
        return;
    }
    const [sessionsSnap, usersSnap] = await Promise.all([
        db.collection("paymentSessions").limit(500).get(),
        db.collection("users").limit(500).get(),
    ]);
    const nowMs = Date.now();
    const analytics = (0, monetization_1.buildPaymentAnalytics)(sessionsSnap.docs.map((d) => ({
        amountMad: Number(d.data().amountMad || 0),
        status: String(d.data().status || "pending"),
        kind: String(d.data().kind || "coins"),
        provider: String(d.data().provider || "payzone"),
    })), usersSnap.docs.map((d) => {
        const sub = (0, monetization_1.computeEffectiveSubscription)(d.data(), nowMs);
        return {
            tier: sub.tier,
            status: sub.status,
            expiresAtMs: sub.expiresAtMs,
        };
    }), nowMs);
    res.status(200).json(analytics);
});
//# sourceMappingURL=index.js.map