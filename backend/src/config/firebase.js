const fs = require('fs');
const path = require('path');
const admin = require('firebase-admin');

let firebaseInitialized = false;

function initFirebase() {
  if (firebaseInitialized || admin.apps.length > 0) {
    firebaseInitialized = true;
    return admin;
  }

  try {
    const serviceAccountPath = process.env.FIREBASE_SERVICE_ACCOUNT_PATH;
    if (serviceAccountPath) {
      const resolvedPath = path.resolve(process.cwd(), serviceAccountPath);
      if (fs.existsSync(resolvedPath)) {
        const serviceAccount = JSON.parse(fs.readFileSync(resolvedPath, 'utf8'));
        admin.initializeApp({
          credential: admin.credential.cert(serviceAccount),
        });
        firebaseInitialized = true;
        console.log('[FCM] Firebase Admin initialized via service account JSON file.');
        return admin;
      }
    }

    if (
      process.env.FIREBASE_PROJECT_ID &&
      process.env.FIREBASE_CLIENT_EMAIL &&
      process.env.FIREBASE_PRIVATE_KEY
    ) {
      admin.initializeApp({
        credential: admin.credential.cert({
          projectId: process.env.FIREBASE_PROJECT_ID,
          clientEmail: process.env.FIREBASE_CLIENT_EMAIL,
          privateKey: process.env.FIREBASE_PRIVATE_KEY.replace(/\\n/g, '\n'),
        }),
      });
      firebaseInitialized = true;
      console.log('[FCM] Firebase Admin initialized via environment credentials.');
      return admin;
    }

    console.warn(
      '[FCM] Firebase credentials not configured yet. Backend will run normally, and FCM push alerts will activate once credentials are set.'
    );
  } catch (error) {
    console.error('[FCM] Failed to initialize Firebase Admin:', error.message);
  }

  return null;
}

function isFirebaseReady() {
  return firebaseInitialized && admin.apps.length > 0;
}

module.exports = {
  admin,
  initFirebase,
  isFirebaseReady,
};
