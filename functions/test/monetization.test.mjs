import { test } from "node:test";
import assert from "node:assert/strict";
import { generateKeyPairSync, createSign } from "node:crypto";
import {
  buildPaymentAnalytics,
  computeCmiVer3Hash,
  computeCoinRefundReversal,
  computeEffectiveSubscription,
  computeNextSubscriptionExpiry,
  computePayzoneHmac,
  computeSandboxSignature,
  escapeCmiValue,
  validateAdRewardClaimEligibility,
  verifyAdMobSsvEcdsa,
  verifyCmiCallback,
  verifyPayzoneSignature,
  verifySandboxSignature,
} from "../src/monetizationPure.mjs";

test("Payzone HMAC-SHA256 webhook signature verifies valid raw payload and rejects tampered or malformed signatures", () => {
  const secret = "payzone_live_secret_key_xyz";
  const rawBody = JSON.stringify({
    sessionId: "sess_1001",
    status: "CHARGED",
    amount: 49,
    currency: "MAD",
  });
  const validSig = computePayzoneHmac(rawBody, secret);

  assert.equal(verifyPayzoneSignature(rawBody, validSig, secret), true);
  assert.equal(verifyPayzoneSignature(rawBody, `sha256=${validSig.toUpperCase()}`, secret), true);
  assert.equal(verifyPayzoneSignature(rawBody.replace("49", "1"), validSig, secret), false);
  assert.equal(verifyPayzoneSignature(rawBody, "0000", secret), false);
  assert.equal(verifyPayzoneSignature(rawBody, undefined, secret), false);
  assert.equal(verifyPayzoneSignature(rawBody, validSig, ""), false);
});

test("CMI ver3 SHA-512 hash escapes pipes/backslashes, sorts case-insensitively, verifies 00+MAD 504 approval, and rejects tampering", () => {
  const storeKey = "CmiStore|Key\\Secret";
  assert.equal(escapeCmiValue("a|b\\c"), "a\\|b\\\\c");

  const callbackParams = {
    clientid: "600001234",
    oid: "sess_cmi_77",
    amount: "449.00",
    currency: "504",
    ProcReturnCode: "00",
    mdStatus: "1",
    encoding: "UTF-8",
  };
  const hash = computeCmiVer3Hash(callbackParams, storeKey);
  const verifiedOk = verifyCmiCallback({ ...callbackParams, HASH: hash }, storeKey);
  assert.deepEqual(verifiedOk, { valid: true, approved: true, reason: "APPROVED" });

  // Declined by bank (ProcReturnCode != 00) with valid signature
  const declinedParams = { ...callbackParams, ProcReturnCode: "05" };
  const declinedHash = computeCmiVer3Hash(declinedParams, storeKey);
  const declinedRes = verifyCmiCallback({ ...declinedParams, HASH: declinedHash }, storeKey);
  assert.equal(declinedRes.valid, true);
  assert.equal(declinedRes.approved, false);

  // Tampered amount invalidates CMI hash
  const tamperedRes = verifyCmiCallback({ ...callbackParams, amount: "1.00", HASH: hash }, storeKey);
  assert.equal(tamperedRes.valid, false);
  assert.equal(tamperedRes.approved, false);
});

test("Sandbox signed callback verifies integrity and rejects forged status or amount", () => {
  const secret = "sandbox_dev_secret";
  const sig = computeSandboxSignature("sess_sb_1", "paid", 49, secret);
  assert.equal(verifySandboxSignature("sess_sb_1", "paid", 49, sig, secret), true);
  assert.equal(verifySandboxSignature("sess_sb_1", "paid", 99, sig, secret), false);
  assert.equal(verifySandboxSignature("sess_sb_1", "refunded", 49, sig, secret), false);
});

test("Subscription state machine handles active, cancelled-but-not-yet-expired, expired auto-downgrade, and renewal stacking", () => {
  const now = 1_750_000_000_000;
  const activeState = computeEffectiveSubscription(
    {
      subscriptionTier: "monthly_premium",
      subscriptionStatus: "active",
      subscriptionExpiresAtMs: now + 86_400_000,
      subscriptionAutoRenew: true,
    },
    now
  );
  assert.equal(activeState.isPremiumActive, true);
  assert.equal(activeState.tier, "monthly_premium");
  assert.equal(activeState.needsExpirySync, false);

  const cancelledStillValid = computeEffectiveSubscription(
    {
      subscriptionTier: "annual_premium",
      subscriptionStatus: "cancelled",
      subscriptionExpiresAtMs: now + 10_000,
      subscriptionAutoRenew: true,
    },
    now
  );
  assert.equal(cancelledStillValid.isPremiumActive, true);
  assert.equal(cancelledStillValid.autoRenew, false);

  const expiredState = computeEffectiveSubscription(
    {
      subscriptionTier: "monthly_premium",
      subscriptionStatus: "active",
      subscriptionExpiresAtMs: now - 1000,
    },
    now
  );
  assert.equal(expiredState.isPremiumActive, false);
  assert.equal(expiredState.tier, "free");
  assert.equal(expiredState.status, "expired");
  assert.equal(expiredState.needsExpirySync, true);

  // Early renewal stacks on top of existing expiration
  const extended = computeNextSubscriptionExpiry(now + 5 * 86_400_000, 30, now);
  assert.equal(extended, now + 35 * 86_400_000);
});

