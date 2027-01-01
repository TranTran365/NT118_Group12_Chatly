/**
 * One-time migration for legacy public users/{uid}.fcmToken fields.
 *
 * Run with Application Default Credentials for the target Firebase project:
 *   GOOGLE_CLOUD_PROJECT=your-project-id node migrate-legacy-fcm-tokens.js
 *
 * The script moves each legacy token into users/{uid}/devices/{installationId}
 * using a deterministic legacy document ID, then removes the public field.
 */
const crypto = require("crypto");
const admin = require("firebase-admin");

const projectId = process.env.GOOGLE_CLOUD_PROJECT || process.env.GCLOUD_PROJECT;
if (!projectId) {
  throw new Error("Set GOOGLE_CLOUD_PROJECT to the Firebase project ID.");
}

admin.initializeApp({ projectId });
const db = admin.firestore();

function legacyDeviceId(token) {
  const digest = crypto.createHash("sha256").update(token).digest("hex").slice(0, 32);
  return "legacy_" + digest;
}

async function migrate() {
  const users = await db.collection("users").get();
  let migrated = 0;
  let batch = db.batch();
  let writes = 0;

  for (const userDoc of users.docs) {
    const token = userDoc.get("fcmToken");
    if (typeof token !== "string" || token.trim().length === 0) continue;

    const normalizedToken = token.trim();
    const deviceRef = userDoc.ref.collection("devices").doc(legacyDeviceId(normalizedToken));
    batch.set(deviceRef, {
      fcmToken: normalizedToken,
      updatedAt: admin.firestore.FieldValue.serverTimestamp(),
      migratedFromLegacyField: true
    }, { merge: true });
    batch.update(userDoc.ref, { fcmToken: admin.firestore.FieldValue.delete() });
    writes += 2;
    migrated += 1;

    if (writes >= 400) {
      await batch.commit();
      batch = db.batch();
      writes = 0;
    }
  }

  if (writes > 0) await batch.commit();
  console.log("Migrated legacy FCM tokens:", migrated);
}

migrate().catch((error) => {
  console.error("Legacy FCM token migration failed:", error);
  process.exitCode = 1;
});

