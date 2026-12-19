import { createHash } from "node:crypto";

/** Hashes a Storage read stream incrementally without buffering the full media file. */
export async function fingerprintMediaStream(stream: AsyncIterable<Uint8Array>): Promise<{ sizeBytes: number; sha256: string }> {
  const digest = createHash("sha256");
  let sizeBytes = 0;
  for await (const chunk of stream) {
    digest.update(chunk);
    sizeBytes += chunk.byteLength;
  }
  return { sizeBytes, sha256: digest.digest("hex") };
}
