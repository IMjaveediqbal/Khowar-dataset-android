const {test,before,after}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {createHash}=require('node:crypto');
// Media is stored at immutable, owner-scoped paths named by the SHA-256 of its bytes.
const contentPath=(id,bytes)=>'speech/contributor/'+id+'/'+createHash('sha256').update(new Uint8Array(bytes)).digest('hex');
const {initializeTestEnvironment,assertFails,assertSucceeds}=require('@firebase/rules-unit-testing');
const {doc,setDoc,updateDoc,getDoc}=require('firebase/firestore');
const {ref:storageRef,uploadBytes,getBytes}=require('firebase/storage');
let env,db,auth,api;
before(async()=>{
 process.env.GCLOUD_PROJECT='demo-khowar';
 // Route Firebase Admin Storage SDK calls to the Storage Emulator as well as client SDK calls.
 process.env.STORAGE_EMULATOR_HOST='http://127.0.0.1:9199';
 api=require('./lib/index');
 db=require('firebase-admin/firestore').getFirestore();auth=require('firebase-admin/auth').getAuth();
 env=await initializeTestEnvironment({projectId:'demo-khowar',firestore:{host:'127.0.0.1',port:8080,rules:fs.readFileSync('../firestore.rules','utf8')},storage:{host:'127.0.0.1',port:9199,rules:fs.readFileSync('../storage.rules','utf8')}});
 for(const [uid,role] of [['contributor','CONTRIBUTOR'],['reader','CONTRIBUTOR'],['validator','VALIDATOR'],['expert','EXPERT'],['researcher','RESEARCHER'],['moderator','MODERATOR'],['admin','ADMIN'],['super','SUPER_ADMIN'],['auditor','AUDITOR'],['admin-candidate','CONTRIBUTOR']]){
  await auth.createUser({uid,email:uid+'@test.invalid',emailVerified:true});await db.collection('users').doc(uid).set({role,displayName:uid});
 }
});
after(async()=>{await env?.cleanup();await require('firebase-admin/app').deleteApp(require('firebase-admin/app').getApp());});
const call=(name,uid,data)=>api[name].run({auth:{uid,token:{}},data});
const word={khowarWord:'کھوار',normalizedKhowarWord:'کھوار',englishMeaning:'Khowar',urduMeaning:'',transliteration:'',partOfSpeech:'NOUN',dialectId:'Central',regionId:'Chitral',licenseId:'CC-BY-SA-4.0'};
test('first submission is blocked until contributor consent is accepted',async()=>{
 const data={collection:'lexicon',recordId:'consent-required',record:word,consent:true,consentVersion:'1.0'};
 await assert.rejects(call('submitDataset','reader',data),{code:'failed-precondition'});
 await call('acceptContributorConsent','reader',{consentVersion:'1.1'});
 await call('submitDataset','reader',data);
 assert.equal((await db.doc('users/reader').get()).data().contributorConsentVersion,'1.1');
});
test('submission retries are idempotent and cannot choose lifecycle or owner',async()=>{
 await call('acceptContributorConsent','contributor',{consentVersion:'1.1'});
 await call('acceptContributorConsent','validator',{consentVersion:'1.1'});
 const data={expectedUid:'contributor',collection:'lexicon',recordId:'word-one',record:{...word,dataStage:'RELEASED',ownerUid:'super'},consent:true,consentVersion:'1.0'};
 await call('submitDataset','contributor',data);await call('submitDataset','contributor',data);
 await assert.rejects(call('submitDataset','contributor',{...data,expectedUid:'different-account'}),{code:'failed-precondition'});
 const row=(await db.doc('lexicon/word-one').get()).data();assert.equal(row.ownerUid,'contributor');assert.equal(row.dataStage,'RAW');
 await call('submitDataset','validator',{...data,expectedUid:'validator',recordId:'validator-word'});
 assert.equal((await db.doc('lexicon/validator-word').get()).data().ownerUid,'validator');
});
test('self review fails and a reviewer decision is stored with audit',async()=>{
 await call('acceptContributorConsent','validator',{consentVersion:'1.1'});
 const data={collection:'lexicon',recordId:'self',record:word,consent:true,consentVersion:'1.0'};
 await call('submitDataset','validator',data);
 await assert.rejects(call('reviewSubmission','validator',{collection:'lexicon',recordId:'self',decision:'APPROVED',comments:'checked',confidenceScore:4}));
 await call('reviewSubmission','expert',{collection:'lexicon',recordId:'self',decision:'APPROVED',comments:'checked',confidenceScore:4});
 assert.equal((await db.doc('lexicon/self').get()).data().status,'APPROVED');
 assert.equal((await db.doc('validation_reviews/lexicon_self_expert').get()).data().validatorId,'expert');
});
test('rules prohibit client lifecycle injection and expose pending only to owner/reviewers',async()=>{
 const contributor=env.authenticatedContext('contributor').firestore();const outsider=env.authenticatedContext('outsider').firestore();const validator=env.authenticatedContext('validator').firestore();
 await assertFails(setDoc(doc(contributor,'lexicon','injected'),{...word,status:'SUBMITTED',ownerUid:'contributor',dataStage:'RELEASED'}));
 await assertFails(getDoc(doc(outsider,'lexicon','word-one')));
 await assertSucceeds(getDoc(doc(contributor,'lexicon','word-one')));
 await assertSucceeds(getDoc(doc(validator,'lexicon','word-one')));
 await assertFails(updateDoc(doc(contributor,'users','contributor'),{role:'SUPER_ADMIN'}));
});
test('community replies update counters atomically and retries do not double count',async()=>{
 await db.doc('communityPosts/post').set({ownerUid:'contributor',answerCount:0,voteScore:0});
 const data={postId:'post',commentId:'comment-one',body:'Helpful reply'};
 await call('addCommunityComment','validator',data);await call('addCommunityComment','validator',data);
 assert.equal((await db.doc('communityPosts/post').get()).data().answerCount,1);
 await assertFails(updateDoc(doc(env.authenticatedContext('validator').firestore(),'communityPosts/post/comments/comment-one'),{accepted:true}));
});
test('withdrawn records are excluded from research export',async()=>{
 await db.doc('lexicon/exportable').set({...word,id:'exportable',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'APPROVED',dataStage:'RESEARCH_READY',consentGranted:true});
 const before=await call('listDataset','researcher',{collection:'lexicon',export:true});assert.ok(before.records.some(x=>x.id==='exportable'));
 await call('withdrawConsent','contributor',{collection:'lexicon',recordId:'exportable'});
 assert.equal((await db.doc('lexicon/exportable').get()).data().status,'ARCHIVED');
 const after=await call('listDataset','researcher',{collection:'lexicon',export:true});assert.ok(!after.records.some(x=>x.id==='exportable'));
});
test('admin cannot demote super admin',async()=>{
 await assert.rejects(call('setUserRole','admin',{targetUid:'super',role:'CONTRIBUTOR',reason:'Security test'}));
 assert.equal((await db.doc('users/super').get()).data().role,'SUPER_ADMIN');
});

