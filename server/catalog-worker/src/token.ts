// Access token: b64url(JSON {p: package, k: b64url sha256(leaf SPKI), exp}) "." b64url(HMAC "tok").

import { b64urlDecode, b64urlEncode, utf8 } from "./b64.ts";
import { mac, macOk } from "./hmac.ts";

export const TOKEN_TTL_MS = 7 * 24 * 60 * 60 * 1000;

export interface TokenClaims {
  p: string;
  k: string;
  exp: number;
}

export async function issueToken(secret: string, claims: TokenClaims): Promise<string> {
  const body = utf8.encode(JSON.stringify(claims));
  return b64urlEncode(body) + "." + b64urlEncode(await mac(secret, "tok", body));
}

export async function readToken(secret: string, token: string, now: number): Promise<TokenClaims | null> {
  const dot = token.indexOf(".");
  if (dot <= 0) return null;
  try {
    const body = b64urlDecode(token.slice(0, dot));
    const tag = b64urlDecode(token.slice(dot + 1));
    if (tag.length !== 32 || !(await macOk(secret, "tok", body, tag))) return null;
    const c = JSON.parse(new TextDecoder().decode(body)) as TokenClaims;
    if (typeof c.p !== "string" || typeof c.k !== "string" || typeof c.exp !== "number") return null;
    return c.exp > now ? c : null;
  } catch {
    return null;
  }
}
