// Google's attestation revocation list: {entries: {<lowercase hex serial>: {status, reason}}}.

export const REVOCATION_URL = "https://android.googleapis.com/attestation/status";

export function parseRevocations(json: string): Set<string> {
  const doc = JSON.parse(json) as { entries?: Record<string, unknown> };
  if (!doc.entries || typeof doc.entries !== "object") throw new Error("no entries");
  // Normalise: lowercase, no leading zeros (matches intHex()).
  return new Set(Object.keys(doc.entries).map((s) => s.toLowerCase().replace(/^0+(?=.)/, "")));
}

export async function fetchRevocations(fetcher: typeof fetch = fetch): Promise<string> {
  const res = await fetcher(REVOCATION_URL, { headers: { "Cache-Control": "no-cache" } });
  if (!res.ok) throw new Error("revocation fetch " + res.status);
  const text = await res.text();
  parseRevocations(text); // throw before storing garbage
  return text;
}
