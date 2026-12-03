import { createHmac, createHash, createVerify, timingSafeEqual } from "node:crypto";

export function safeTimingEqualText(a, b) {
  if (!a || !b) return false;
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

export function computePayzoneHmac(rawPayload, secretKey) {
  return createHmac("sha256", secretKey).update(rawPayload).digest("hex");
}

export function verifyPayzoneSignature(rawPayload, signatureHeader, secretKey) {
  if (!secretKey || !signatureHeader) return false;
  const normalizedHeader = signatureHeader.trim().replace(/^sha256=/i, "").toLowerCase();
  const expected = computePayzoneHmac(rawPayload, secretKey).toLowerCase();
  return safeTimingEqualText(normalizedHeader, expected);
}

export function escapeCmiValue(val) {
  return String(val ?? "")
    .replace(/\\/g, "\\\\")
    .replace(/\|/g, "\\|");
}

export function computeCmiVer3Hash(params, storeKey) {
  const keys = Object.keys(params)
    .filter((k) => {
      const lower = k.toLowerCase();
      return lower !== "hash" && lower !== "encoding";
    })
    .sort((a, b) => a.toLowerCase().localeCompare(b.toLowerCase(), "en-US"));

  const joined = keys.map((k) => escapeCmiValue(params[k])).join("|");
  const plaintext = `${joined}|${escapeCmiValue(storeKey)}`;
  return createHash("sha512").update(plaintext, "utf8").digest("base64");
}

export function verifyCmiCallback(params, storeKey) {
  if (!storeKey) {
    return { valid: false, approved: false, reason: "CMI_STORE_KEY_NOT_CONFIGURED" };
  }
  const incomingHash = String(params.HASH ?? params.hash ?? "").trim();
  if (!incomingHash) {
    return { valid: false, approved: false, reason: "MISSING_CMI_HASH" };
  }
  const expectedHash = computeCmiVer3Hash(params, storeKey);
  if (!safeTimingEqualText(incomingHash, expectedHash)) {
    return { valid: false, approved: false, reason: "INVALID_CMI_HASH" };
  }
  const procReturnCode = String(params.ProcReturnCode ?? "").trim();
  const currency = String(params.currency ?? "504").trim();
  if (currency !== "504") {
    return { valid: true, approved: false, reason: "INVALID_CURRENCY" };
  }
  const approved = procReturnCode === "00";
  return {
    valid: true,
    approved,
    reason: approved ? "APPROVED" : `CMI_DECLINED_${procReturnCode || "UNKNOWN"}`,
  };
}

export function computeSandboxSignature(sessionId, status, amountMad, secret) {
  const payload = `${sessionId}|${status}|${Number(amountMad).toFixed(2)}`;
  return createHmac("sha256", secret).update(payload, "utf8").digest("hex");
}

export function verifySandboxSignature(sessionId, status, amountMad, signature, secret) {
  if (!signature || !secret) return false;
  const expected = computeSandboxSignature(sessionId, status, amountMad, secret);
  return safeTimingEqualText(signature.trim().toLowerCase(), expected.toLowerCase());
}

export function computeEffectiveSubscription(userData, nowMs = Date.now()) {
  const rawTier = String(userData?.subscriptionTier ?? "free");
  const rawStatus = String(userData?.subscriptionStatus ?? "none");
  const expiresAtMs = Math.max(0, Number(userData?.subscriptionExpiresAtMs ?? 0));
  const autoRenew = Boolean(userData?.subscriptionAutoRenew);
  const provider = userData?.subscriptionProvider ? String(userData.subscriptionProvider) : null;
  const planId = userData?.subscriptionPlanId ? String(userData.subscriptionPlanId) : null;

  const isPaidTier = rawTier === "monthly_premium" || rawTier === "annual_premium";
  const hasActiveWindow = (rawStatus === "active" || rawStatus === "cancelled") && expiresAtMs > nowMs;

  if (isPaidTier && hasActiveWindow) {
    return {
      tier: rawTier,
      status: rawStatus,
      expiresAtMs,
      autoRenew: rawStatus === "active" ? autoRenew : false,
      provider,
      planId,
      isPremiumActive: true,
      needsExpirySync: false,
    };
  }

  const needsExpirySync = isPaidTier && (rawStatus === "active" || rawStatus === "cancelled") && expiresAtMs <= nowMs;
  return {
    tier: "free",
    status: needsExpirySync ? "expired" : rawStatus === "expired" ? "expired" : "none",
    expiresAtMs,
    autoRenew: false,
    provider,
    planId,
    isPremiumActive: false,
    needsExpirySync,
  };
}

export function computeNextSubscriptionExpiry(currentExpiresAtMs, durationDays, nowMs = Date.now()) {
  const baseMs = Math.max(Number(currentExpiresAtMs || 0), nowMs);
  const safeDays = Math.max(1, Math.min(730, Math.floor(durationDays)));
  return baseMs + safeDays * 24 * 60 * 60 * 1000;
}

export function computeCoinRefundReversal(currentCoins, coinsGranted) {
  const safeCurrent = Math.max(0, Math.floor(currentCoins));
  const safeGranted = Math.max(0, Math.floor(coinsGranted));
  const nextCoins = Math.max(0, safeCurrent - safeGranted);
  return {
    nextCoins,
    reversedAmount: safeCurrent - nextCoins,
  };
}

export function validateAdRewardClaimEligibility(params) {
  if (!params.adsEnabled || !params.rewardedEnabled) {
    return { allowed: false, error: "REWARDED_ADS_DISABLED" };
  }
  if (params.dailyClaimsCount >= Math.max(1, params.dailyLimit)) {
    return { allowed: false, error: "AD_DAILY_LIMIT_REACHED" };
  }
  if (
    params.lastClaimAtMs > 0 &&
    params.nowMs - params.lastClaimAtMs < Math.max(0, params.cooldownSeconds) * 1000
  ) {
    return { allowed: false, error: "AD_COOLDOWN_ACTIVE" };
  }
  return { allowed: true };
}

export function verifyAdMobSsvEcdsa({ queryWithoutSignature, signatureBase64, publicKeyPem }) {
  if (!queryWithoutSignature || !signatureBase64 || !publicKeyPem) {
    return false;
  }
  try {
    const verifier = createVerify("SHA256");
    verifier.update(queryWithoutSignature, "utf8");
    verifier.end();
    const normalizedSig = signatureBase64.replace(/-/g, "+").replace(/_/g, "/");
    return verifier.verify(publicKeyPem, Buffer.from(normalizedSig, "base64"));
  } catch {
    return false;
  }
}

export function buildPaymentAnalytics(sessions, users, nowMs = Date.now()) {
  let grossRevenueMad = 0;
  let refundedAmountMad = 0;
  let paidCount = 0;
  let pendingCount = 0;
  let failedCount = 0;
  let refundedCount = 0;
  let totalCoinsSold = 0;
  let subscriptionOrdersCount = 0;
  let coinOrdersCount = 0;

  for (const s of sessions) {
    const amt = Number(s.amountMad || 0);
    const status = String(s.status || "pending");
    if (status === "paid") {
      paidCount++;
      grossRevenueMad += amt;
      if (s.itemType === "coin_package") {
        coinOrdersCount++;
        totalCoinsSold += Number(s.coinsGranted || 0);
      } else if (s.itemType === "subscription") {
        subscriptionOrdersCount++;
      }
    } else if (status === "refunded") {
      refundedCount++;
      grossRevenueMad += amt;
      refundedAmountMad += amt;
    } else if (status === "pending") {
      pendingCount++;
    } else if (status === "failed" || status === "expired") {
      failedCount++;
    }
  }

  let activeMonthlySubscribers = 0;
  let activeAnnualSubscribers = 0;
  for (const u of users) {
    const eff = computeEffectiveSubscription(u, nowMs);
    if (eff.isPremiumActive) {
      if (eff.tier === "monthly_premium") activeMonthlySubscribers++;
      else if (eff.tier === "annual_premium") activeAnnualSubscribers++;
    }
  }

  return {
    currency: "MAD",
    grossRevenueMad: Number(grossRevenueMad.toFixed(2)),
    refundedAmountMad: Number(refundedAmountMad.toFixed(2)),
    netRevenueMad: Number((grossRevenueMad - refundedAmountMad).toFixed(2)),
    paidOrdersCount: paidCount,
    pendingOrdersCount: pendingCount,
    failedOrdersCount: failedCount,
    refundedOrdersCount: refundedCount,
    coinOrdersCount,
    subscriptionOrdersCount,
    totalCoinsSold,
    activeMonthlySubscribers,
    activeAnnualSubscribers,
  };
}
