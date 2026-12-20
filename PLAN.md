# Plan: Instant Wallet in the Play Store

## 1. Build (this repo)

- [x] Install JDK 17, the Android SDK, and Bubblewrap.
- [x] Make the upload key (`upload.keystore`, alias `upload`). Save the passwords.
- [x] `bubblewrap update && bubblewrap build`. Check `twa-manifest.json` still passes Bubblewrap's checks
      (written by hand, not yet run).
- [x] Install the APK on a real Android phone (Galaxy A16, 12-10).

## 2. Site (instant-wallet repo)

- [x] (upload key done; Play's key still to add) Add `web/app/.well-known/assetlinks.json/route.ts`, next to the Apple file. It names
      `io.instantwallet` and two fingerprints: the upload key (local builds) and Play's app signing key
      (store builds; from Play Console → Test and release → App integrity).
- [x] Check: the app opens with no URL bar (Galaxy A16, in Samsung Internet).

## 3. Test on a real phone

- [ ] Make a wallet with a passkey. Sign a send.
- [ ] PRF works (needed for the post-quantum key).
- [ ] Camera QR scan.
- [ ] Write a claim link to an NFC card (Settings → Share to a card).
- [ ] A claim link opens in the app.
- [ ] A wallet saved in Chrome is there in the app.
- [ ] Pull down: Chrome reloads the whole page. Decide if that's fine.
- [ ] **Wedgie over USB-C.** See "Wedgie" at the end.

## 4. Play Console

Account: **InstantWallet**, organization (BuidlGuidl DAO LLC), on austin.griffith@ethereum.org.

- [ ] Account checks, before Google allows any app: organization document, trader status,
      website (buidlguidl.com in Search Console), phone numbers.

- [ ] Create the app, package `io.instantwallet`. Turn on Play App Signing.
- [ ] Listing: name, short and full description, icon 512, feature graphic 1024×500,
      phone screenshots (wallet screens, never the seed phrase).
- [ ] Privacy policy URL.
- [ ] Data safety form, content rating, target audience, ads: none.
- [ ] Financial features declaration: non-custodial crypto wallet.
- [ ] Upload the `.aab` to internal testing. Install from Play. Run section 3 again.
- [ ] If the account is a new personal one: closed test, 12 testers, 14 days.
- [ ] Send to production review.

## Later

- Wedgie support, if section 3 shows the web path doesn't work.
- Link to the Play listing from the site.

## Wedgie

Tried on the Galaxy A16 (12-11). The phone sees the wedgie (serial port and drive).
The page can't use it: in the app (Samsung Internet) the USB picker never shows; in Chrome the page opens
the wedgie but can't claim the serial port (the phone's own serial driver seems to hold it; not proven).
A page also can't write a file to the drive here, so the iPhone file trick needs the app too.

So the app talks to the wedgie, and the page hands it the request by a link (like the widget link).

- [x] 1. Prove it (12-19: the wedgie answered hello in 0.2 s, firmware 0.3.92): a test screen in the app takes the serial port and sends `hello`. A reply = go on.
      No reply = try the drive from the app instead.
- How the page reaches the app (12-19, tried on the Galaxy):
  - Page to app over a local connection (ws/fetch to 127.0.0.1): blocked by Samsung Internet (local network access).
  - Browser message channel (postMessage, Custom Tabs): channel request says yes, but both Samsung Internet and
    Chrome fail to check the site's asset links ("Digital Asset Links connection failed"), so it never opens.
    The site now lists use_as_origin; Google's API says linked. Cause unknown.
  - Next to try: the app shows the wallet in its own web view (like the iPhone app), with a JS bridge to the wedgie.
    `WebTest` opens one with passkey support on; WebView 158 says it supports passkeys. Not yet tried:
    a real passkey sign-in and PRF there. If that works, the page's wedgie code works unchanged.
  - Fallback: links both ways (steps 2-4 below).
- [ ] 2. `WedgieActivity`: opened by `instantwallet://wedgie?ask=<nonce>&line=<json>`. Shows "Check your wedgie",
      sends the line (in pieces if over 6 KB), waits up to 2 minutes for the signature.
- [ ] 3. Back to the page: reopen the wallet with the answer in the link. The page parks the send before
      leaving and picks it up on return. Check the link's nonce both ways.
- [ ] 4. Site: when in the Android app, the wedgie step shows a button that opens the link (needs a tap).
- [ ] 5. Test on the Galaxy: sign a real send with a wedgie. Refuse one. Unplug mid-way.
- [ ] 6. Later: firmware and app update from the phone.
