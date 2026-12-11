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
- [ ] **Wedgie over USB-C.** Unknown. The iPhone app uses native code for this and a TWA can't.
      Try the site's own USB path in Chrome on Android. If it fails, ship without it and decide later.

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
