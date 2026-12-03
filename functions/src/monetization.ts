import { createHmac, createHash, createVerify, timingSafeEqual } from "node:crypto";

export type PaymentProviderName = "payzone" | "cmi" | "sandbox";
export type SubscriptionTierName = "free" | "monthly" | "annual" | "monthly_premium" | "annual_premium";
export type SubscriptionStatusName = "none" | "active" | "cancelled" | "expired";
export type PaymentItemType = "coin_package" | "subscription";
export type PaymentSessionStatusName = "pending" | "paid" | "failed" | "refunded" | "expired";

export interface MonetizationConfigRecord {
  currency: string;
  activePaymentProvider: PaymentProviderName;
  sandboxModeEnabled: boolean;
  monthlyPriceMad: number;
  monthlyDurationDays: number;
  monthlyActive: boolean;
  annualPriceMad: number;
  annualDurationDays: number;
  annualActive: boolean;
  adsEnabled: boolean;
  preRollEnabled: boolean;
  interstitialEnabled: boolean;
  rewardedEnabled: boolean;
  preRollFrequency: number;
  interstitialFrequency: number;
  rewardedCoinsAmount: number;
  rewardedDailyLimit: number;
  rewardedCooldownSeconds: number;
  adMobRewardedUnitId: string;
  adMobInterstitialUnitId: string;
}

export interface CoinPackageRecord {
  id: string;
  titleDarija: string;
  titleArabic: string;
  titleFrench: string;
  coins: number;
  bonusCoins: number;
  priceMad: number;
  badge: string;
  active: boolean;
  sortOrder: number;
}

export const DEFAULT_MONETIZATION_CONFIG: MonetizationConfigRecord = {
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
  rewardedDailyLimit: 5,
  rewardedCooldownSeconds: 60,
  adMobRewardedUnitId: "ca-app-pub-3940256099942544/5224354917",
  adMobInterstitialUnitId: "ca-app-pub-3940256099942544/1033173712",
};

export const DEFAULT_COIN_PACKAGES: CoinPackageRecord[] = [
  {
    id: "nx_starter_100",
    titleDarija: "باقة البداية • 100 NX",
    titleArabic: "باقة البداية • 100 NX",
    titleFrench: "Pack Découverte • 100 NX",
    coins: 100,
    bonusCoins: 10,
    priceMad: 19,
    badge: "",
    active: true,
    sortOrder: 1,
  },
  {
    id: "nx_popular_300",
    titleDarija: "باقة المشاهدة • 300 NX",
    titleArabic: "باقة المشاهدة • 300 NX",
    titleFrench: "Pack Populaire • 300 NX",
    coins: 300,
    bonusCoins: 50,
    priceMad: 49,
    badge: "POPULAR",
    active: true,
    sortOrder: 2,
  },
  {
    id: "nx_vip_800",
    titleDarija: "باقة كبار الشخصيات • 800 NX",
    titleArabic: "باقة كبار الشخصيات • 800 NX",
    titleFrench: "Pack VIP • 800 NX",
    coins: 800,
    bonusCoins: 200,
    priceMad: 99,
    badge: "BEST_VALUE",
    active: true,
    sortOrder: 3,
  },
];

export function safeTimingEqualText(a: string, b: string): boolean {
  if (!a || !b) return false;
  const bufA = Buffer.from(a, "utf8");
  const bufB = Buffer.from(b, "utf8");
  if (bufA.length !== bufB.length) return false;
  return timingSafeEqual(bufA, bufB);
}

export function computePayzoneHmac(rawPayload: string | Buffer, secretKey: string): string {
  return createHmac("sha256", secretKey).update(rawPayload).digest("hex");
}

export function verifyPayzoneSignature(
  rawPayload: string | Buffer,
  signatureHeader: string | undefined,
  secretKey: string
): boolean {
  if (!secretKey || !signatureHeader) return false;
  const normalizedHeader = signatureHeader.trim().replace(/^sha256=/i, "").toLowerCase();
  const expected = computePayzoneHmac(rawPayload, secretKey).toLowerCase();
  return safeTimingEqualText(normalizedHeader, expected);
}

export function escapeCmiValue(val: unknown): string {
  return String(val ?? "")
    .replace(/\\/g, "\\\\")
    .replace(/\|/g, "\\|");
}

