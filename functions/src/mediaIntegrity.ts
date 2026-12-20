import { createHash } from "node:crypto";

/** Hashes a Storage read stream without buffering the complete audio file in memory. */
export async function hashReadableStream(
  stream: AsyncIterable<Uint8Array>
): Promise<{ sha256: string; sizeBytes: number }> {
  const hash = createHash("sha256");
  let sizeBytes = 0;
  for await (const chunk of stream) {
    sizeBytes += chunk.byteLength;
    hash.update(chunk);
  }
  return { sha256: hash.digest("hex"), sizeBytes };
}