test("Refund coin reversal clamps balance at zero and ad reward anti-fraud enforces disabled, daily cap, and cooldown", () => {
  assert.deepEqual(computeCoinRefundReversal(150, 110), { nextCoins: 40, reversedAmount: 110 });
  assert.deepEqual(computeCoinRefundReversal(30, 110), { nextCoins: 0, reversedAmount: 30 });

  assert.equal(
    validateAdRewardClaimEligibility({
      adsEnabled: true,
      rewardedEnabled: true,
      dailyClaimsCount: 1,
      dailyLimit: 5,
      lastClaimAtMs: 100_000,
      cooldownSeconds: 60,
      nowMs: 200_000,
    }).allowed,
    true
  );

  assert.equal(
    validateAdRewardClaimEligibility({
      adsEnabled: true,
      rewardedEnabled: true,
      dailyClaimsCount: 5,
      dailyLimit: 5,
      lastClaimAtMs: 100_000,
      cooldownSeconds: 60,
      nowMs: 500_000,
    }).error,
    "AD_DAILY_LIMIT_REACHED"
  );

  assert.equal(
    validateAdRewardClaimEligibility({
      adsEnabled: true,
      rewardedEnabled: true,
      dailyClaimsCount: 1,
      dailyLimit: 5,
      lastClaimAtMs: 100_000,
      cooldownSeconds: 60,
      nowMs: 130_000,
    }).error,
    "AD_COOLDOWN_ACTIVE"
  );
});

test("AdMob SSV ECDSA verification validates real ECDSA signature over query parameters", () => {
  const { privateKey, publicKey } = generateKeyPairSync("ec", { namedCurve: "prime256v1" });
  const query = "ad_network=5450213213286189855&ad_unit=123456&custom_data=alice_uid_123&reward_amount=10&reward_item=NX&timestamp=1750000000000&transaction_id=tx_nonce_1&user_id=alice_uid_123";
  const sign = createSign("SHA256");
  sign.update(query, "utf8");
  sign.end();
  const sigBase64Url = sign.sign(privateKey, "base64").replace(/\+/g, "-").replace(/\//g, "_");
  const pem = publicKey.export({ type: "spki", format: "pem" }).toString();

  assert.equal(verifyAdMobSsvEcdsa({ queryWithoutSignature: query, signatureBase64: sigBase64Url, publicKeyPem: pem }), true);
  assert.equal(verifyAdMobSsvEcdsa({ queryWithoutSignature: query.replace("10", "999"), signatureBase64: sigBase64Url, publicKeyPem: pem }), false);
});

test("Payment analytics accurately aggregates gross, refunded, net MAD, coins sold, and active subscribers", () => {
  const now = 1_750_000_000_000;
  const analytics = buildPaymentAnalytics(
    [
      { status: "paid", itemType: "subscription", amountMad: 49 },
      { status: "paid", itemType: "coin_package", amountMad: 19, coinsGranted: 110 },
      { status: "refunded", itemType: "coin_package", amountMad: 99, coinsGranted: 1000 },
      { status: "pending", itemType: "subscription", amountMad: 449 },
      { status: "failed", itemType: "coin_package", amountMad: 49 },
    ],
    [
      { subscriptionTier: "monthly_premium", subscriptionStatus: "active", subscriptionExpiresAtMs: now + 10000 },
      { subscriptionTier: "annual_premium", subscriptionStatus: "cancelled", subscriptionExpiresAtMs: now + 10000 },
      { subscriptionTier: "monthly_premium", subscriptionStatus: "active", subscriptionExpiresAtMs: now - 1000 },
    ],
    now
  );
  assert.equal(analytics.grossRevenueMad, 167);
  assert.equal(analytics.refundedAmountMad, 99);
  assert.equal(analytics.netRevenueMad, 68);
  assert.equal(analytics.paidOrdersCount, 2);
  assert.equal(analytics.refundedOrdersCount, 1);
  assert.equal(analytics.pendingOrdersCount, 1);
  assert.equal(analytics.failedOrdersCount, 1);
  assert.equal(analytics.totalCoinsSold, 110);
  assert.equal(analytics.activeMonthlySubscribers, 1);
  assert.equal(analytics.activeAnnualSubscribers, 1);
});
