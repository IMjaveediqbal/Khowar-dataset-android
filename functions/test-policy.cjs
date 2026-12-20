const test = require('node:test');
const assert = require('node:assert/strict');
const {canChangeRole,canAdvance,validatePayload,resolveTrustedRole,reviewers,researchers}=require('./lib/policy');
test('administrators cannot demote superior or peer accounts',()=>{
 assert.equal(canChangeRole('ADMIN','SUPER_ADMIN','CONTRIBUTOR'),false);
 assert.equal(canChangeRole('ADMIN','ADMIN','CONTRIBUTOR'),false);
 assert.equal(canChangeRole('ADMIN','CONTRIBUTOR','EXPERT'),true);
 assert.equal(canChangeRole('CONTRIBUTOR','CONTRIBUTOR','ADMIN'),false);
 assert.equal(canChangeRole('SUPER_ADMIN','CONTRIBUTOR','ADMIN'),true);
 assert.equal(canChangeRole('SUPER_ADMIN','CONTRIBUTOR','SUPER_ADMIN'),false);
 assert.equal(canChangeRole('SUPER_ADMIN','SUPER_ADMIN','CONTRIBUTOR'),false);
});
test('expert verification requires expert authority and consecutive stage',()=>{
 assert.equal(canAdvance('VALIDATOR','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),false);
 assert.equal(canAdvance('EXPERT','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),true);
 assert.equal(canAdvance('EXPERT','RAW','RESEARCH_READY'),false);
 assert.equal(canAdvance('EXPERT','RESEARCH_READY','RELEASED'),false);
 assert.equal(canAdvance('ADMIN','RESEARCH_READY','RELEASED'),true);
});
test('submission validation rejects missing translation and invalid durations',()=>{
 const base={khowarWord:'کھوار',englishMeaning:'',urduMeaning:'کھوار',dialectId:'Central',regionId:'Chitral',licenseId:'CC-BY-SA-4.0'};
 assert.equal(validatePayload('lexicon',base),null);
 assert.ok(validatePayload('lexicon',{...base,urduMeaning:''}));
 for(const durationSeconds of [NaN,Infinity,0,-1,3601])assert.ok(validatePayload('speech',{...base,transcriptKhowar:'کھوار',durationSeconds}));
 assert.equal(validatePayload('speech',{...base,transcriptKhowar:'کھوار',durationSeconds:15}),null);
});

test('trusted role resolution prefers valid custom claims and falls back safely',()=>{
 assert.equal(resolveTrustedRole('VALIDATOR','CONTRIBUTOR'),'VALIDATOR');
 assert.equal(resolveTrustedRole(undefined,'EXPERT'),'EXPERT');
 assert.equal(resolveTrustedRole('UNKNOWN','RESEARCHER'),'RESEARCHER');
 assert.equal(resolveTrustedRole('UNKNOWN','UNKNOWN'),'CONTRIBUTOR');
 assert.equal(resolveTrustedRole(null,null),'CONTRIBUTOR');
});

test('review and research permissions match the canonical matrix',()=>{
 assert.deepEqual(reviewers,['VALIDATOR','EXPERT','ADMIN','SUPER_ADMIN']);
 assert.deepEqual(researchers,['RESEARCHER','ADMIN','SUPER_ADMIN']);
 assert.equal(canAdvance('DATA_STEWARD','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),false);
 assert.equal(canAdvance('EXPERT','COMMUNITY_VERIFIED','EXPERT_VERIFIED'),true);
});
