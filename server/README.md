# Local servers

Both servers run on this machine only. They need no Cloudflare or Google account and are never
deployed from here. The debug app reaches them through the emulator's host alias `10.0.2.2`, or `127.0.0.1` on a phone (see below).
Release builds have no cleartext traffic, no local-network permission and no mock URLs.

| Server | Port | Debug BuildConfig |
| --- | --- | --- |
| `catalog-worker` (attestation + signed catalogue) | 8787 | `CATALOG_URL = http://10.0.2.2:8787` |
| `gmail-mock` (Gmail API stand-in) | 8788 | `GMAIL_API_URL = http://10.0.2.2:8788` |

## Android 17 local network access

On API 37 an app can't open connections to private addresses such as `10.0.2.2` unless it holds
`android.permission.ACCESS_LOCAL_NETWORK`. The debug manifest declares it. On an emulator, DevDebug
asks for it at app start in a card at the bottom of the screen (Grant, or Open settings once it is
denied for good). Until it is granted the local requests fail.

Fallback when the card is missed or dismissed:

```sh
adb shell pm grant io.github.raghavsatyadev.cashbackpicker.debug android.permission.ACCESS_LOCAL_NETWORK
```

Without the grant, requests time out (`TcpMetrics err=110`) even though `adb shell curl` works,
because the shell user is exempt.

## Physical phone

A phone can't reach `10.0.2.2`. The debug app detects a non-emulator device and uses `127.0.0.1`
instead (`devserver/DevServerHost.kt`), so forward the two ports over USB first:

```sh
adb -s <serial> reverse tcp:8787 tcp:8787
adb -s <serial> reverse tcp:8788 tcp:8788
```

`adb reverse` is lost on unplug and reboot; run it again. The permission card is emulator-only: a phone
does not show it.

## catalog-worker

```sh
cd server/catalog-worker
npm i
npm run seed:local     # local KV: catalogue bumped to version+1 ("<date>-local"), empty revocations
npm run dev:wrangler   # wrangler dev (workerd/Miniflare) on 127.0.0.1:8787
```

- `.dev.vars` (gitignored) holds the dev Ed25519 private key. Its public key is `catalogDevKey`
  in `androidCMP/build.gradle.kts`. Run `npm run keys` to make a new pair.
- `ATTEST_MODE` sets how strict attestation is. `strict` (the default, and the only mode for a deployed
  Worker) needs a Google root and TEE or StrongBox keys for every signer. `dev` is set by
  `npm run dev:wrangler` for the emulator: it also accepts software keys and a non-Google root for
  debug-only signers.
- The PC debug keystore (SHA-256 `114355…79b687`, from `~/.android/debug.keystore`) is in
  `ALLOW_DEBUG_SIGNERS`. A build signed only with it may use the `.debug` package name.
- `npm run keys` also writes an `ADMIN_TOKEN` line. An older `.dev.vars` needs one added:
  `echo "ADMIN_TOKEN=$(openssl rand -hex 32)" >> .dev.vars`.
- Local KV is stored in `.wrangler/state` (gitignored). To reset it, delete that folder and seed
  again.
- `npm run dev` runs a plain Node stand-in (`dev-server.ts`) on the same port. Use it when
  wrangler isn't installed.

### Split and delta sync

The app reads `/v1/manifest`, then downloads only what moved: `/v1/rules/diff?from=A&to=B` (static
rules delta), else `/v1/rules?v=B` (catalogue without `a2ui`), and `/v1/a2ui?v=R` when the templates
changed. All are Ed25519-signed, carry no user data, and versioned URLs are `immutable`.
`/v1/catalog` stays for older builds.

- **A versioned URL never changes its bytes.** Publish changed content only under a higher `version`.
  Locally, `seed:local` always makes `data/rules.json` version + 1; after editing content without a
  new version, delete `.wrangler/state` so the edge cache doesn't serve the old bundle.
- `manifest.a2uiVersion` is still the A2UI schema version (older builds compare it).
  `a2uiRevision` is the template version: the catalogue's `a2uiVersion` field, else its `version`.
- **Diffs:** keep the file you published last and pass it when seeding:
  `npm run seed:local -- --prev <previous-rules.json>` (repeatable). The diff and its index are
  written to `tmp/rules-diffs/`; unchanged templates keep their revision. `npm run dev` serves them
  too, with `CATALOG_FILE=../../tmp/catalog-local.json`.
- The edge cache uses the Workers Cache API, which does nothing on `*.workers.dev`; it needs a custom
  domain.

The app syncs through `CatalogSyncWorker` on start. Expected results:

