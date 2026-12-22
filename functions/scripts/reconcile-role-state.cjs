#!/usr/bin/env node
'use strict';

/**
 * Explicit, operator-approved reconciliation for Firebase Auth role claims
 * and Firestore users/{uid}.role. Default mode is read-only.
 *
 * Dry run:
 *   node functions/scripts/reconcile-role-state.cjs --project <id> --uid <uid> --expected-role <ROLE>
 *
 * Apply:
 *   node functions/scripts/reconcile-role-state.cjs --project <id> --uid <uid> --expected-role <ROLE> --apply
 *   Then type the exact project ID when prompted.
 *
 * The expected role must come from an independently approved administrative
 * record. This tool never infers which side of a mismatch is correct.
 */

const ROLES = new Set([
  'CONTRIBUTOR', 'VALIDATOR', 'EXPERT', 'RESEARCHER', 'MODERATOR',
  'DATA_STEWARD', 'AUDITOR', 'ADMIN', 'SUPER_ADMIN'
]);

async function reconcileRoleState({ auth, db, uid, expectedRole, apply = false, now = Date.now() }) {
  if (!uid || typeof uid !== 'string') throw new Error('A target --uid is required.');
  if (!ROLES.has(expectedRole)) throw new Error('A valid --expected-role is required.');
  const user = await auth.getUser(uid);
  const profileRef = db.collection('users').doc(uid);
  const profileSnap = await profileRef.get();
  if (!profileSnap.exists) throw new Error('Target has no Firestore profile; refusing automatic profile creation.');
  const profile = profileSnap.data() ?? {};
  const claimRole = user.customClaims?.role;
  const profileRole = profile.role;
  const pendingPasswordChange =
    user.customClaims?.mustChangePassword === true || profile.mustChangePassword === true;

  const report = {
    uid,
    email: user.email ?? null,
    enabled: !user.disabled,
    emailVerified: user.emailVerified === true,
    claimRole: claimRole ?? null,
    profileRole: profileRole ?? null,
    expectedRole,
    pendingPasswordChange,
    consistent: claimRole === expectedRole && profileRole === expectedRole,
    applied: false
  };

  if (!apply) return report;
  if (user.disabled) throw new Error('Target account is disabled; no changes made.');
  if (!user.email || !user.emailVerified) throw new Error('Target account must have a verified email; no changes made.');
  if (pendingPasswordChange) throw new Error('Target must complete the required password change before reconciliation.');
  if (!ROLES.has(profileRole)) throw new Error('Existing Firestore role is invalid; manual investigation is required.');
  if (claimRole !== undefined && !ROLES.has(claimRole)) throw new Error('Existing Auth role claim is invalid; manual investigation is required.');

  // Set Auth first. During the short mismatch window, security rules fail closed.
  // If the profile update fails, rerunning this explicit command is safe.
  await auth.setCustomUserClaims(uid, { ...(user.customClaims ?? {}), role: expectedRole });
  await profileRef.set({
    role: expectedRole,
    roleReconciledAt: now,
    roleReconciliationMethod: 'operator-approved-script'
  }, { merge: true });
  await db.collection('auditLogs').doc().set({
    action: 'ROLE_STATE_RECONCILED',
    actorUid: 'trusted-operator-script',
    targetUid: uid,
    previousAuthRole: claimRole ?? null,
    previousProfileRole: profileRole ?? null,
    newRole: expectedRole,
    createdAt: now
  });

  return { ...report, claimRole: expectedRole, profileRole: expectedRole, consistent: true, applied: true };
}

async function main(argv) {
  const { parseArgs } = require('node:util');
  const { values } = parseArgs({
    args: argv,
    options: {
      project: { type: 'string' },
      uid: { type: 'string' },
      'expected-role': { type: 'string' },
      apply: { type: 'boolean', default: false }
    }
  });
  if (!values.project || !values.uid || !values['expected-role']) {
    throw new Error('Usage: node functions/scripts/reconcile-role-state.cjs --project <id> --uid <uid> --expected-role <ROLE> [--apply]');
  }

  if (values.apply) {
    const readline = require('node:readline/promises');
    const rl = readline.createInterface({ input: process.stdin, output: process.stdout });
    const answer = await rl.question(`Apply role ${values['expected-role']} to ${values.uid} in project "${values.project}"? Type the project ID to confirm: `);
    rl.close();
    if (answer.trim() !== values.project) throw new Error('Cancelled; nothing was changed.');
  }

  const { initializeApp, applicationDefault } = require('firebase-admin/app');
  const usingEmulators = Boolean(process.env.FIRESTORE_EMULATOR_HOST || process.env.FIREBASE_AUTH_EMULATOR_HOST);
  initializeApp(usingEmulators
    ? { projectId: values.project }
    : { credential: applicationDefault(), projectId: values.project });

  const result = await reconcileRoleState({
    auth: require('firebase-admin/auth').getAuth(),
    db: require('firebase-admin/firestore').getFirestore(),
    uid: values.uid,
    expectedRole: values['expected-role'],
    apply: values.apply
  });
  console.log(JSON.stringify(result, null, 2));
  if (!values.apply) console.log('DRY RUN ONLY: no account or database records were changed.');
}

if (require.main === module) {
  main(process.argv.slice(2)).catch(error => {
    console.error(error.message);
    process.exit(1);
  });
}

module.exports = { reconcileRoleState };
