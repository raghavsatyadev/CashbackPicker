// Local stand-in for the two Gmail API calls the debug app makes, plus a fake OAuth token.
// No Google account, no network: everything is served from samples.ts on 127.0.0.1:8788
// (the emulator reaches it as 10.0.2.2:8788). Debug builds only; release has no mock URL.
//
// POST /token                                   -> {access_token, expires_in, token_type, scope}
// GET  /gmail/v1/users/me/messages?q=after:SEC  -> {messages:[{id,threadId}], resultSizeEstimate}
// GET  /gmail/v1/users/me/messages/{id}         -> Gmail Message (payload.headers, text/plain body)
// Both Gmail calls need "Authorization: Bearer <access_token>", else 401 like the real API.
// Usage: node server.ts   (PORT to change the port)

import { createServer, type ServerResponse } from "node:http";
import { samples } from "./samples.ts";

const PORT = Number(process.env.PORT ?? 8788);
const TOKEN = "mock-access-token-gmail-readonly";
const b64url = (s: string) => Buffer.from(s, "utf8").toString("base64url");

const json = (res: ServerResponse, status: number, body: unknown) => {
  res.writeHead(status, { "Content-Type": "application/json; charset=utf-8", "Cache-Control": "no-store" });
  res.end(JSON.stringify(body));
};

const messages = () => {
  const now = Date.now();
  return samples.map((m, i) => ({ ...m, id: `mock${(i + 1).toString().padStart(4, "0")}`, at: now - m.hoursAgo * 3600_000 }));
};

createServer((req, res) => {
  const url = new URL(req.url ?? "/", "http://127.0.0.1");
  const log = (status: number) => console.log(req.method, url.pathname + url.search, status);
  if (req.method === "POST" && url.pathname === "/token") {
    req.resume();
    log(200);
    return json(res, 200, { access_token: TOKEN, expires_in: 3599, token_type: "Bearer", scope: "https://www.googleapis.com/auth/gmail.readonly" });
  }
  const prefix = "/gmail/v1/users/me/messages";
  if (req.method !== "GET" || !url.pathname.startsWith(prefix)) {
    log(404);
    return json(res, 404, { error: { code: 404, message: "Not Found" } });
  }
  if (req.headers.authorization !== `Bearer ${TOKEN}`) {
    log(401);
    return json(res, 401, { error: { code: 401, message: "Request had invalid authentication credentials.", status: "UNAUTHENTICATED" } });
  }
  const all = messages();
  const id = url.pathname.slice(prefix.length + 1);
  if (!id) {
    const after = Number(/after:(\d+)/.exec(url.searchParams.get("q") ?? "")?.[1] ?? 0) * 1000;
    const max = Number(url.searchParams.get("maxResults") ?? 100);
    const hits = all.filter((m) => m.at > after).sort((a, b) => b.at - a.at).slice(0, max);
    log(200);
    return json(res, 200, { messages: hits.map((m) => ({ id: m.id, threadId: m.id })), resultSizeEstimate: hits.length });
  }
  const m = all.find((x) => x.id === id);
  if (!m) {
    log(404);
    return json(res, 404, { error: { code: 404, message: "Requested entity was not found." } });
  }
  log(200);
  json(res, 200, {
    id: m.id,
    threadId: m.id,
    labelIds: ["INBOX", "CATEGORY_UPDATES"],
    snippet: m.body.replace(/\s+/g, " ").slice(0, 160),
    internalDate: String(m.at),
    payload: {
      mimeType: "text/plain",
      headers: [
        { name: "From", value: m.from },
        { name: "Subject", value: m.subject },
        { name: "Date", value: new Date(m.at).toUTCString() },
        ...(m.authResults ? [{ name: "Authentication-Results", value: m.authResults }] : []),
      ],
      body: { size: Buffer.byteLength(m.body), data: b64url(m.body) },
    },
  });
}).listen(PORT, "127.0.0.1", () => console.log(`gmail mock on http://127.0.0.1:${PORT} (${samples.length} messages)`));
