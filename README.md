# Redlib Mobile

A native Android client for a self-hosted [Redlib](https://github.com/redlib-org/redlib) instance, built for the
[polak14 fork](https://github.com/polak14/redlib) (and compatible with upstream Redlib templates).

The app is a frontend for your Redlib server: every page, image and video is fetched **from your instance**,
so your phone never talks to Reddit. You get a Reddit-client-style UI instead of a browser tab.

## Features

- **Feeds:** Home (your subscriptions combined as a multireddit), Popular and All, with Hot/New/Top/Rising/Controversial sorts and time ranges.
- **Post cards** in two layouts, *Cards* or *Compact list*. They show flair, NSFW/spoiler tags, image previews, video posters, gallery and link cards, and self-text previews.
- **Post view:** full-width images, swipeable galleries, an inline video player (HLS with audio, MP4 fallback), link cards, polls and rich text. Rich text covers links, spoilers, quotes, code, lists, tables, inline emotes and embedded images.
- **Threaded comments** with coloured depth lines and tap-to-collapse. They show OP, MOD and ADMIN badges and flair. You can change the comment sort, continue deep threads, load more comments (the fork's cursor pagination) and view single comment threads with their parents.
- **Subreddits:** a header with icon, members and description, a sheet for the sidebar and rules, Join/Leave, search inside the community, and filtering it out of feeds.
- **Users:** a profile header with Overview, Posts and Comments tabs. You can follow users (their posts go into Home).
- **Search:** posts or communities, sort and time filters, and searching within a subreddit. Flair links open a flair search.
- **Media viewer:** pinch-zoom, double-tap zoom, swipe through galleries, save to `Pictures/Redlib` (Android 10+), share, and open in a browser.
- **Link handling:** Reddit links inside posts (reddit.com, old.reddit, redd.it, i.redd.it, preview.redd.it, /r/…/s/ share links) open inside the app through your instance. Other links open in an in-app browser tab or your browser.
- **Open Reddit links from other apps:** the app can be the handler for reddit.com links, and you can share a link *to* the app.
- **Settings:** instance URL and HTTP basic auth, a connection test, theme (system/light/dark), pure black, Material You, layout, NSFW show/blur, spoiler blur, and default sorts. You can also import and export subscriptions and manage filters.

## How it works

Redlib has no JSON API; it renders HTML. The app requests the same pages a browser would and parses them with
[jsoup](https://jsoup.org) (`data/parser/RedlibParser.kt`). It then renders native Jetpack Compose UI.

Redlib stores its preferences in cookies, and the app sends its own with every request. They force the
`card` layout and turn on HLS video. They also set NSFW from your settings and pass your filter list. That way pages
always come back in the shape the parser expects, whatever defaults your instance uses.

Subscriptions are stored on the phone (like Redlib's cookies, they're per-device). The Home feed is
`/r/sub1+sub2+…`, exactly what Redlib does itself.

## Building

Requirements: **Android Studio** (Ladybug 2024.2 or newer) or JDK 17 + Android SDK 35.

### Option A: Android Studio
1. *File → Open* and choose this folder.
2. Let Gradle sync (it downloads the Gradle wrapper and dependencies).
3. Plug in your phone with USB debugging enabled (or start an emulator) and press **Run ▶**.

### Option B: Command line
```bash
./gradlew assembleDebug            # app/build/outputs/apk/debug/app-debug.apk
./gradlew assembleRelease          # minified, signed with the debug key
./gradlew testDebugUnitTest        # parser + link-routing tests
adb install app/build/outputs/apk/debug/app-debug.apk
```

### Option C: GitHub Actions (no local SDK needed)
Push this folder to a GitHub repository. The included workflow (`.github/workflows/build.yml`) runs the tests and
builds debug and release APKs. Download them from the run's **Artifacts**.

> The release build is signed with the debug key so it installs straight away. CI builds generate a new debug
> key each run, so you may need to uninstall before installing a build from a different machine. For a stable
> signature, add your own keystore and a `signingConfig`.

## Connecting to your instance

On first launch, enter your instance address, e.g. `http://192.168.1.20:8080`. **Connect** checks `/info.json`
and reports the Redlib version.

- **Plain HTTP on the LAN is allowed** (cleartext is enabled in `res/xml/network_security_config.xml`).
- **Away from home:** use a VPN like Tailscale or WireGuard, or a reverse proxy with a domain.
- **Reverse proxy with a password:** tick *"My instance asks for a username and password"* (HTTP basic auth).
  The credentials are sent only to your instance's host. They also cover images and videos.
- **Self-signed HTTPS:** install your CA certificate on the phone (*Settings → Security → Encryption &
  credentials → Install a certificate → CA certificate*). The app trusts user-installed CAs.
- **Importing your subscriptions:** in Redlib's web settings page, copy the "restore your settings… using this
  link" URL. Paste it into *Settings → Import subscriptions*. A plain list like `linux+android+selfhosted` also works.

To make reddit.com links open in the app: *Android Settings → Apps → Redlib → Open by default → Add link*.

## Limitations

- **Read-only.** Redlib has no accounts, so there's no voting, posting or inbox.
- **HTML parsing.** If a future Redlib release changes its templates a lot, the parser may need an update. The
  fixtures in `app/src/test/resources/fixtures` mirror the fork's current templates, and the unit tests show what's expected.
- **Gallery previews in feeds** use the thumbnail Redlib provides. Open the post for full-resolution images.
- Saving images needs Android 10+. On older versions, use Share.

## Project layout

```
app/src/main/java/app/redlib/mobile/
├── RedlibApp.kt / MainActivity.kt   App setup, Coil image loader, navigation host
├── data/
│   ├── model/        Post, Comment, Subreddit… models
│   ├── parser/       RedlibParser (pages) + HtmlContent (markdown HTML → blocks)  ← pure JVM, unit tested
│   ├── net/          OkHttp client: preference cookies, basic auth, cancellable calls
│   ├── prefs/        Settings + subscriptions store
│   └── repo/         Builds Redlib URLs for each screen
├── util/LinkResolver.kt   Maps any link to an in-app destination                ← unit tested
└── ui/
    ├── components/   Post cards, comments, rich text, media, video player, shared widgets
    ├── screens/      Home, Subreddit, Post, User, Search, Communities, Settings, Setup, Media viewer
    ├── viewmodel/    Paged feed + post/comments view models
    ├── nav/          Routes and the navigator used for in-app links
    └── theme/        Material 3 theme (Material You, light/dark/pure black)
```

Tech: Kotlin, Jetpack Compose (Material 3), Navigation Compose, OkHttp, jsoup, Coil, Media3 ExoPlayer.
