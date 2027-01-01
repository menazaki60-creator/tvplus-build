# TV+

A Compose for TV player: Live TV with an EPG guide, Movies, Series and Settings, built for a 1344x756 TV canvas.

## Download

Latest debug build: [app-debug.apk](https://github.com/menazaki60-creator/tvplus-build/releases/download/latest/app-debug.apk)

Every push to `main` is built by GitHub Actions, stamped with a real version (`1.0.<run>`), published to its own
release tag and uploaded to the fixed `latest` release. The app can check for and install that build itself, from
Settings → Updates.

## Signing

Builds are signed with a key that lives only in the repository secret `TVPLUS_KEYSTORE_B64`; the workflow
decodes it at build time and fails if it is missing. No keystore is stored in the tree.

The key that signed builds up to 1.0.431 was committed to this public repository as `debug.keystore.b64`
(commit 5361fbb). It is burned: anyone can read it from the history and sign an APK that installs over a build
signed with it. It has been removed from the tree, and it is the reason the first build after this note cannot
install over an older one: a different key means Android refuses the update, so the app has to be uninstalled
and installed once by hand. Every update after that installs from inside the app again.

## Screenshots

Every screen below is rendered by the app itself on an exact 1344x756 TV canvas (Robolectric native graphics,
`TvPlusCanvasRenderTest`), not a mockup. CI regenerates them on every push into `docs/renders/`.

| Live TV — Crimson Dark | Live TV — Crimson Light |
| --- | --- |
| ![Live TV](docs/renders/guide_crimson_dark_1344x756.png) | ![Live TV light](docs/renders/guide_crimson_light_1344x756.png) |

| Movies | Series |
| --- | --- |
| ![Movies](docs/renders/movies_crimson_dark_1344x756.png) | ![Series](docs/renders/series_crimson_light_1344x756.png) |

| Settings | Loading |
| --- | --- |
| ![Settings](docs/renders/settings_crimson_dark_1344x756.png) | ![Loading](docs/renders/movies_skeleton_dark_1344x756.png) |

## What it does

- **Live TV**: the whole screen in one place — the rail, a groups strip with counts, the player band with its info
  panel (channel, programme, time range, progress, description, rating), the time ruler and the EPG with a now line.
  Choosing a channel opens it full screen with a translucent channel drawer over it; Back returns to the guide.
- **Guide**: the same EPG without the player band, for browsing ahead.
- **Movies** and **Series**: five poster columns at 166x250 with year and rating, plus a series detail view with
  seasons and episodes.
- **Settings**: six rows, each opening its own page — Playlists (M3U URL, Xtream Codes, hidden groups and channels),
  Playback, Appearance (theme, language, logos, channel names), Parental controls, Updates (check, download, install,
  crash reports) and About.
- **Themes**: Crimson Dark (default), Crimson Light and Blue, with accent swatches. The in-app TV+ mark follows the
  accent colour; the launcher icon and TV banner stay fixed crimson.
- **Loading**: no full-screen spinner. The opening mark holds for four seconds while the playlists and guide load
  behind it, then the app appears and each list shows its own small rotating plus until it fills.

## Bundled playlist

The app ships ten free live channels so it opens with content and no setup: Al Jazeera English, ABC News Live,
DW English, France 24 English, Red Bull TV, beIN SPORTS XTRA, PBS Kids, Tastemade, Arirang TV and Classic Movies
Channel. Every stream URL is a public HLS feed that was verified live before it went in.

Add your own provider from Settings → Playlists (M3U/M3U8 URL or Xtream Codes login).

## Build

```
./gradlew assembleDebug
```

Debug builds are signed with a debug keystore that CI generates on the fly.
