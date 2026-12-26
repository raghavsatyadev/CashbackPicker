# CashbackPicker: Google Play listing (first submission)

App id `io.github.raghavsatyadev.cashbackpicker`, default language English (United States); add
English (India) and Hindi (the app ships Hindi strings) once the English copy is final.
Paste each block into the matching Play Console field. Drafted 2026-12-06, modelled on JobFinder's
`docs/store/play/listing.md`. Nothing here has been entered in Play Console yet.

v1 scope (see `policy-notes.md`): the Play build has **no SMS permissions** and **no Gmail**.
Automatic tracking on Play v1 comes from payment notifications only. Do not mention SMS or Gmail in
any field below until a later release adds them back with approved declarations.

## Files

- App icon (512 × 512 PNG): `icon-512.png` (to make, from the launcher icon).
- Feature graphic (1024 × 500): `feature-graphic-1024x500.png` (to make; Charcoal Dust palette,
  no teal, no bank or UPI app logos).
- Phone screenshots (2–8, 9:16): `screenshots/`, plan below. Existing raw captures in
  `docs/screenshots/` (home, card detail, history, insights) are a start but must be retaken on the
  Play build with fake cards and fake payments only.

### Screenshot plan (1080 × 2400 portrait, Prod release build, fake data)

1. `01-ranked.png`: recommendation sheet after a scan, every card and app ranked by rupee return.
   Caption: "Every way to pay, ranked by what you get back".
2. `02-scan.png`: scan / paste / share-a-QR entry on Home. Caption: "Scan a QR, paste or share a
   UPI link".
3. `03-caps.png`: card detail with the monthly cap bar and cycle. Caption: "Knows your caps,
   cycles and exclusions".
4. `04-handoff.png`: the "We never touch your money" handoff step. Caption: "You pay in your own
   UPI app".
5. `05-insights.png`: Insights / What-if. Caption: "See what another card would have earned".
6. `06-widget.png`: home-screen widget + Quick Settings tile. Caption: "One tap from anywhere".

Use made-up merchant names and VPAs (`shop@fakebank`), no real people, no real card numbers. Bank
names may appear only as card names in the in-app catalogue, never as logos in the captions or
feature graphic.

## App name (≤ 30)

CashbackPicker

## Short description (≤ 80)

Scan a UPI QR and see which card or UPI app gives you the most cashback.

(72 characters.)

## Full description (≤ 4000)

CashbackPicker tells you which of your credit cards and UPI apps to pay with, before you pay. Scan a merchant's UPI QR, paste a payment link or share one from another app, and CashbackPicker ranks every way you can pay by how many rupees you get back.

It never takes your money. When you pick an option, CashbackPicker opens your own UPI app and shows which card to choose. You scan the same code there and pay as usual. A payment link you paste is passed to the app, which may refuse it.

EVERY WAY TO PAY, RANKED
CashbackPicker reads the merchant category from the UPI QR and checks it against the reward rules of the cards in your wallet: cashback rates, monthly and statement caps, minimum spends, excluded categories such as fuel, rent, utilities and wallet loads, and spend milestones. You see the best option first and why it wins.

KNOWS YOUR CAPS
Each card's spend is counted against its own cap and statement cycle, so CashbackPicker stops recommending a card once its cashback for the month runs out.

AUTOMATIC TRACKING, ON YOUR PHONE ONLY (OPTIONAL)
Turn on notification access and CashbackPicker logs card payments from the payment notifications of your UPI and bank apps, so your cap totals stay right even when you pay without it. Only payment notifications are read, they are processed on your phone, and nothing is sent anywhere. Tracking is off until you turn it on, and you can log or edit payments by hand.

SEE WHAT YOU COULD EARN
Insights show where your cashback came from each month. The What-if view shows how much more another card would have earned on your real payments. Export your payment log to a CSV file whenever you like.

FAST TO REACH
Scan from the Quick Settings tile, the home-screen widget, the app icon's long-press shortcuts, or share a QR photo or payment link straight to CashbackPicker.

YOUR OWN CARDS
The card catalogue covers popular RuPay credit cards that work on UPI and is updated regularly. Card missing? Add it yourself with its rate, cap and exclusions.

PRIVATE BY DESIGN
No account and no sign-up. Your cards, payments and settings stay on your phone. The app downloads only the signed card catalogue (reward rates and caps). The camera is on only while you scan a QR, and its pictures are never saved or sent.

CashbackPicker recommends; it does not guarantee cashback. Card issuers set and change their own reward terms, so always check your card's terms. CashbackPicker is not affiliated with any bank, card network or UPI app.

## Category and contact

- App category: **Finance**. Tags: Personal finance, Payments (pick the closest offered).
- Email: the developer email (required by Play; shown publicly on the listing).
- Website: https://github.com/raghavsatyadev/CashbackPicker
- Privacy policy: https://raghavsatyadev.github.io/projects/cashbackpicker/privacy/ (to publish from
  `privacy-policy.md`; the page lives in the `raghavsatyadev.github.io` repo).

## Countries

India only (the app works only with Indian UPI and Indian cards).

## App content answers

- **Ads**: No.
- **Target audience**: 18 and over (credit-card holders). Not designed for children.
- **Content rating** (IARC): category "Utility, Productivity, Communication, or Other"; No to every
  content question (no violence, sex, gambling, user-to-user chat, location sharing, purchases).
  Expected: Everyone / PEGI 3. Answer "No" to "Does the app allow users to purchase digital goods".
- **Financial features declaration**: see `policy-notes.md`. Short version: the app provides no
  financial service itself; tick only what Play's form calls payment/money-management *tooling* if
  asked ("Personal finance / budgeting" style option), and say in the description that payments are
  completed in the user's own UPI app.
- **News / Health / Government app**: No. **COVID-19 tracing**: No.
- **Data safety**: see `data-safety.md`.
- **App access**: all functionality available without special access (no account, no login).
- **Generative AI**: none (no AI model in the app).
- **Permissions declarations**: none needed for v1 (no SMS, no Call Log, no
  `QUERY_ALL_PACKAGES`). Notification access needs no Play form, but needs the prominent disclosure
  noted in `policy-notes.md`.

## Instructions for reviewers (App access → "All functionality is available without special access")

> No account or login. To review: open the app, finish the short setup (pick any cards, e.g.
> "Kiwi" or any RuPay card, and any UPI apps). On Home, tap "Paste link" and paste
> `upi://pay?pa=shop@fakebank&pn=Test%20Shop&mc=5411&am=250` to see the ranked recommendation. Tapping
> an option opens a UPI app to pay; the app itself never takes money, so you can back out there.
> Automatic tracking (Settings → Tracking) is optional and needs real payment notifications on the
> device; "Add a card payment" logs one by hand instead.
