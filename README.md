# Instant Wallet for Android

The Android app for [Instant Wallet](https://instantwallet.io). It's the website in a Trusted Web Activity
(the phone's browser, full screen, no URL bar), plus home screen widgets.
The website lives in [clawdbotatg/instant-wallet](https://github.com/clawdbotatg/instant-wallet). Ship changes there.
The iPhone app: [clawdbotatg/instant-wallet-app](https://github.com/clawdbotatg/instant-wallet-app).

Status: **builds and signs.** Not in the Play Store yet. See [PLAN.md](PLAN.md).

- **Passkeys, camera, NFC cards** are the browser's own. No native code for them, no bridge.
- **Storage is the phone's default browser's** (Chrome; Samsung Internet on a Samsung): a wallet saved there is there in the app.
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
./build.sh     # writes app-release-bundle.aab (Play) and app-release-signed.apk (a phone)
adb install -r app-release-signed.apk
```

The Android project in this repo is the source. Bubblewrap made it once from `twa-manifest.json`;
**never run `bubblewrap update` again**: it would write over the widgets.
Bump `versionCode` in `app/build.gradle` for every upload.

## Widgets

`app/src/main/java/io/instantwallet/widget/`. They show things and open the app. They can't sign and hold no key.

- **Balance**: the whole wallet in dollars, how it moved today, a graph. Wide, the three biggest coins too.
  The same reads as the iPhone widgets: the site's `/api/portfolio?top=40` and `/api/price/history`.
  Every 30 minutes at most, and two minutes after the app is opened.
- **Which wallet:** the wallet lives in the browser, where the app can't look. With a widget on the home
  screen the app opens the page with `?widget=<a number it made>&has=<the wallet the widget shows>`. The page
  offers a green button, a link back: `instantwallet://wallet?ask=<that number>&address=0x…`
  (`LinkActivity`; the page's side is `web/components/safe/AndroidWidget.tsx` in the site's repo).
  Without the right number nothing changes, so no other site can point the widget at another wallet.
- Stretched tall, the widget adds coin rows with pictures and Send, Receive and Swap buttons.
- Not yet: one coin, hide my amounts, separate Receive and Buttons widgets.

## Signing key

The upload key and its passwords live outside the repo in `~/.instant-wallet-android/`
(`upload.keystore`, alias `upload`, and `keystore.env`). `upload.keystore` here is a gitignored link to it.
**Never commit either.** Keep a copy somewhere safe.
Play re-signs the app with its own key, so a lost upload key can be reset in the Play Console.

Its public fingerprint is in the site's `web/app/.well-known/assetlinks.json/route.ts`. Play's app signing key
fingerprint goes there too, or store installs show a URL bar.
