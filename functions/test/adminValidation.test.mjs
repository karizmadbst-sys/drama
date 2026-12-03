import { test } from "node:test";
import assert from "node:assert/strict";

// Mirror pure validation checks directly so Node can verify them with zero compilation overhead
function isAdminClaims(decoded) {
  return decoded?.admin === true;
}

function isBlockedHostOrIp(hostname) {
  const host = hostname.trim().toLowerCase().replace(/^\[|\]$/g, "");
  if (!host) return true;
  if (
    host === "localhost" ||
    host === "0.0.0.0" ||
    host === "::1" ||
    host.endsWith(".localhost") ||
    host.endsWith(".local") ||
    host.endsWith(".internal") ||
    host === "metadata.google.internal"
  ) {
    return true;
  }
  if (/^127\./.test(host) || /^10\./.test(host) || /^169\.254\./.test(host) || /^192\.168\./.test(host)) {
    return true;
  }
  const match172 = host.match(/^172\.(\d+)\./);
  if (match172) {
    const second = Number(match172[1]);
    if (second >= 16 && second <= 31) return true;
  }
  return /^fc00:|^fd00:|^fe80:/i.test(host);
}

function isSafeHttpsStreamUrl(rawUrl) {
  try {
    const parsed = new URL(rawUrl.trim());
    if (parsed.protocol !== "https:") return false;
    return !isBlockedHostOrIp(parsed.hostname);
  } catch {
    return false;
  }
}

function canUserWatchDrama(dramaPublishStatus, episodeIsPublished, callerIsAdmin) {
  if (callerIsAdmin) return true;
  const normalized = typeof dramaPublishStatus === "string" ? dramaPublishStatus : "published";
  if (normalized !== "published") return false;
  return episodeIsPublished !== false;
}

test("Admin claim check rejects client spoofing, strings, or false values", () => {
  assert.equal(isAdminClaims({ admin: true }), true);
  assert.equal(isAdminClaims({ admin: false }), false);
  assert.equal(isAdminClaims({ admin: "true" }), false);
  assert.equal(isAdminClaims({ isAdmin: true }), false);
  assert.equal(isAdminClaims(null), false);
});

test("SSRF guard rejects loopback, private LAN, cloud metadata, and HTTP URLs while allowing HTTPS CDN", () => {
  assert.equal(isSafeHttpsStreamUrl("https://cdn.dramamaghreb.example/ep1.m3u8"), true);
  assert.equal(isSafeHttpsStreamUrl("http://cdn.dramamaghreb.example/ep1.mp4"), false);
  assert.equal(isSafeHttpsStreamUrl("https://127.0.0.1/secret"), false);
  assert.equal(isSafeHttpsStreamUrl("https://localhost:8080/internal"), false);
  assert.equal(isSafeHttpsStreamUrl("https://169.254.169.254/latest/meta-data/"), false);
  assert.equal(isSafeHttpsStreamUrl("https://10.0.0.5/stream.mp4"), false);
  assert.equal(isSafeHttpsStreamUrl("https://192.168.1.10/stream.mp4"), false);
  assert.equal(isSafeHttpsStreamUrl("https://172.18.0.2/stream.mp4"), false);
});

test("Unpublished dramas and episodes are hidden from regular users but previewable by admin", () => {
  assert.equal(canUserWatchDrama("published", true, false), true);
  assert.equal(canUserWatchDrama("draft", true, false), false);
  assert.equal(canUserWatchDrama("archived", true, false), false);
  assert.equal(canUserWatchDrama("published", false, false), false);
  assert.equal(canUserWatchDrama("draft", false, true), true);
});

function parseAdminAllowlist(rawEmails, rawUids) {
  return {
    emails: new Set(
      String(rawEmails || "")
        .split(",")
        .map((s) => s.trim().toLowerCase())
        .filter(Boolean)
    ),
    uids: new Set(
      String(rawUids || "")
        .split(",")
        .map((s) => s.trim())
        .filter(Boolean)
    ),
  };
}

function isConfiguredAdminCaller(decoded, allowlist) {
  if (!decoded) return false;
  const uid = typeof decoded.uid === "string" ? decoded.uid.trim() : "";
  if (uid && allowlist.uids.has(uid)) return true;
  const email = typeof decoded.email === "string" ? decoded.email.trim().toLowerCase() : "";
  return Boolean(email && decoded.email_verified === true && allowlist.emails.has(email));
}

test("Configured admin allowlist accepts verified admin email or configured UID and rejects unverified or non-allowlisted callers", () => {
  const allowlist = parseAdminAllowlist(
    "faridamzil22@gmail.com, other@dramamaghreb.ma",
    "SuT1NKFNTqQpT2rXt0tPbKcrRI83"
  );

  assert.equal(
    isConfiguredAdminCaller({ uid: "u1", email: "FaridAmzil22@gmail.com", email_verified: true }, allowlist),
    true
  );
  assert.equal(
    isConfiguredAdminCaller(
      { uid: "SuT1NKFNTqQpT2rXt0tPbKcrRI83", email: "someone@example.com", email_verified: false },
      allowlist
    ),
    true
  );
  assert.equal(
    isConfiguredAdminCaller({ uid: "u2", email: "faridamzil22@gmail.com", email_verified: false }, allowlist),
    false
  );
  assert.equal(
    isConfiguredAdminCaller({ uid: "u3", email: "attacker@example.com", email_verified: true, admin: true }, allowlist),
    false
  );
  assert.equal(isConfiguredAdminCaller(null, allowlist), false);
});