test('role promotion requires a verified account, an existing valid profile and matching role records',async()=>{
 await auth.createUser({uid:'unverified-target',email:'unverified-target@test.invalid',emailVerified:false});
 await db.doc('users/unverified-target').set({role:'CONTRIBUTOR'});
 await assert.rejects(call('setUserRole','super',{targetUid:'unverified-target',role:'VALIDATOR',reason:'Verification boundary test'}),{code:'failed-precondition'});

 await auth.createUser({uid:'missing-profile-target',email:'missing-profile-target@test.invalid',emailVerified:true});
 await assert.rejects(call('setUserRole','super',{targetUid:'missing-profile-target',role:'VALIDATOR',reason:'Profile boundary test'}),{code:'failed-precondition'});

 await auth.createUser({uid:'mismatched-target',email:'mismatched-target@test.invalid',emailVerified:true});
 await db.doc('users/mismatched-target').set({role:'CONTRIBUTOR'});
 await auth.setCustomUserClaims('mismatched-target',{role:'ADMIN'});
 await assert.rejects(call('setUserRole','super',{targetUid:'mismatched-target',role:'VALIDATOR',reason:'Claim mismatch boundary test'}),{code:'failed-precondition'});
 assert.equal((await db.doc('users/mismatched-target').get()).data().role,'CONTRIBUTOR');
});