export function computeCmiVer3Hash(
  params: Record<string, unknown>,
  storeKey: string
): string {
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

export function verifyCmiCallback(
  params: Record<string, unknown>,
  storeKey: string
): { valid: boolean; approved: boolean; reason: string } {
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

export function computeSandboxSignature(
  sessionId: string,
  status: string,
  amountMad: number,
  secret: string
): string {
  const payload = `${sessionId}|${status}|${Number(amountMad).toFixed(2)}`;
  return createHmac("sha256", secret).update(payload, "utf8").digest("hex");
}

export function verifySandboxSignature(
  sessionId: string,
  status: string,
  amountMad: number,
  signature: string | undefined,
  secret: string
): boolean {
  if (!signature || !secret) return false;
  const expected = computeSandboxSignature(sessionId, status, amountMad, secret);
  return safeTimingEqualText(signature.trim().toLowerCase(), expected.toLowerCase());
}

export interface EffectiveSubscriptionState {
  tier: SubscriptionTierName;
  status: SubscriptionStatusName;
  expiresAtMs: number;
  autoRenew: boolean;
  provider: string | null;
  planId: string | null;
  isPremiumActive: boolean;
  needsExpirySync: boolean;
}

export function computeEffectiveSubscription(
  userData: Record<string, unknown> | undefined | null,
  nowMs: number = Date.now()
): EffectiveSubscriptionState {
  const rawTier = String(userData?.subscriptionTier ?? "free") as SubscriptionTierName;
  const rawStatus = String(userData?.subscriptionStatus ?? "none") as SubscriptionStatusName;
  const expiresAtMs = Math.max(0, Number(userData?.subscriptionExpiresAtMs ?? 0));
  const autoRenew = Boolean(userData?.subscriptionAutoRenew);
  const provider = userData?.subscriptionProvider ? String(userData.subscriptionProvider) : null;
  const planId = userData?.subscriptionPlanId ? String(userData.subscriptionPlanId) : null;

  const isPaidTier =
    rawTier === "monthly" ||
    rawTier === "annual" ||
    rawTier === "monthly_premium" ||
    rawTier === "annual_premium";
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

export function computeNextSubscriptionExpiry(
  currentExpiresAtMs: number,
  durationDays: number,
  nowMs: number = Date.now()
): number {
  const baseMs = Math.max(Number(currentExpiresAtMs || 0), nowMs);
  const safeDays = Math.max(1, Math.min(730, Math.floor(durationDays)));
  return baseMs + safeDays * 24 * 60 * 60 * 1000;
}

export function computeCoinRefundReversal(
  currentCoins: number,
  coinsGranted: number
): { nextCoins: number; reversedAmount: number } {
  const safeCurrent = Math.max(0, Math.floor(currentCoins));
  const safeGranted = Math.max(0, Math.floor(coinsGranted));
  const nextCoins = Math.max(0, safeCurrent - safeGranted);
  return {
    nextCoins,
    reversedAmount: safeCurrent - nextCoins,
  };
}

export function validateAdRewardClaimEligibility(params: {
  adsEnabled: boolean;
  rewardedEnabled: boolean;
  dailyClaimsCount: number;
  dailyLimit: number;
  lastClaimAtMs: number;
  cooldownSeconds: number;
  nowMs: number;
}): { allowed: boolean; error?: string } {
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

export function verifyAdMobSsvEcdsa(params: {
  queryWithoutSignature: string;
  signatureBase64: string;
  publicKeyPem: string;
}): boolean {
  if (!params.queryWithoutSignature || !params.signatureBase64 || !params.publicKeyPem) {
    return false;
  }
  try {
    const verifier = createVerify("SHA256");
    verifier.update(params.queryWithoutSignature, "utf8");
    verifier.end();
    const normalizedSig = params.signatureBase64.replace(/-/g, "+").replace(/_/g, "/");
    return verifier.verify(params.publicKeyPem, Buffer.from(normalizedSig, "base64"));
  } catch {
    return false;
  }
}

export function buildPaymentAnalytics(
  sessions: Array<{
    status?: string;
    itemType?: string;
    kind?: string;
    amountMad?: number;
    coinsGranted?: number;
    provider?: string;
  }>,
  users: Array<{
    subscriptionTier?: string;
    tier?: string;
    subscriptionStatus?: string;
    status?: string;
    subscriptionExpiresAtMs?: number;
    expiresAtMs?: number;
  }>,
  nowMs: number = Date.now()
) {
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
    const resolvedType = s.itemType || (s.kind === "coins" ? "coin_package" : s.kind);
    if (status === "paid") {
      paidCount++;
      grossRevenueMad += amt;
      if (resolvedType === "coin_package") {
        coinOrdersCount++;
        totalCoinsSold += Number(s.coinsGranted || 0);
      } else if (resolvedType === "subscription") {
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
    const eff = computeEffectiveSubscription(
      {
        subscriptionTier: u.subscriptionTier ?? u.tier,
        subscriptionStatus: u.subscriptionStatus ?? u.status,
        subscriptionExpiresAtMs: u.subscriptionExpiresAtMs ?? u.expiresAtMs,
      },
      nowMs
    );
    if (eff.isPremiumActive) {
      if (eff.tier === "monthly" || eff.tier === "monthly_premium") activeMonthlySubscribers++;
      else if (eff.tier === "annual" || eff.tier === "annual_premium") activeAnnualSubscribers++;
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
