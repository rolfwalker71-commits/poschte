import { dirname } from 'node:path';

export const config = {
  port: Number(process.env.PORT ?? 5211),
  dbPath: process.env.DB_PATH ?? './.data/poschte.db',
  publicUrl: (process.env.PUBLIC_URL ?? 'http://localhost:5211').replace(/\/+$/, ''),
  trustProxy: process.env.TRUST_PROXY === '1',
  // Dort liegen google-services.json und firebase-service-account.json, nie im Repo.
  firebaseFolder: process.env.FIREBASE_DIR ?? dirname(process.env.DB_PATH ?? './.data/poschte.db'),
};