test('only super admin can appoint an admin and nobody can appoint super admin',async()=>{
  await call('setUserRole','super',{targetUid:'admin-candidate',role:'ADMIN',reason:'Approved administrator'});
  assert.equal((await db.doc('users/admin-candidate').get()).data().role,'ADMIN');
  await assert.rejects(call('setUserRole','admin',{targetUid:'reader',role:'ADMIN',reason:'Attempted admin appointment'}));
  await assert.rejects(call('setUserRole','admin',{targetUid:'reader',role:'SUPER_ADMIN',reason:'Attempted root escalation'}));
  assert.equal((await db.doc('users/reader').get()).data().role,'CONTRIBUTOR');
});
test('withdrawal prevents queued records being uploaded later and sends public tombstones',async()=>{
 const createdAt=Date.now()-10000;
 await call('withdrawConsent','contributor',{collection:'sentences'});
 await assert.rejects(call('submitDataset','contributor',{collection:'lexicon',recordId:'late',record:{...word,createdAt},consent:true,consentVersion:'1.0'}));
 const result=await call('listDataset','validator',{collection:'lexicon'});
 assert.ok(result.records.some(x=>x.id==='exportable'&&x.status==='ARCHIVED'));
 const publicResult=await call('listDataset','reader',{collection:'lexicon'});
 assert.deepEqual(publicResult.records.find(x=>x.id==='exportable'),{id:'exportable',tombstone:true});
});
test('concurrent opposite review decisions cannot both commit',async()=>{
 await db.doc('lexicon/race').set({...word,id:'race',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'SUBMITTED',consentGranted:true,dataStage:'RAW'});
 const data={collection:'lexicon',recordId:'race',comments:'Independent review',confidenceScore:4};
 const results=await Promise.allSettled([call('reviewSubmission','validator',{...data,decision:'APPROVED'}),call('reviewSubmission','expert',{...data,decision:'REJECTED'})]);
 assert.equal(results.filter(x=>x.status==='fulfilled').length,1);
});

test('profile updates preserve the protected server role',async()=>{
 const result=await call('saveProfile','expert',{displayName:'Expert reviewer',region:'Chitral',role:'SUPER_ADMIN'});
 assert.equal(result.role,'EXPERT');
 assert.equal((await db.doc('users/expert').get()).data().role,'EXPERT');
});

test('sign-up profiles are trimmed and require a region and a valid username when one is given',async()=>{
 await auth.createUser({uid:'profile-rules',email:'profile-rules@test.invalid'});
 await assert.rejects(call('saveProfile','profile-rules',{displayName:'Profile Rules',region:'  '}),{code:'invalid-argument'});
 await assert.rejects(call('saveProfile','profile-rules',{displayName:'Profile Rules',region:'Chitral',username:'not valid!'}),{code:'invalid-argument'});
 assert.equal((await db.doc('users/profile-rules').get()).exists,false);
 await call('saveProfile','profile-rules',{displayName:'  Profile Rules ',region:' Chitral ',username:''});
 const saved=(await db.doc('users/profile-rules').get()).data();
 assert.equal(saved.displayName,'Profile Rules');assert.equal(saved.region,'Chitral');assert.equal(saved.username,'');
});

test('new public profiles are contributors and preserve unrelated claims',async()=>{
 await auth.createUser({uid:'public-profile',email:'public-profile@test.invalid'});
 await auth.setCustomUserClaims('public-profile',{legacyFlag:true});
 const result=await call('saveProfile','public-profile',{displayName:'Public Profile',region:'Chitral'});
 assert.equal(result.role,'CONTRIBUTOR');
 assert.equal((await db.doc('users/public-profile').get()).data().role,'CONTRIBUTOR');
 const account=await auth.getUser('public-profile');
 assert.equal(account.customClaims.legacyFlag,true);
 assert.equal(account.customClaims.role,'CONTRIBUTOR');
});

test('anonymous browsing accounts cannot submit records or community replies',async()=>{
 await auth.createUser({uid:'anonymous'});
 await assert.rejects(call('submitDataset','anonymous',{collection:'lexicon',recordId:'anonymous-word',record:word,consent:true,consentVersion:'1.0'}));
 await assert.rejects(call('addCommunityComment','anonymous',{postId:'post',commentId:'anonymous-comment',body:'A reply'}));
});

