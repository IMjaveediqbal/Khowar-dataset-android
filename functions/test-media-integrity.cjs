const test = require('node:test');
const assert = require('node:assert/strict');
const { Readable } = require('node:stream');
const { hashReadableStream } = require('./lib/mediaIntegrity');

test('hashes chunked streams using the exact bytes and total size', async () => {
  const stream = Readable.from([Buffer.from('a'), Buffer.from('b'), Buffer.from('c')]);
  const result = await hashReadableStream(stream);
  assert.equal(result.sha256, 'ba7816bf8f01cfea414140de5dae2223b00361a396177a9cb410ff61f20015ad');
  assert.equal(result.sizeBytes, 3);
});

test('hashes an empty stream deterministically', async () => {
  const result = await hashReadableStream(Readable.from([]));
  assert.equal(result.sha256, 'e3b0c44298fc1c149afbf4c8996fb92427ae41e4649b934ca495991b7852b855');
  assert.equal(result.sizeBytes, 0);
});
