import { cert, getApp, getApps, initializeApp } from "firebase-admin/app";
import { getFirestore } from "firebase-admin/firestore";

import { config } from "./config.js";

const app = getApps().length
  ? getApp()
  : initializeApp({
      credential: cert({
        projectId: config.firebaseProjectId,
        clientEmail: config.firebaseClientEmail,
        privateKey: config.firebasePrivateKey
      }),
      projectId: config.firebaseProjectId
    });

export const firestore = getFirestore(app);