test('bootstrap accounts with temporary passwords hold no authority until changed',async()=>{
 await auth.createUser({uid:'pending-admin',email:'pending-admin@test.invalid'});
 await auth.setCustomUserClaims('pending-admin',{role:'ADMIN',managedAccount:true,mustChangePassword:true});
 await db.doc('users/pending-admin').set({role:'ADMIN',managedAccount:true,mustChangePassword:true,provisionedAt:Date.now()-1000});
 const rbac=await call('getMyRbac','pending-admin',{});
 assert.equal(rbac.role,'ADMIN');assert.equal(rbac.mustChangePassword,true);
 await assert.rejects(call('setUserRole','pending-admin',{targetUid:'reader',role:'VALIDATOR',reason:'Attempted escalation'}),{code:'failed-precondition'});
 await assert.rejects(call('createDatasetDraft','pending-admin',{version:'pending-v1',name:'Draft'}),{code:'failed-precondition'});
 assert.equal((await db.doc('users/reader').get()).data().role,'CONTRIBUTOR');
});
test('only records the caller can see can be reported',async()=>{
 await db.doc('lexicon/private-pending').set({...word,id:'private-pending',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'SUBMITTED',dataStage:'RAW',consentGranted:true});
 const report=(uid,recordId)=>call('reportDataset',uid,{collection:'lexicon',recordId,category:'DUPLICATE_ENTRY',description:'Please check this entry.'});
 const reportsFor=async recordId=>(await db.collection('moderationReports').where('recordId','==',recordId).get()).size;
 // Another contributor cannot see a pending record, so it looks exactly like a missing one.
 await assert.rejects(report('reader','private-pending'),{code:'not-found'});
 await assert.rejects(report('reader','no-such-record'),{code:'not-found'});
 assert.equal((await db.doc('lexicon/private-pending').get()).data().moderationOpen,undefined);
 assert.equal(await reportsFor('private-pending'),0);
 // The owner and reviewers can see it, so they can report it.
 await report('contributor','private-pending');
 await report('validator','private-pending');
 assert.equal(await reportsFor('private-pending'),2);
 assert.equal((await db.doc('lexicon/private-pending').get()).data().moderationOpen,true);
});

test('reports must use one of the categories the app offers, and keep it separate from the description',async()=>{
 await db.doc('lexicon/categorised').set({...word,id:'categorised',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'APPROVED',dataStage:'RAW',consentGranted:true});
 const report=category=>call('reportDataset','reader',{collection:'lexicon',recordId:'categorised',category,description:'Please check this entry.'});
 await assert.rejects(report(undefined),{code:'invalid-argument'});
 await assert.rejects(report('Something else'),{code:'invalid-argument'});
 await assert.rejects(report('offensive_content'),{code:'invalid-argument'});
 assert.equal((await db.doc('lexicon/categorised').get()).data().moderationOpen,undefined);
 const categories=['INACCURATE_TRANSLATION','COPYRIGHT_VIOLATION','PRIVACY_CONCERN','OFFENSIVE_CONTENT','DUPLICATE_ENTRY'];
 for(const category of categories) await report(category);
 const stored=(await db.collection('moderationReports').where('recordId','==','categorised').get()).docs.map(d=>d.data());
 assert.deepEqual(stored.map(r=>r.category).sort(),[...categories].sort());
 assert.ok(stored.every(r=>r.reason==='Please check this entry.'));
});

test('moderators resolve reports, which releases the stage-transition hold',async()=>{
 await db.doc('lexicon/reported').set({...word,id:'reported',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'APPROVED',dataStage:'RAW',consentGranted:true});
 await call('reportDataset','reader',{collection:'lexicon',recordId:'reported',category:'INACCURATE_TRANSLATION',description:'The English meaning is wrong.'});
 assert.equal((await db.doc('lexicon/reported').get()).data().moderationOpen,true);
 const reports=await db.collection('moderationReports').where('recordId','==','reported').get();
 assert.equal(reports.size,1);assert.equal(reports.docs[0].data().category,'INACCURATE_TRANSLATION');
 await assert.rejects(call('transitionDataStage','validator',{collection:'lexicon',recordId:'reported',targetStage:'QUALITY_CHECKED'}));
 await assert.rejects(call('resolveDatasetReports','contributor',{collection:'lexicon',recordId:'reported',notes:'Not my call'}));
 await call('resolveDatasetReports','moderator',{collection:'lexicon',recordId:'reported',notes:'Meaning corrected by contributor.'});
 assert.equal((await db.doc('lexicon/reported').get()).data().moderationOpen,false);
 assert.equal((await reports.docs[0].ref.get()).data().status,'RESOLVED');
 await call('transitionDataStage','validator',{collection:'lexicon',recordId:'reported',targetStage:'QUALITY_CHECKED'});
 assert.equal((await db.doc('lexicon/reported').get()).data().dataStage,'QUALITY_CHECKED');
});

