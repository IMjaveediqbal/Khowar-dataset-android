const {test,before,after}=require('node:test');
const assert=require('node:assert/strict');
const fs=require('node:fs');
const {initializeTestEnvironment,assertFails,assertSucceeds}=require('@firebase/rules-unit-testing');
const {ref,uploadBytes,getMetadata,deleteObject}=require('firebase/storage');
const {doc,setDoc,updateDoc}=require('firebase/firestore');

let env;
before(async()=>{
  env=await initializeTestEnvironment({
    projectId:'demo-khowar',
    firestore:{host:'127.0.0.1',port:8080,rules:fs.readFileSync('../firestore.rules','utf8')},
    storage:{host:'127.0.0.1',port:9199,rules:fs.readFileSync('../storage.rules','utf8')}
  });
});
after(async()=>{await env?.cleanup();});

test('speech and image uploads are owner-scoped and enforce media type and size',async()=>{
  const owner=env.authenticatedContext('media-owner').storage();
  const outsider=env.authenticatedContext('media-outsider').storage();
  const audio=ref(owner,`speech/media-owner/audio-one/${'a'.repeat(64)}`);
  await assertSucceeds(uploadBytes(audio,new Uint8Array([1,2,3]),{contentType:'audio/mp4',customMetadata:{sha256:'a'.repeat(64)}}));
  // The same path is create-only: even its owner cannot replace bytes before submission.
  await assertFails(uploadBytes(audio,new Uint8Array([9,9,9]),{contentType:'audio/mp4',customMetadata:{sha256:'b'.repeat(64)}}));
  await assertSucceeds(getMetadata(audio));
  await assertFails(uploadBytes(ref(outsider,`speech/media-owner/audio-two/${'b'.repeat(64)}`),new Uint8Array([1]),{contentType:'audio/mp4'}));
  await assertFails(uploadBytes(ref(owner,`speech/media-owner/wrong-type/${'c'.repeat(64)}`),new Uint8Array([1]),{contentType:'text/plain'}));
  await assertSucceeds(uploadBytes(ref(owner,`images/media-owner/image-one/${'d'.repeat(64)}`),new Uint8Array([4,5]),{contentType:'image/jpeg'}));
});

test('submitted media cannot be overwritten or deleted while consent remains active',async()=>{
  const storage=env.authenticatedContext('immutable-owner').storage();
  const file=ref(storage,`speech/immutable-owner/record-one/${'e'.repeat(64)}`);
  await assertSucceeds(uploadBytes(file,new Uint8Array([1,2,3]),{contentType:'audio/mp4',customMetadata:{sha256:'a'.repeat(64)}}));
  // The owner cannot delete an unsubmitted object during the server verification window.
  await assertFails(deleteObject(file));
  await env.withSecurityRulesDisabled(async context=>{
    await setDoc(doc(context.firestore(),'speech','record-one'),{ownerUid:'immutable-owner',consentGranted:true});
  });
  await assertFails(uploadBytes(file,new Uint8Array([9,9,9]),{contentType:'audio/mp4',customMetadata:{sha256:'b'.repeat(64)}}));
  await assertFails(deleteObject(file));
  await env.withSecurityRulesDisabled(async context=>{
    await updateDoc(doc(context.firestore(),'speech','record-one'),{consentGranted:false});
  });
  await assertSucceeds(deleteObject(file));
});

test('legacy three-segment media remains readable but cannot be newly written',async()=>{
  const legacyPath='speech/legacy-owner/legacy-record';
  await env.withSecurityRulesDisabled(async context=>{
    await uploadBytes(ref(context.storage(),legacyPath),new Uint8Array([7,8,9]),{contentType:'audio/mp4'});
  });
  const owner=env.authenticatedContext('legacy-owner').storage();
  const outsider=env.authenticatedContext('legacy-outsider').storage();
  await assertSucceeds(getMetadata(ref(owner,legacyPath)));
  await assertFails(getMetadata(ref(outsider,legacyPath)));
  await assertFails(uploadBytes(ref(owner,legacyPath),new Uint8Array([1,1,1]),{contentType:'audio/mp4'}));
});

test('researchers read media only for research-ready records; reviewers read consented media under review',async()=>{
  const id='research-gate';
  const path=`speech/gate-owner/${id}/${'f'.repeat(64)}`;
  const record=changes=>env.withSecurityRulesDisabled(async context=>{
    await setDoc(doc(context.firestore(),'speech',id),{ownerUid:'gate-owner',consentGranted:true,status:'SUBMITTED',dataStage:'RAW',...changes});
  });
  await env.withSecurityRulesDisabled(async context=>{
    await uploadBytes(ref(context.storage(),path),new Uint8Array([1,2]),{contentType:'audio/mp4'});
    await setDoc(doc(context.firestore(),'users','gate-researcher'),{role:'RESEARCHER'});
    await setDoc(doc(context.firestore(),'users','gate-validator'),{role:'VALIDATOR'});
  });
  const researcher=ref(env.authenticatedContext('gate-researcher',{role:'RESEARCHER'}).storage(),path);
  const validator=ref(env.authenticatedContext('gate-validator',{role:'VALIDATOR'}).storage(),path);

  await record({});
  await assertFails(getMetadata(researcher));
  await assertSucceeds(getMetadata(validator));

  await record({status:'APPROVED',dataStage:'EXPERT_VERIFIED'});
  await assertFails(getMetadata(researcher));

  await record({status:'APPROVED',dataStage:'RESEARCH_READY'});
  await assertSucceeds(getMetadata(researcher));

  await record({status:'APPROVED',dataStage:'RESEARCH_READY',consentGranted:false});
  await assertFails(getMetadata(researcher));
  await assertFails(getMetadata(validator));
});
