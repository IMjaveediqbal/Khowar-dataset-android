'use strict';
const { test } = require('node:test');
const assert = require('node:assert/strict');
const { reconcileRoleState } = require('./scripts/reconcile-role-state.cjs');

function fixture({ claimRole = 'VALIDATOR', profileRole = 'CONTRIBUTOR', disabled = false, emailVerified = true, claimPending = false, profilePending = false } = {}) {
  const writes = [];
  const user = { uid: 'target', email: 'target@example.test', emailVerified, disabled, customClaims: { role: claimRole, keepMe: true, ...(claimPending ? { mustChangePassword: true } : {}) } };
  const profile = { role: profileRole, ...(profilePending ? { mustChangePassword: true } : {}) };
  const auth = {
    getUser: async () => user,
    setCustomUserClaims: async (uid, claims) => { writes.push(['claims', uid, claims]); }
  };
  const db = {
    collection: name => ({
      doc: id => ({
        get: async () => ({ exists: name === 'users', data: () => profile }),
        set: async (data, options) => { writes.push([name, id, data, options]); }
      })
    })
  };
  return { auth, db, writes, user, profile };
}

test('dry run reports mismatch and performs no writes', async () => {
  const f = fixture();
  const result = await reconcileRoleState({ ...f, uid: 'target', expectedRole: 'VALIDATOR' });
  assert.equal(result.consistent, false);
  assert.equal(result.applied, false);
  assert.equal(f.writes.length, 0);
});

test('apply requires explicit expected role and preserves unrelated claims', async () => {
  const f = fixture();
  const result = await reconcileRoleState({ ...f, uid: 'target', expectedRole: 'VALIDATOR', apply: true, now: 123 });
  assert.equal(result.consistent, true);
  assert.equal(result.applied, true);
  assert.equal(f.writes[0][0], 'claims');
  assert.equal(f.writes[0][2].keepMe, true);
  assert.equal(f.writes[0][2].role, 'VALIDATOR');
  assert.equal(f.writes[1][2].role, 'VALIDATOR');
  assert.equal(f.writes[2][2].action, 'ROLE_STATE_RECONCILED');
});

test('password-change pending in either source blocks apply', async () => {
  for (const options of [{ claimPending: true }, { profilePending: true }]) {
    const f = fixture(options);
    await assert.rejects(reconcileRoleState({ ...f, uid: 'target', expectedRole: 'VALIDATOR', apply: true }), /password change/);
    assert.equal(f.writes.length, 0);
  }
});

test('disabled or unverified targets are never changed', async () => {
  for (const options of [{ disabled: true }, { emailVerified: false }]) {
    const f = fixture(options);
    await assert.rejects(reconcileRoleState({ ...f, uid: 'target', expectedRole: 'VALIDATOR', apply: true }));
    assert.equal(f.writes.length, 0);
  }
});

test('missing profile, invalid profile role, and invalid expected role fail safely', async () => {
  const missing = fixture();
  missing.db.collection = () => ({ doc: () => ({ get: async () => ({ exists: false }) }) });
  await assert.rejects(reconcileRoleState({ ...missing, uid: 'target', expectedRole: 'VALIDATOR' }), /no Firestore profile/);
  const invalid = fixture();
  invalid.profile.role = 'ROOT';
  await assert.rejects(reconcileRoleState({ ...invalid, uid: 'target', expectedRole: 'VALIDATOR', apply: true }), /Firestore role is invalid/);
  const valid = fixture();
  await assert.rejects(reconcileRoleState({ ...valid, uid: 'target', expectedRole: 'ROOT', apply: true }), /valid --expected-role/);
});