test('moderators can remove a reported record, which tombstones it for other clients',async()=>{
 await db.doc('lexicon/abusive').set({...word,id:'abusive',createdAt:Date.now(),ownerUid:'contributor',contributorId:'contributor',status:'APPROVED',dataStage:'RESEARCH_READY',consentGranted:true});
 await call('reportDataset','reader',{collection:'lexicon',recordId:'abusive',category:'OFFENSIVE_CONTENT',description:'This entry is offensive.'});
 await assert.rejects(call('resolveDatasetReports','moderator',{collection:'lexicon',recordId:'abusive',notes:'Removing it',outcome:'DELETE'}),{code:'invalid-argument'});
 await call('resolveDatasetReports','moderator',{collection:'lexicon',recordId:'abusive',notes:'Confirmed offensive content.',outcome:'REMOVE'});
 const row=(await db.doc('lexicon/abusive').get()).data();
 assert.equal(row.status,'REJECTED');assert.equal(row.moderationOpen,false);assert.equal(row.wasPublic,true);assert.equal(row.removedByModeration,true);
 const publicResult=await call('listDataset','reader',{collection:'lexicon'});
 assert.deepEqual(publicResult.records.find(x=>x.id==='abusive'),{id:'abusive',tombstone:true});
 const exported=await call('listDataset','researcher',{collection:'lexicon',export:true});
 assert.ok(!exported.records.some(x=>x.id==='abusive'));
});

test('moderators cannot resolve reports on their own records',async()=>{
 await db.doc('lexicon/moderator-own').set({...word,id:'moderator-own',createdAt:Date.now(),ownerUid:'moderator',contributorId:'moderator',status:'APPROVED',dataStage:'RAW',consentGranted:true});
 await call('reportDataset','reader',{collection:'lexicon',recordId:'moderator-own',category:'INACCURATE_TRANSLATION',description:'Please check this entry.'});
 await assert.rejects(call('resolveDatasetReports','moderator',{collection:'lexicon',recordId:'moderator-own',notes:'Looks fine to me.'}),{code:'permission-denied'});
 assert.equal((await db.doc('lexicon/moderator-own').get()).data().moderationOpen,true);
});

test('super admin bootstrap promotes an existing account once and is audited',async()=>{
 const {bootstrapSuperAdmin}=require('./scripts/bootstrap-super-admin.cjs');
 await auth.createUser({uid:'founder',email:'founder@test.invalid'});
 await db.doc('users/founder').set({role:'CONTRIBUTOR',displayName:'Founder'});
 await assert.rejects(bootstrapSuperAdmin({auth,db,email:'nobody@test.invalid'}),/Sign up in the app first/);
 await assert.rejects(bootstrapSuperAdmin({auth,db,email:'founder@test.invalid'}),/already exists/);
 assert.equal((await db.doc('users/founder').get()).data().role,'CONTRIBUTOR');
 const result=await bootstrapSuperAdmin({auth,db,email:'Founder@test.invalid',allowAdditional:true});
 assert.equal(result.previousRole,'CONTRIBUTOR');
 assert.equal((await db.doc('users/founder').get()).data().role,'SUPER_ADMIN');
 assert.equal((await db.doc('users/founder').get()).data().displayName,'Founder');
 assert.equal((await auth.getUser('founder')).customClaims.role,'SUPER_ADMIN');
 assert.equal((await call('getMyRbac','founder',{})).role,'SUPER_ADMIN');
 const audit=await db.collection('auditLogs').where('action','==','SUPER_ADMIN_BOOTSTRAPPED').get();
 assert.equal(audit.size,1);assert.equal(audit.docs[0].data().targetUid,'founder');
});

