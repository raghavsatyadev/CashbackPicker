// Request-body guards. Content-Length can be absent (chunked) or lie, so the cap is enforced on
// the bytes actually read, and reading stops as soon as it is passed.

export const MAX_BODY_BYTES = 64 * 1024;

export class BodyTooLarge extends Error {}

/** True for `application/json`, with or without parameters such as `; charset=utf-8`. */
export function isJson(req: Request): boolean {
  const type = (req.headers.get("content-type") ?? "").split(";")[0].trim().toLowerCase();
  return type === "application/json";
}

/** Reads the body as UTF-8, throwing [BodyTooLarge] once more than [max] bytes arrive. */
export async function readCapped(req: Request, max = MAX_BODY_BYTES): Promise<string> {
  const declared = Number(req.headers.get("content-length") ?? "0");
  if (Number.isFinite(declared) && declared > max) throw new BodyTooLarge();
  if (!req.body) return "";
  const reader = req.body.getReader();
  const parts: Uint8Array[] = [];
  let total = 0;
  for (;;) {
    const { done, value } = await reader.read();
    if (done) break;
    total += value.byteLength;
    if (total > max) {
      await reader.cancel().catch(() => {});
      throw new BodyTooLarge();
    }
    parts.push(value);
  }
  const bytes = new Uint8Array(total);
  let at = 0;
  for (const p of parts) {
    bytes.set(p, at);
    at += p.byteLength;
  }
  return new TextDecoder("utf-8", { fatal: true }).decode(bytes);
}
