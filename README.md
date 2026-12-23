<div align="center">

<img src="docs/icon.svg" width="96" alt="Redlib Mobile icon" />

# Redlib Mobile

**A native Android (and experimental iPhone) app for your self-hosted [Redlib](https://github.com/redlib-org/redlib) instance.**

Browse Reddit with a proper mobile UI while every request, image and video goes through *your* server.
No account, no ads, no tracking, and your phone never talks to Reddit.

[![Build APK](https://github.com/salman95/redlib-mobile/actions/workflows/build.yml/badge.svg)](https://github.com/salman95/redlib-mobile/actions/workflows/build.yml)
[![Latest release](https://img.shields.io/github/v/release/salman95/redlib-mobile?label=download&color=c8323f)](https://github.com/salman95/redlib-mobile/releases/latest)
![Android 8.0+](https://img.shields.io/badge/Android-8.0%2B-3ddc84?logo=android&logoColor=white)
![Kotlin + Jetpack Compose](https://img.shields.io/badge/Kotlin-Jetpack%20Compose-7f52ff?logo=kotlin&logoColor=white)
[![License: AGPL-3.0](https://img.shields.io/badge/license-AGPL--3.0-blue)](LICENSE)

</div>

---

## Why?

Redlib is a great private Reddit frontend, but in a phone browser it's still a website. Other Redlib apps wrap
that website in a WebView. Redlib Mobile reads the pages from your instance and draws **native screens** instead:
cards, threaded comments, swipeable galleries and an inline video player. It feels like a regular Reddit client,
with Redlib's privacy.

| | Redlib in a browser | Redlib Mobile |
|---|---|---|
| Traffic goes through your server | ✅ | ✅ |
| Native, app-style UI | — | ✅ |
| Inline video autoplay with sound toggle | — | ✅ |
| Opens reddit.com links from other apps | via redirect add-ons | ✅ on Android, after a [one-time setting](#open-reddit-links-in-the-app) |

## Features

- **Feeds:** Home (your subscriptions as one feed), Popular and All. Hot / New / Top / Rising / Controversial with time ranges. Card or compact layout.
- **Posts:** full-width images, swipeable galleries, video with audio (HLS) and an MP4 fallback, link cards, polls and rich text. Rich text covers spoilers, quotes, code, lists, tables, emotes and embedded images.
- **Comments:** threaded with coloured depth lines, tap to collapse, OP / MOD / ADMIN badges, continue-thread, load-more, single-thread view.
- **Video:** autoplay (Off / Wi-Fi only / Always). One muted, looping player in feeds, a tap-to-unmute speaker button, and fullscreen playback.
- **Communities:** subscribe locally, import your subscriptions from Redlib's web settings, filter communities out of feeds, and follow users.
- **Saved posts:** bookmark any post from its card, menu or page, and find them all under Communities → Saved posts. Kept on your phone, since Redlib has no accounts.
- **Search:** posts or communities, with sort and time filters, sitewide or within one subreddit.
- **Media viewer:** pinch and double-tap zoom, swipe through galleries, save to `Pictures/Redlib`, share.
- **Links:** Reddit links in posts and comments, including `/s/` share links, open in-app via your instance. Links from other apps can too, [once you turn that on](#open-reddit-links-in-the-app).
- **Looks:** Material You colours, light / dark / pure-black themes, NSFW and spoiler blur.
- **Home-network friendly:** plain `http://` LAN addresses, HTTP basic auth for reverse proxies, user-installed CA certificates.

## Install

### Android

1. Download the latest **`redlib-mobile-v….apk`** from [**Releases**](https://github.com/salman95/redlib-mobile/releases/latest).
2. Open it on your phone. Android will ask you, once, to allow installing apps from your browser.
3. Enter your instance address, e.g. `http://192.168.1.20:8080`, and tap **Connect**.

Releases are all signed with the same key, so new versions install as updates.

### iPhone (experimental)

The iPhone app has only been tried in a simulator so far, so please [report problems](https://github.com/salman95/redlib-mobile/issues).

1. Set up [AltStore](https://altstore.io), [SideStore](https://sidestore.io) or [Sideloadly](https://sideloadly.io).
2. Download the latest **`redlib-mobile-v…-ios-unsigned.ipa`** from [**Releases**](https://github.com/salman95/redlib-mobile/releases/latest).
3. Install it with the tool you chose, which signs it with your Apple ID. With a free Apple ID, it has to be refreshed every 7 days.
4. Open the app, enter your instance address and tap **Connect**.

### Open Reddit links in the app

**Android** needs you to turn this on once, because only Reddit's own app can claim these links automatically:

1. Go to *Android Settings → Apps → Redlib → Open by default* (called *Set as default* on some phones).
2. Turn on **Open supported links**.
3. Tap **Add link**, tick all the Reddit addresses and confirm.

If links still open somewhere else:

- **The official Reddit app is installed:** turn off supported links on its own *Open by default* page, then add them in Redlib.
- **The link opens inside another app:** turn off that app's built-in browser, or share the link and choose Redlib.
- **You typed or pasted the address into a browser:** it stays in the browser.

**iPhone** only lets Reddit's own app claim `reddit.com` links, so tapping one can't open Redlib Mobile. The app does open
`redlib://open?url=<encoded Reddit link>`, so you can make a Shortcut for the share sheet that passes links to it.

### Connecting tips

- **Away from home:** reach your instance over a VPN (Tailscale, WireGuard) or a reverse-proxy domain.
- **Password-protected proxy:** tick *"My instance asks for a username and password"*. Credentials are only ever sent to your instance.
- **Self-signed HTTPS:** install your CA on the phone (*Settings → Security → Encryption & credentials → Install a certificate → CA certificate*).
- **Bring your subscriptions:** in Redlib's web **Settings**, copy the *"restore your settings"* link, then paste it into the app's **Settings → Import subscriptions**.

## Compatibility

Built against the [polak14 fork](https://github.com/polak14/redlib) of Redlib, including its cursor-based "load more comments". It also works
with upstream [redlib-org/redlib](https://github.com/redlib-org/redlib), whose page templates are the same.

The app sends Redlib's preference cookies with every request (layout, HLS video, NSFW, filters), so it works regardless of your instance's defaults.

## How it works

Redlib has no JSON API, so the app downloads the same HTML pages a browser would and parses them with
[Ksoup](https://github.com/fleeksoft/ksoup) into posts, comments and media. Compose Multiplatform then renders them. Images and video are loaded from the instance's
proxied `/img`, `/preview` and `/hls` routes, so nothing is fetched from Reddit directly.

Subscriptions are stored on the phone and the Home feed is requested as `/r/sub1+sub2+…`, just as Redlib does itself.

## Building from source

Android and iOS share almost everything: the parser, networking, storage and all screens live in `shared/`.

**Android** needs JDK 17+ and the Android SDK (a current Android Studio works out of the box).

```bash
./gradlew :shared:testAndroidHostTest    # parser, link-routing and storage tests
./gradlew :androidApp:assembleDebug      # androidApp/build/outputs/apk/debug/
./gradlew :androidApp:assembleRelease    # androidApp/build/outputs/apk/release/
```

Without the keystore password, builds are signed with your local debug key. That's fine for personal use.

**iOS** needs a Mac with Xcode and JDK 17+. Open `iosApp/iosApp.xcodeproj`, put your team ID in
`iosApp/Configuration/Config.xcconfig` and press Run. Xcode builds the shared code by itself. GitHub Actions also
builds an unsigned `.ipa` that AltStore, SideStore or Sideloadly can sign and install without a Mac.

**Forking with your own signing key:** replace `androidApp/signing/redlib.jks` with your own PKCS12 keystore (alias `redlib`,
same store and key password). Then add the password as the repository secret `REDLIB_KEYSTORE_PASSWORD`, or as the
Gradle property `redlibKeystorePassword` locally. Pushes are built by GitHub Actions. Run the **Release APK** workflow
to publish a build as a release.

<details>
<summary>Project layout</summary>

```
shared/src/
├── commonMain/     Everything both apps share
│   ├── data/       parser (pages → models), net (Ktor client), repo, prefs (settings, saved posts), model
│   ├── util/       Link routing and URL helpers
│   ├── ui/         Screens, components, view models, navigation, theme
│   └── platform/   What each platform has to provide (Platform.kt)
├── androidMain/    ExoPlayer, custom tabs, SharedPreferences, MediaStore
├── iosMain/        AVPlayer, Safari view, NSUserDefaults, Photos
└── commonTest/     Tests for the parser, links, URLs and storage, run on both platforms
androidApp/         Android entry point, manifest, icons, signing
iosApp/             Xcode project with a few lines of Swift
```

Stack: Kotlin · Compose Multiplatform (Material 3) · Navigation Compose · Ktor · Ksoup · Coil · Media3 ExoPlayer / AVPlayer
</details>

## Limitations

- **Read-only.** Redlib has no accounts, so there's no voting, posting or inbox.
- **HTML parsing.** A major Redlib template change could need a parser update. The fixtures in
  `shared/src/commonTest` document the markup the app expects. Issues and PRs welcome.
- **iPhone version is experimental.** Animated GIF images show a still frame, and iOS doesn't let apps take over reddit.com links. Use a Shortcut that opens `redlib://open?url=<link>` instead.
- Feed gallery previews use Redlib's thumbnail. Open the post for full images.

## License

[GNU Affero General Public License v3.0 only](LICENSE), the same license as Redlib.

## Disclaimer

Not affiliated with Reddit, Inc. or the Redlib project. You need your own Redlib instance; the app doesn't
include or run one.