test('speech submission verifies actual Storage bytes, not client-authored checksum metadata',async()=>{
 const bytes=new Uint8Array([1,2,3,4]);
 const actualHash=createHash('sha256').update(bytes).digest('hex');
 const wrongHash='a'.repeat(64);
 // Seed the exact object through Admin SDK so this integration test isolates
 // server-side byte verification; client upload permissions are covered separately.
 const bucket=require('firebase-admin/storage').getStorage().bucket();
 await bucket.file('speech/contributor/integrity-tampered/' + wrongHash).save(Buffer.from(bytes),{
  metadata:{contentType:'audio/mp4',metadata:{sha256:wrongHash}}
 });
 const record={transcriptKhowar:'کھوار جملہ',durationSeconds:2,mediaPath:'speech/contributor/integrity-tampered/' + wrongHash,dialectId:'Central',regionId:'Chitral',licenseId:'CC-BY-SA-4.0'};
 const wrongPathRecord={...record,mediaPath:'speech/contributor/integrity-tampered/' + actualHash};
 await assert.rejects(call('submitDataset','contributor',{expectedUid:'contributor',collection:'speech',recordId:'integrity-tampered',record:wrongPathRecord,mediaIntegrity:{sizeBytes:bytes.length,sha256:wrongHash},consent:true,consentVersion:'1.0'}),{code:'invalid-argument'});
 await assert.rejects(call('submitDataset','contributor',{expectedUid:'contributor',collection:'speech',recordId:'integrity-tampered',record,mediaIntegrity:{sizeBytes:bytes.length,sha256:wrongHash},consent:true,consentVersion:'1.0'}),{code:'failed-precondition'});
 assert.equal((await db.doc('speech/integrity-tampered').get()).exists,false);
 await bucket.file('speech/contributor/integrity-valid/' + actualHash).save(Buffer.from(bytes),{
  metadata:{contentType:'audio/mp4',metadata:{sha256:actualHash}}
 });
 const validRecord={...record,mediaPath:'speech/contributor/integrity-valid/' + actualHash};
 await call('submitDataset','contributor',{expectedUid:'contributor',collection:'speech',recordId:'integrity-valid',record:validRecord,mediaIntegrity:{sizeBytes:bytes.length,sha256:actualHash},consent:true,consentVersion:'1.0'});
 assert.equal((await db.doc('speech/integrity-valid').get()).data().ownerUid,'contributor');
});
test('role claim/profile mismatches fail closed in Firestore and Storage rules',async()=>{
 await db.doc('users/validator').set({role:'VALIDATOR',displayName:'validator'});
 const ownerStorage=env.authenticatedContext('contributor').storage();
 const ownerFile=storageRef(ownerStorage,contentPath('clip-one',[1,2,3]));
 await uploadBytes(ownerFile,new Uint8Array([1,2,3]),{contentType:'audio/mp4'});
 await db.doc('speech/clip-one').set({ownerUid:'contributor',consentGranted:true});
 const mismatchedDb=env.authenticatedContext('validator',{role:'CONTRIBUTOR'}).firestore();
 const mismatchedStorage=env.authenticatedContext('validator',{role:'CONTRIBUTOR'}).storage();
 await assertFails(getDoc(doc(mismatchedDb,'auditLogs','protected')));
 await assertFails(getBytes(storageRef(mismatchedStorage,contentPath('clip-one',[1,2,3]))));
 const validStorage=env.authenticatedContext('validator',{role:'VALIDATOR'}).storage();
 await assertSucceeds(getBytes(storageRef(validStorage,contentPath('clip-one',[1,2,3]))));
});
test('saveProfile fails closed instead of overwriting a role mismatch',async()=>{
 await auth.setCustomUserClaims('expert',{role:'CONTRIBUTOR'});
 await assert.rejects(call('saveProfile','expert',{displayName:'Expert reviewer',region:'Chitral'}),{code:'failed-precondition'});
 assert.equal((await db.doc('users/expert').get()).data().role,'EXPERT');
});
test('public profile creation cannot accept a pre-existing privileged claim',async()=>{
 await auth.createUser({uid:'claimed-admin',email:'claimed-admin@test.invalid'});
 await auth.setCustomUserClaims('claimed-admin',{role:'ADMIN'});
 await assert.rejects(call('saveProfile','claimed-admin',{displayName:'Claimed Admin',region:'Chitral'}),{code:'permission-denied'});
 assert.equal((await db.doc('users/claimed-admin').get()).exists,false);
});
test('managed password completion verifies Identity Toolkit passwordUpdatedAt and retries safely',async()=>{
 const {completeManagedPasswordChange}=require('./lib/passwordChange');
 const uid='password-pending';
 const email=uid+'@test.invalid';
 const apiKey='fake-api-key';
 const authBase='http://'+(process.env.FIREBASE_AUTH_EMULATOR_HOST||'127.0.0.1:9099')+'/identitytoolkit.googleapis.com/v1';
 await auth.createUser({uid,email,password:'Temporary123!'});
 await auth.setCustomUserClaims(uid,{role:'VALIDATOR',managedAccount:true,mustChangePassword:true});
 const provisionedAt=Date.now();
 await db.doc('users/'+uid).set({role:'VALIDATOR',managedAccount:true,mustChangePassword:true,provisionedAt});

 const signIn=async password=>{
  const response=await fetch(authBase+'/accounts:signInWithPassword?key='+apiKey,{
   method:'POST',headers:{'Content-Type':'application/json'},
   body:JSON.stringify({email,password,returnSecureToken:true})
  });
  if(!response.ok) throw new Error(await response.text());
  const result=await response.json();
  const token=await auth.verifyIdToken(result.idToken);
  return {idToken:result.idToken,token};
 };
 const invoke=session=>completeManagedPasswordChange.run({
  auth:{uid,token:session.token},
  data:{firebaseApiKey:apiKey},
  rawRequest:{headers:{authorization:'Bearer '+session.idToken}}
 });

 const temporarySession=await signIn('Temporary123!');
 await assert.rejects(invoke(temporarySession),{code:'failed-precondition'});
 assert.equal((await db.doc('users/'+uid).get()).data().mustChangePassword,true);

 await auth.updateUser(uid,{password:'ChangedPassword123!'});
 const changedSession=await signIn('ChangedPassword123!');
 const lookupResponse=await fetch(authBase+'/accounts:lookup?key='+apiKey,{
  method:'POST',headers:{'Content-Type':'application/json'},
  body:JSON.stringify({idToken:changedSession.idToken})
 });
 if(!lookupResponse.ok) throw new Error(await lookupResponse.text());
 const lookup=await lookupResponse.json();
 const passwordUpdatedAt=Number(lookup.users?.[0]?.passwordUpdatedAt||0);
 assert.ok(passwordUpdatedAt>provisionedAt,'Identity Toolkit must report a password update after provisioning');
 assert.ok(changedSession.token.auth_time*1000>=passwordUpdatedAt-1000,'fresh sign-in must occur after password update');

 const originalSetCustomUserClaims=auth.setCustomUserClaims.bind(auth);
 auth.setCustomUserClaims=async()=>{throw new Error('simulated Auth claims outage');};
 try {
  await assert.rejects(invoke(changedSession),/simulated Auth claims outage/);
 } finally {
  auth.setCustomUserClaims=originalSetCustomUserClaims;
 }
 assert.equal((await db.doc('users/'+uid).get()).data().mustChangePassword,false);
 assert.equal((await auth.getUser(uid)).customClaims.mustChangePassword,true);

 await invoke(changedSession);
 const finalProfile=(await db.doc('users/'+uid).get()).data();
 const finalAccount=await auth.getUser(uid);
 assert.equal(finalProfile.mustChangePassword,false);
 assert.equal(finalAccount.customClaims.mustChangePassword,false);
 const audit=await db.collection('auditLogs').where('action','==','MANAGED_ACCOUNT_PASSWORD_CHANGED').where('targetUid','==',uid).get();
 assert.equal(audit.size,1);
});
test('privileged claims without a matching profile fail closed',async()=>{
 await auth.createUser({uid:'claim-only-admin',email:'claim-only-admin@test.invalid'});
 await auth.setCustomUserClaims('claim-only-admin',{role:'ADMIN'});
 const rbac=await call('getMyRbac','claim-only-admin',{});
 assert.equal(rbac.role,'CONTRIBUTOR');
 await assert.rejects(call('setUserRole','claim-only-admin',{targetUid:'reader',role:'VALIDATOR',reason:'Missing profile boundary'}),{code:'permission-denied'});
});
test('password-change claim blocks callable privileges even if profile flag is stale',async()=>{
 await auth.createUser({uid:'claim-pending-admin',email:'claim-pending-admin@test.invalid'});
 await auth.setCustomUserClaims('claim-pending-admin',{role:'ADMIN',mustChangePassword:true});
 await db.doc('users/claim-pending-admin').set({role:'ADMIN',mustChangePassword:false});
 await assert.rejects(call('setUserRole','claim-pending-admin',{targetUid:'reader',role:'VALIDATOR',reason:'Pending password boundary'}),{code:'failed-precondition'});
});
test('password-change token claim blocks Firestore and Storage reviewer access',async()=>{
 const ownerStorage=env.authenticatedContext('contributor').storage();
 await uploadBytes(storageRef(ownerStorage,contentPath('pending-clip',[4,5,6])),new Uint8Array([4,5,6]),{contentType:'audio/mp4'});
 await db.doc('speech/pending-clip').set({ownerUid:'contributor',consentGranted:true});
 const pendingDb=env.authenticatedContext('validator',{role:'VALIDATOR',mustChangePassword:true}).firestore();
 const pendingStorage=env.authenticatedContext('validator',{role:'VALIDATOR',mustChangePassword:true}).storage();
 await assertFails(getDoc(doc(pendingDb,'auditLogs','protected')));
 await assertFails(getBytes(storageRef(pendingStorage,contentPath('pending-clip',[4,5,6]))));
});

