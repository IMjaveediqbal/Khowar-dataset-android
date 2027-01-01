const test = require('node:test');
const assert = require('node:assert/strict');
const { fingerprintMediaStream } = require('./lib/mediaIntegrity');

test('streams media chunks and computes the actual byte count and SHA-256', async () => {
  async function* chunks() {
    yield Buffer.from('a');
    yield Buffer.from('bc');
  }
  assert.deepEqual(await fingerprintMediaStream(chunks()), {
    sizeBytes: 3,
    sha256: 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad'
  });
});

test('empty media streams still produce a deterministic fingerprint', async () => {
  async function* chunks() {}
  assert.deepEqual(await fingerprintMediaStream(chunks()), {
    sizeBytes: 0,
    sha256: 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855'
  });
});
