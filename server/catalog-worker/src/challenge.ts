// Stateless attestation challenge: 8-byte big-endian ms timestamp + 16 random bytes + 16-byte
// truncated HMAC. The app puts the decoded bytes into setAttestationChallenge; /v1/attest reads
// them back out of the leaf certificate. A challenge can be replayed within its 5-minute life
// (no server state); the token it earns is bound to the attested key, so replay gains nothing.

import { b64urlDecode, b64urlEncode } from "./b64.ts";
import { mac, macOk } from "./hmac.ts";

export const CHALLENGE_TTL_MS = 5 * 60 * 1000;
const PAYLOAD = 24;
const TAG = 16;
export const CHALLENGE_BYTES = PAYLOAD + TAG;

export async function issueChallenge(secret: string, now: number): Promise<string> {
  const payload = new Uint8Array(PAYLOAD);
  new DataView(payload.buffer).setBigUint64(0, BigInt(now));
  crypto.getRandomValues(payload.subarray(8));
  const tag = (await mac(secret, "chal", payload)).subarray(0, TAG);
  const out = new Uint8Array(CHALLENGE_BYTES);
  out.set(payload);
  out.set(tag, PAYLOAD);
  return b64urlEncode(out);
}

export type ChallengeCheck = "ok" | "bad" | "expired";

export async function checkChallenge(secret: string, bytes: Uint8Array, now: number): Promise<ChallengeCheck> {
  if (bytes.length !== CHALLENGE_BYTES) return "bad";
  const payload = bytes.subarray(0, PAYLOAD);
  if (!(await macOk(secret, "chal", payload, bytes.subarray(PAYLOAD)))) return "bad";
  const issued = Number(new DataView(payload.buffer, payload.byteOffset, 8).getBigUint64(0));
  if (issued > now + 30_000 || now - issued > CHALLENGE_TTL_MS) return "expired";
  return "ok";
}

export function decodeChallenge(s: string): Uint8Array {
  return b64urlDecode(s);
}
