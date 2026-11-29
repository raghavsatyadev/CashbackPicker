// Man-in-the-middle for the local signature check: listens where the debug app looks
// (127.0.0.1:8787) and forwards to the real dev Worker on UPSTREAM (default 127.0.0.1:8790).
// Challenge and attest pass through untouched; a 200 /v1/catalog response is altered:
//   --mode body (default): one rate in the body changes, the signature header is kept.
//   --mode sig: the body is kept, the signature's first byte is flipped.
// The app must log "fetch failed: bad-signature" and keep its current catalogue.
// Usage: npx wrangler dev --ip 127.0.0.1 --port 8790   then   node scripts/tamper-proxy.ts [--mode sig]

import { createServer } from "node:http";

const upstream = process.env.UPSTREAM ?? "http://127.0.0.1:8790";
const mode = process.argv.includes("sig") ? "sig" : "body";

createServer(async (req, res) => {
  const chunks: Buffer[] = [];
  for await (const c of req) chunks.push(c as Buffer);
  const headers = { ...(req.headers as Record<string, string>) };
  delete headers.host;
  const r = await fetch(upstream + req.url, {
    method: req.method,
    headers,
    body: req.method === "GET" || req.method === "HEAD" ? undefined : Buffer.concat(chunks),
  });
  let body = Buffer.from(await r.arrayBuffer());
  const out = Object.fromEntries(r.headers);
  delete out["content-length"];
  delete out["content-encoding"];
  if (req.url?.startsWith("/v1/catalog") && r.status === 200) {
    if (mode === "body") {
      body = Buffer.from(body.toString("utf8").replace(/"ratePercent": ?1\.5/, '"ratePercent": 9.5'));
    } else {
      const sig = Buffer.from(out["x-catalog-signature"], "base64");
      sig[0] ^= 0xff;
      out["x-catalog-signature"] = sig.toString("base64");
    }
    console.log(`tampered /v1/catalog (${mode})`);
  }
  console.log(req.method, req.url, r.status);
  res.writeHead(r.status, out);
  res.end(body);
}).listen(8787, "127.0.0.1", () => console.log(`tamper proxy (${mode}) 127.0.0.1:8787 -> ${upstream}`));
