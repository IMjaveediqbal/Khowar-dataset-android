const test = require('node:test');
const assert = require('node:assert/strict');
const {canChangeRole,contributors,canAdvance,canViewRecord,reportCategories,validatePayload,validateMediaIntegrity,validateProfile}=require('./lib/policy');
test('administrators can appoint admins but never assign or modify super admins',()=>{
 assert.equal(canChangeRole('ADMIN','SUPER_ADMIN','CONTRIBUTOR'),false);
 assert.equal(canChangeRole('ADMIN','CONTRIBUTOR','ADMIN'),false);
 assert.equal(canChangeRole('ADMIN','ADMIN','CONTRIBUTOR'),false);
 assert.equal(canChangeRole('ADMIN','CONTRIBUTOR','EXPERT'),true);
 assert.equal(canChangeRole('ADMIN','CONTRIBUTOR','SUPER_ADMIN'),false);
 assert.equal(canChangeRole('SUPER_ADMIN','CONTRIBUTOR','ADMIN'),true);
 assert.equal(canChangeRole('SUPER_ADMIN','CONTRIBUTOR','SUPER_ADMIN'),false);
 assert.equal(canChangeRole('CONTRIBUTOR','CONTRIBUTOR','ADMIN'),false);
});
test('all roles in the permission matrix may contribute',()=>{
 for(const role of ['CONTRIBUTOR','VALIDATOR','EXPERT','RESEARCHER','MODERATOR','ADMIN','SUPER_ADMIN']) assert.equal(contributors.includes(role),true);
 for(const role of ['VISITOR','DATA_STEWARD','AUDITOR']) assert.equal(contributors.includes(role),false);
});
test('expert verification and research readiness have separate authorities',()=>{
 assert.equal(canAdvance('DATA_STEWARD','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),false);
 assert.equal(canAdvance('DATA_STEWARD','EXPERT_VERIFIED','RESEARCH_READY'),true);
 assert.equal(canAdvance('RESEARCHER','EXPERT_VERIFIED','RESEARCH_READY'),false);
});
test('expert verification requires expert authority and consecutive stage',()=>{
 assert.equal(canAdvance('VALIDATOR','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),false);
 assert.equal(canAdvance('EXPERT','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),true);
 assert.equal(canAdvance('EXPERT','RAW','RESEARCH_READY'),false);
 assert.equal(canAdvance('EXPERT','RESEARCH_READY','RELEASED'),false);
 assert.equal(canAdvance('ADMIN','RESEARCH_READY','RELEASED'),true);
});
test('submission validation rejects missing source text and invalid durations',()=>{
 const base={khowarWord:'کھوار',englishMeaning:'',urduMeaning:'کھوار',dialectId:'Central',regionId:'Chitral',licenseId:'CC-BY-SA-4.0'};
 assert.equal(validatePayload('lexicon',base),null);
 assert.ok(validatePayload('lexicon',{...base,khowarWord:''}));
 for(const durationSeconds of [NaN,Infinity,0,-1,3601])assert.ok(validatePayload('speech',{...base,transcriptKhowar:'کھوار',mediaPath:'speech/user/recording',durationSeconds}));
 assert.equal(validatePayload('speech',{...base,transcriptKhowar:'کھوار',mediaPath:'speech/user/recording',durationSeconds:15}),null);
});

test('media integrity requires matching positive size and SHA-256 metadata',()=>{
 const hash='a'.repeat(64);
 assert.equal(validateMediaIntegrity(128,hash,'128',hash),null);
 assert.equal(validateMediaIntegrity(128,hash,'127',hash),'Media size mismatch');
 assert.equal(validateMediaIntegrity(128,hash,'128','b'.repeat(64)),'Media checksum mismatch');
 assert.equal(validateMediaIntegrity(0,hash,'0',hash),'Invalid media size');
 assert.equal(validateMediaIntegrity(128,'bad','128','bad'),'Invalid media checksum');
});

test('record content is visible to reviewers, the owner, and everyone once approved',()=>{
 const pending={status:'SUBMITTED',ownerUid:'owner'};
 assert.equal(canViewRecord('CONTRIBUTOR','someone-else',pending),false);
 assert.equal(canViewRecord('RESEARCHER','someone-else',pending),false);
 assert.equal(canViewRecord('MODERATOR','someone-else',pending),false);
 assert.equal(canViewRecord('CONTRIBUTOR','owner',pending),true);
 assert.equal(canViewRecord('VALIDATOR','someone-else',pending),true);
 assert.equal(canViewRecord('CONTRIBUTOR','someone-else',{...pending,status:'APPROVED'}),true);
});
test('profiles are trimmed and checked by one shared rule',()=>{
 const ok=validateProfile({displayName:'  Amina  ',username:' amina_k ',region:' Chitral ',bio:' Teacher '},true);
 assert.deepEqual(ok,{fields:{displayName:'Amina',username:'amina_k',region:'Chitral',bio:'Teacher'}});
 assert.match(validateProfile({displayName:'A',region:'Chitral'},false).error,/Display name/);
 assert.match(validateProfile({displayName:'Amina',region:'   '},false).error,/Region/);
 assert.match(validateProfile({displayName:'Amina',region:'x'.repeat(101)},false).error,/Region/);
 assert.match(validateProfile({displayName:'Amina',region:'Chitral',bio:'x'.repeat(301)},false).error,/About you/);
});
test('sign-up may omit the username, but a given username follows the profile-screen rule',()=>{
 assert.equal(validateProfile({displayName:'Amina',region:'Chitral'},false).fields.username,'');
 assert.match(validateProfile({displayName:'Amina',region:'Chitral'},true).error,/Username/);
 assert.match(validateProfile({displayName:'Amina',username:'not valid!',region:'Chitral'},false).error,/Username/);
 assert.match(validateProfile({displayName:'Amina',username:'x'.repeat(33),region:'Chitral'},false).error,/Username/);
});

test('the server accepts exactly the report categories the Android dialog offers',()=>{
 const screen=require('node:fs').readFileSync('../app/src/main/java/com/example/ui/screens/ExploreScreen.kt','utf8');
 const dialog=screen.slice(screen.indexOf('val categories = listOf('));
 const offered=[...dialog.slice(0,dialog.indexOf(')')).matchAll(/"([A-Z_]+)"/g)].map(m=>m[1]);
 assert.deepEqual([...reportCategories].sort(),offered.sort());
});
