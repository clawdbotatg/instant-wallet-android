# Instant Wallet for Android

The Android app for [Instant Wallet](https://instantwallet.io). It's the website in a Trusted Web Activity
(the phone's Chrome, full screen, no URL bar), nothing more.
The website lives in [clawdbotatg/instant-wallet](https://github.com/clawdbotatg/instant-wallet). Ship changes there.
The iPhone app: [clawdbotatg/instant-wallet-app](https://github.com/clawdbotatg/instant-wallet-app).

Status: **builds and signs.** Not in the Play Store yet. See [PLAN.md](PLAN.md).

- **Passkeys, camera, NFC cards** are Chrome's own. No native code, no bridge.
- **Storage is shared with Chrome** on the same phone: a wallet saved in Chrome is there in the app.
- **No URL bar** only while the site serves `/.well-known/assetlinks.json` naming package `io.instantwallet`
  and the signing key's fingerprint. Both are required.

## Build

```
brew install openjdk@17
brew install --cask android-commandlinetools
npm i -g @bubblewrap/cli
sdkmanager --sdk_root=/opt/homebrew/share/android-commandlinetools "build-tools;36.1.0" "platform-tools"
ln -s cmdline-tools/latest/bin /opt/homebrew/share/android-commandlinetools/bin   # where Bubblewrap looks
```

`~/.bubblewrap/config.json`:

```
{"jdkPath":"/opt/homebrew/opt/openjdk@17/libexec/openjdk.jdk","androidSdkPath":"/opt/homebrew/share/android-commandlinetools"}
```

Then:

```
set -a; . ~/.instant-wallet-android/keystore.env; set +a   # the keystore passwords
bubblewrap update --skipVersionUpgrade     # makes the Android project from twa-manifest.json
bubblewrap build --skipPwaValidation       # writes app-release-bundle.aab (Play) and app-release-signed.apk (a phone)
```

`twa-manifest.json` is the only source. The Android project is generated and gitignored.
Bump `appVersionCode` for every upload. The version name key is `appVersion`, not `appVersionName`.

## Signing key

The upload key and its passwords live outside the repo in `~/.instant-wallet-android/`
(`upload.keystore`, alias `upload`, and `keystore.env`). `upload.keystore` here is a gitignored link to it.
**Never commit either.** Keep a copy somewhere safe.
Play re-signs the app with its own key, so a lost upload key can be reset in the Play Console.

Its public fingerprint is in the site's `web/app/.well-known/assetlinks.json/route.ts`. Play's app signing key
fingerprint goes there too, or store installs show a URL bar.