- The wrangler log shows `POST /v1/challenge 200`, then `POST /v1/attest 200`, then
  `GET /v1/manifest`, `GET /v1/rules?v=…` and `GET /v1/a2ui?v=…`, all 200.
- Logcat shows `CatalogSync: catalogue sync: UPDATED`.
- The wallet shows "Rates as of <date>-local".

### Rate limiting

Every request, unknown paths and bad tokens included, first passes a per-IP limit: 30 requests per
60 s from the `RATE_LIMITER` binding in `wrangler.toml`. Over the limit, the Worker answers
`429 {"error":"rate"}`. The catalogue routes also limit each attested key, and `/admin/*` has its own
per-IP admin key on top. One app sync makes at most 6 requests, so real users stay far below the limit.
Cloudflare's limiter counts per data centre and is approximate. It stops scripted abuse; volumetric
DDoS is handled by Cloudflare's own always-on protection in front of every Worker. A custom domain
can add a WAF rate-limiting rule as well.

### Tamper check

Run the Worker on 8790 and put the tamper proxy on 8787:

```sh
npx wrangler dev --ip 127.0.0.1 --port 8790
npm run tamper              # changes one rate in the body and keeps the signature
npm run tamper -- --mode sig  # keeps the body and flips the signature's first byte
```

Both modes must log `W CatalogSync: fetch failed: bad-signature`, and the catalogue must stay as
it was.

## Signer allow-list

Attestation accepts an app only when every signer digest of its APK is on the allow-list. Two
sources merge at attest time:

- `RELEASE_SIGNERS` and `ALLOW_DEBUG_SIGNERS` in `wrangler.toml`. Changing them needs a redeploy.
- KV namespace `SIGNERS`, key `signers`, edited at runtime through the admin endpoints. The Worker
  caches it for about 60 s, so a change applies to new attestations within a minute, with no deploy.

Each entry has a role. `release` is the production keystore. `debug` marks a debug keystore, so a
build signed with it may use the `.debug` package name. Neither role skips the Google-root and TEE
checks in `strict` mode.

### Admin endpoints

Every route needs `Authorization: Bearer <ADMIN_TOKEN>`. The token is compared in constant time.
Without `ADMIN_TOKEN` the routes answer 404. They share the per-IP rate limit with the other routes.

| Method | Path | Result |
| --- | --- | --- |
| GET | `/admin/signers` | merged list; `source` is `env` or `kv` |
| PUT | `/admin/signers/{digest}` | add or update; body `{"role": "release" or "debug", "label": "..."}`, role defaults to `release` |
| DELETE | `/admin/signers/{digest}` | remove a KV signer |

Digests can be 64 hex or the keytool colon form. A digest set in `wrangler.toml` answers 409 and
must be changed there and redeployed. Each change is logged as
`admin: added|updated|removed signer <digest>`. The token is never logged.

```sh
B=http://127.0.0.1:8787                               # the Worker URL on a real deploy
TOK=$(grep '^ADMIN_TOKEN=' .dev.vars | cut -d= -f2)   # on a deploy, use the same secret value
curl -s -H "Authorization: Bearer $TOK" $B/admin/signers
curl -s -X PUT -H "Authorization: Bearer $TOK" -H "Content-Type: application/json" \
  -d '{"role":"debug","label":"PC debug keystore"}' \
  $B/admin/signers/114355f515f3d86bd17ff0bc56a36cd6b27e9f1b13e262909eee3eea4379b687
curl -s -X DELETE -H "Authorization: Bearer $TOK" \
  $B/admin/signers/114355f515f3d86bd17ff0bc56a36cd6b27e9f1b13e262909eee3eea4379b687
```

Locally, `wrangler dev` keeps the KV list in `.wrangler/state`. The Node fallback (`npm run dev`)
keeps it in memory only, so it resets on restart.

### Setup checklist for a real deploy