test('audit logs are restricted to auditors and top-level administrators',async()=>{
 const auditorDb=env.authenticatedContext('auditor',{role:'AUDITOR'}).firestore();
 const adminDb=env.authenticatedContext('admin',{role:'ADMIN'}).firestore();
 const expertDb=env.authenticatedContext('expert',{role:'EXPERT'}).firestore();
 const moderatorDb=env.authenticatedContext('moderator',{role:'MODERATOR'}).firestore();
 await db.doc('auditLogs/permission-check').set({action:'TEST'});
 await assertSucceeds(getDoc(doc(auditorDb,'auditLogs','permission-check')));
 await assertSucceeds(getDoc(doc(adminDb,'auditLogs','permission-check')));
 await assertFails(getDoc(doc(expertDb,'auditLogs','permission-check')));
 await assertFails(getDoc(doc(moderatorDb,'auditLogs','permission-check')));
});
test('researchers can read only approved research-ready or released media',async()=>{
 const ownerStorage=env.authenticatedContext('contributor').storage();
 const researcherStorage=env.authenticatedContext('researcher',{role:'RESEARCHER'}).storage();
 await uploadBytes(storageRef(ownerStorage,contentPath('raw-research-clip',[7,8,9])),new Uint8Array([7,8,9]),{contentType:'audio/mp4'});
 await db.doc('speech/raw-research-clip').set({ownerUid:'contributor',consentGranted:true,status:'SUBMITTED',dataStage:'RAW'});
 await assertFails(getBytes(storageRef(researcherStorage,contentPath('raw-research-clip',[7,8,9]))));
 await db.doc('speech/raw-research-clip').update({status:'APPROVED',dataStage:'RESEARCH_READY'});
 await assertSucceeds(getBytes(storageRef(researcherStorage,contentPath('raw-research-clip',[7,8,9]))));
 await db.doc('speech/raw-research-clip').update({dataStage:'QUALITY_CHECKED'});
 await assertFails(getBytes(storageRef(researcherStorage,contentPath('raw-research-clip',[7,8,9]))));
 await db.doc('speech/raw-research-clip').update({dataStage:'RELEASED'});
 await assertSucceeds(getBytes(storageRef(researcherStorage,contentPath('raw-research-clip',[7,8,9]))));
});
test('role promotion rejects targets with a pending password change in Auth claims',async()=>{
 await auth.createUser({uid:'claim-pending-target',email:'claim-pending-target@test.invalid',emailVerified:true});
 await db.doc('users/claim-pending-target').set({role:'CONTRIBUTOR',mustChangePassword:false});
 await auth.setCustomUserClaims('claim-pending-target',{role:'CONTRIBUTOR',mustChangePassword:true});
 await assert.rejects(call('setUserRole','super',{targetUid:'claim-pending-target',role:'VALIDATOR',reason:'Auth password state boundary'}),{code:'failed-precondition'});
 assert.equal((await db.doc('users/claim-pending-target').get()).data().role,'CONTRIBUTOR');
});
