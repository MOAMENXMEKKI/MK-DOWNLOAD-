import test from 'node:test';
import assert from 'node:assert/strict';
import fs from 'node:fs';
import {
  initializeTestEnvironment,
  assertFails,
  assertSucceeds,
} from '@firebase/rules-unit-testing';
import { doc, getDoc, setDoc, updateDoc, deleteDoc, collection, getDocs, serverTimestamp } from 'firebase/firestore';

const PROJECT_ID = 'gen-lang-client-0761232134';
const DATABASE_ID = 'ai-studio-android-moamen-f9ef6f51-5770-4fa3-a605-478e21679f8c';

const rules = fs.readFileSync('firestore.rules', 'utf8');

let testEnv;

test.before(async () => {
  testEnv = await initializeTestEnvironment({
    projectId: PROJECT_ID,
    firestore: {
      rules,
      host: '127.0.0.1',
      port: 8085,
    },
  });
});

test.after(async () => {
  if (testEnv) await testEnv.cleanup();
});

test.beforeEach(async () => {
  await testEnv.clearFirestore();
});

function validVaultPayload(vaultId) {
  return {
    vaultId,
    version: 2,
    profile: { displayName: 'Moamen', theme: 'mint', language: 'ar' },
    debts: [],
    paymentsByDebt: {},
    chargesByDebt: {},
    wallets: [],
    walletTxs: [],
    createdAt: serverTimestamp(),
    updatedAt: serverTimestamp(),
  };
}

test('backupVaults: valid create, get, and update succeed; list & delete fail', async () => {
  const vaultId = 'a'.repeat(64);
  const ctx = testEnv.unauthenticatedContext();
  const db = ctx.firestore(DATABASE_ID);
  const ref = doc(db, 'backupVaults', vaultId);

  await assertSucceeds(setDoc(ref, validVaultPayload(vaultId)));
  const snap = await assertSucceeds(getDoc(ref));
  assert.equal(snap.exists(), true);

  await assertSucceeds(
    updateDoc(ref, {
      profile: { displayName: 'Updated', theme: 'sky', language: 'en' },
      debts: [],
      paymentsByDebt: {},
      chargesByDebt: {},
      wallets: [],
      walletTxs: [],
      updatedAt: serverTimestamp(),
    })
  );

  await assertFails(getDocs(collection(db, 'backupVaults')));
  await assertFails(deleteDoc(ref));
});

test('backupVaults: invalid vaultId or mismatched vaultId fails', async () => {
  const shortId = 'abc123';
  const ctx = testEnv.unauthenticatedContext();
  const db = ctx.firestore(DATABASE_ID);
  await assertFails(setDoc(doc(db, 'backupVaults', shortId), validVaultPayload(shortId)));

  const validId = 'b'.repeat(64);
  await assertFails(setDoc(doc(db, 'backupVaults', validId), validVaultPayload('c'.repeat(64))));
});
