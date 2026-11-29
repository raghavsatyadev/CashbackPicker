// HMAC-SHA256 with a domain label, so a challenge MAC can never pass as a token MAC.

import { utf8 } from "./b64.ts";
import { equalBytes } from "./der.ts";

const keys = new Map<string, Promise<CryptoKey>>();

function key(secret: string): Promise<CryptoKey> {
  let k = keys.get(secret);
  if (!k) {
    k = crypto.subtle.importKey("raw", utf8.encode(secret), { name: "HMAC", hash: "SHA-256" }, false, ["sign"]);
    keys.set(secret, k);
  }
  return k;
}

export async function mac(secret: string, domain: string, data: Uint8Array): Promise<Uint8Array> {
  const label = utf8.encode(domain + "\0");
  const msg = new Uint8Array(label.length + data.length);
  msg.set(label);
  msg.set(data, label.length);
  return new Uint8Array(await crypto.subtle.sign("HMAC", await key(secret), msg));
}

export async function macOk(secret: string, domain: string, data: Uint8Array, tag: Uint8Array): Promise<boolean> {
  const full = await mac(secret, domain, data);
  return tag.length > 0 && equalBytes(full.subarray(0, tag.length), tag);
}

export async function sha256(data: Uint8Array): Promise<Uint8Array> {
  return new Uint8Array(await crypto.subtle.digest("SHA-256", data));
}
