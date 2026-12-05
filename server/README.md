# Local servers

Both servers run on this machine only. They need no Cloudflare or Google account and are never
deployed from here. The debug app reaches them through the emulator's host alias `10.0.2.2`.
Release builds have no cleartext traffic, no local-network permission and no mock URLs.

| Server | Port | Debug BuildConfig |
| --- | --- | --- |
| `catalog-worker` (attestation + signed catalogue) | 8787 | `CATALOG_URL = http://10.0.2.2:8787` |
| `gmail-mock` (Gmail API stand-in) | 8788 | `GMAIL_API_URL = http://10.0.2.2:8788` |

## Android 17 local network access

On API 37 an app can't open connections to private addresses such as `10.0.2.2` unless it holds
`android.permission.ACCESS_LOCAL_NETWORK`. The debug manifest declares it. After every install or
`pm clear`, grant it:

```sh
adb shell pm grant io.github.raghavsatyadev.cashbackpicker.debug android.permission.ACCESS_LOCAL_NETWORK
```

Without the grant, requests time out (`TcpMetrics err=110`) even though `adb shell curl` works,
because the shell user is exempt.

## catalog-worker

```sh
cd server/catalog-worker
npm i
npm run seed:local     # local KV: catalogue bumped to version+1 ("<date>-local"), empty revocations
npm run dev:wrangler   # wrangler dev (workerd/Miniflare) on 127.0.0.1:8787
```

- `.dev.vars` (gitignored) holds the dev Ed25519 private key. Its public key is `catalogDevKey`
  in `androidCMP/build.gradle.kts`. Run `npm run keys` to make a new pair.
- `ALLOW_DEBUG_SIGNERS` in `wrangler.toml` is the debug keystore's SHA-256. Attestation accepts
  software-backed keys and the `.debug` package only when every signer is on that list.
- Local KV is stored in `.wrangler/state` (gitignored). To reset it, delete that folder and seed
  again.
- `npm run dev` runs a plain Node stand-in (`dev-server.ts`) on the same port. Use it when
  wrangler isn't installed.

The app syncs through `CatalogSyncWorker` on start. Expected results:

- The wrangler log shows `POST /v1/challenge 200`, then `POST /v1/attest 200`, then
  `GET /v1/catalog?since=2 200`.
- Logcat shows `CatalogSync: catalogue sync: UPDATED`.
- The wallet shows "Rates as of <date>-local".

### Tamper check

Run the Worker on 8790 and put the tamper proxy on 8787:

```sh
npx wrangler dev --ip 127.0.0.1 --port 8790
npm run tamper              # changes one rate in the body and keeps the signature
npm run tamper -- --mode sig  # keeps the body and flips the signature's first byte
```

Both modes must log `W CatalogSync: fetch failed: bad-signature`, and the catalogue must stay as
it was.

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

In the debug app, open Settings, go to Auto-tracking and turn on **Gmail (local test server)**. The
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
