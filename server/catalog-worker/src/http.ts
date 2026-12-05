// Shared JSON response helper for the Worker routes and the admin endpoints.

export const JSON_HEADERS = { "Content-Type": "application/json", "Cache-Control": "no-store" };

export function json(status: number, body: unknown, extra: Record<string, string> = {}): Response {
  return new Response(JSON.stringify(body), { status, headers: { ...JSON_HEADERS, ...extra } });
}
