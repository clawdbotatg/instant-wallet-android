# Instant Wallet for Android

The Android app for [Instant Wallet](https://instantwallet.io). It's the website in a Trusted Web Activity
(the phone's Chrome, full screen, no URL bar), nothing more.
The website lives in [clawdbotatg/instant-wallet](https://github.com/clawdbotatg/instant-wallet). Ship changes there.
The iPhone app: [clawdbotatg/instant-wallet-app](https://github.com/clawdbotatg/instant-wallet-app).

Status: **not built yet.** See [PLAN.md](PLAN.md).

- **Passkeys, camera, NFC cards** are Chrome's own. No native code, no bridge.
- **Storage is shared with Chrome** on the same phone: a wallet saved in Chrome is there in the app.
- **No URL bar** only while the site serves `/.well-known/assetlinks.json` naming package `io.instantwallet`
  and the signing key's fingerprint. Both are required.

## Build

Needs JDK 17 and the Android SDK (Bubblewrap offers to download both on first run).

```
npm i -g @bubblewrap/cli
bubblewrap update      # makes the Android project from twa-manifest.json
bubblewrap build       # asks for the keystore passwords; writes app-release-bundle.aab
```

`twa-manifest.json` is the only source. The Android project is generated and gitignored.
Bump `appVersionCode` for every upload.

## Signing key

`upload.keystore` is gitignored. **Never commit it.** Keep a copy and its passwords somewhere safe.
Play re-signs the app with its own key, so a lost upload key can be reset in the Play Console.