1. Create a free Cloudflare account (https://dash.cloudflare.com/sign-up), then run
   `npx wrangler login` in this folder and allow access in the browser.
2. Create the namespaces with `npx wrangler kv namespace create STORE` and
   `npx wrangler kv namespace create SIGNERS`. Put both ids into `wrangler.toml` in place of the
   `REPLACE_WITH_…` placeholders.
3. Make the production keys with `node scripts/gen-dev-keys.ts --print-only`. It writes nothing to
   disk. Set the secrets from its output: `npx wrangler secret put HMAC_SECRET`,
   `CATALOG_SIGNING_KEY` (the private half; it lives only in the Worker) and `ADMIN_TOKEN` (keep it
   in a password manager). Never reuse the `.dev.vars` key in production.
4. Keep `ATTEST_MODE = "strict"` in `wrangler.toml`. Never set `dev` on a deployed Worker.
5. `ALLOW_DEBUG_SIGNERS` holds the owner's PC debug keystore. Decide before a public release whether
   it stays. Runtime entries can be removed with DELETE. A `wrangler.toml` entry needs an edit and a
   redeploy.
6. Upload the catalogue and an empty revocation list:
   `npx wrangler kv key put catalog --binding STORE --remote --path ../../composeApp/src/commonMain/composeResources/files/rules.json`
   and `npx wrangler kv key put revocations '{"entries":{}}' --binding STORE --remote`.
   For a later version with a diff, run `npm run seed:local -- --prev <published.json>` without
   `--bump`, then upload `tmp/catalog-local.json` as `catalog`, `tmp/rules-diffs/<from>-<to>.json` as
   `rules_diff:<from>:<to>`, and `tmp/rules-diffs/index-<to>.json` as `rules_diff_index:<to>` (same
   `kv key put … --remote --path` form). Upload the diff keys before `catalog`.
7. Run `npx wrangler deploy` and note the `https://….workers.dev` URL.
8. In the untracked `secret.properties` at the repo root, add `catalogUrl=<that URL>` and
   `catalogPublicKey=<the public key from step 3>`. ProdRelease reads both
   (`androidCMP/build.gradle.kts`). Rebuild with `./gradlew :androidCMP:assembleProdRelease`.

### Setup checklist for real Gmail

1. In https://console.cloud.google.com create a project and enable the **Gmail API**.
2. OAuth consent screen: External, scope `https://www.googleapis.com/auth/gmail.readonly`, status
   **Testing**, and add your own address under Test users. `gmail.readonly` is a restricted scope:
   publishing to everyone needs Google verification and a security assessment. In Testing, sign-in
   lasts about 7 days.
3. Credentials → OAuth client ID → **Android**: package `io.github.raghavsatyadev.cashbackpicker`
   with the release certificate SHA-1. Add a second client for `…cashbackpicker.debug` with the debug
   keystore SHA-1 if debug builds need it.
4. Put the two client ids in `secret.properties` as `gmailOAuthClientIdDebug` and
   `gmailOAuthClientIdRelease`. With an id, that build signs in with Google (`gmail.readonly`, through
   Play services) and calls `gmail.googleapis.com`; the id is exposed as `BuildConfig.GMAIL_OAUTH_CLIENT_ID`
   (Google matches the app by package + SHA-1, so the id is not sent). Enable the Gmail API on the
   Cloud project. A blank release id leaves the Gmail row "not set up". DevDebug without a debug id,
   or with `-PgmailMock=true`, uses the gmail-mock below instead.

## gmail-mock

```sh
cd server/gmail-mock
node server.ts        # 127.0.0.1:8788, PORT=… to change
```

The mock serves:

- `POST /token`, which returns a fake OAuth access token.
- `GET /gmail/v1/users/me/messages?q=after:<sec>` (`users.messages.list`).
- `GET /gmail/v1/users/me/messages/{id}` (`users.messages.get`, text/plain payload).

Both Gmail calls answer 401 without the Bearer token. The seven sample mails are in `samples.ts`:

- four bank card alerts (HDFC UPI, Axis, ICICI refund, SBI Card)
- an OTP mail
- a newsletter
- one alert 90 days old, which falls outside the first-sync window

Every card number and merchant in them is made up.

In the debug app, open Settings, go to Auto-tracking and turn on **Gmail (local test server)** (a Dev build with no debug OAuth client id, or built with `-PgmailMock=true`). The
app then:

1. gets the token and lists mail from the last 45 days, or since the last sync;
2. reads each message;
3. passes the subject and first paragraph to the on-device parser. Bank footers mention OTP,
   statement and cashback, which would make the parser drop the mail.

Only the parsed fields are kept: amount, last four digits, bank, merchant or VPA, and time. The
mail itself is never stored or logged (D4).

Email senders don't match SMS sender codes, so alerts are matched to a bank from the text. The
lower confidence sends them to **Review** rather than straight to the log. With the Tata Neu
Infinity HDFC RuPay card in the wallet, the HDFC sample shows up as a ₹1,249 Review item that
suggests that card. The Axis alert is ignored unless an Axis card is in the wallet. Refunds, OTPs
and newsletters never become payments.

The real Gmail opt-in will use Google sign-in with `gmail.readonly` once the OAuth client exists
(D8). Release builds leave `GMAIL_API_URL` blank, so their Settings row still reads "not set up".
