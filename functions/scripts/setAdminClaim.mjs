#!/usr/bin/env node
/**
 * Trusted server-side CLI utility to grant or revoke the Firebase Auth `admin: true`
 * custom claim using Firebase Admin SDK credentials (never embedded in client apps).
 *
 * Works on the Firebase Spark (free) plan without deploying Cloud Functions or using gcloud CLI
 * when GOOGLE_APPLICATION_CREDENTIALS points to a Firebase Service Account JSON key generated
 * from Firebase Console -> Project Settings -> Service accounts.
 *
 * Usage:
 *   GOOGLE_APPLICATION_CREDENTIALS=/path/to/serviceAccount.json \
 *     node scripts/setAdminClaim.mjs --uid SuT1NKFNTqQpT2rXt0tPbKcrRI83 --project drama-maghreb
 *
 * Revoke:
 *   node scripts/setAdminClaim.mjs --uid SuT1NKFNTqQpT2rXt0tPbKcrRI83 --project drama-maghreb --revoke
 */
import { initializeApp, applicationDefault } from "firebase-admin/app";
import { getAuth } from "firebase-admin/auth";

const args = process.argv.slice(2);
const emailIndex = args.indexOf("--email");
const uidIndex = args.indexOf("--uid");
const projectIndex = args.indexOf("--project");
const revoke = args.includes("--revoke");

const email =
  (emailIndex >= 0 ? args[emailIndex + 1] : null) ||
  process.env.ADMIN_EMAIL ||
  null;
const uid =
  (uidIndex >= 0 ? args[uidIndex + 1] : null) ||
  process.env.ADMIN_UID ||
  null;
const projectId =
  (projectIndex >= 0 ? args[projectIndex + 1] : null) ||
  process.env.FIREBASE_PROJECT_ID ||
  process.env.GCLOUD_PROJECT ||
  "drama-maghreb";

if (!email && !uid) {
  console.error("Provide --email <admin-email> / ADMIN_EMAIL or --uid <firebase-uid> / ADMIN_UID");
  process.exit(1);
}

initializeApp({
  credential: applicationDefault(),
  projectId,
});
const auth = getAuth();

async function main() {
  const user = uid ? await auth.getUser(uid) : await auth.getUserByEmail(email);
  const existingClaims = user.customClaims || {};
  const nextClaims = { ...existingClaims };
  if (revoke) {
    delete nextClaims.admin;
  } else {
    nextClaims.admin = true;
  }
  await auth.setCustomUserClaims(user.uid, nextClaims);
  await auth.revokeRefreshTokens(user.uid);
  const verifiedUser = await auth.getUser(user.uid);
  const hasAdminClaim = verifiedUser.customClaims?.admin === true;
  console.log(
    revoke
      ? `Revoked admin custom claim for ${verifiedUser.email || verifiedUser.uid} (project=${projectId}, admin=${hasAdminClaim})`
      : `Verified { admin: ${hasAdminClaim} } custom claim for ${verifiedUser.email || verifiedUser.uid} (uid=${verifiedUser.uid}, project=${projectId}). User should re-sign-in or refresh ID token.`
  );
  if (!revoke && !hasAdminClaim) {
    throw new Error("Verification failed: admin custom claim was not persisted.");
  }
}

main().catch((err) => {
  console.error("Failed to update custom claim:", err.message || err);
  process.exit(1);
});
