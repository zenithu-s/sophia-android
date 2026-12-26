# Sophia

The music player that gives every song its own world, on your phone.

Sophia is a free music player made for ZynTECH, in Sri Lanka. It is original software under the GNU General Public License v3.0 — Sophia's name, logo and icon are original to this project. The name Sophia, its logo and its icon are original to this project.

- YouTube Music: search, artists, albums, playlists, radio and your account (optional)
- The music files already on your phone, in the same queue
- Daily mixes, mood and era mixes made from your taste, and mixes you describe in a few words
- Synced lyrics (LRCLIB and YouTube Music)
- Sound effects: equalizer, bass, slowed and sped up, reverb, nightcore
- Downloads that play offline and stay inside the app
- Wrapped, social sync and cloud, when a Sophia account server is configured
- Free, with no ads and no tracking

## Fork configuration

Two upstream services need Sophia-owned endpoints before those features light up:

| What | Until configured | To enable |
|------|------------------|-----------|
| Account server (cloud, social, Wrapped) | nothing to sync to — the app works fully without it | deploy the server from `server/` and build with `-PcloudBase=https://your-server` |
| Self-update (the `web` flavor) | no updates are offered | host the release feed and build with `-PupdateFeed=https://your-feed/android.json` |

Everything local and streamed — phone files, YouTube Music, lyrics, effects, downloads —
works out of the box.

## Building

Needs JDK 21 and the Android SDK (Android Studio sets both up).

```
./gradlew :app:assembleWebRelease   # the signed build, which updates itself (website distribution)
./gradlew :app:assemblePlayDebug    # the store build, which doesn't
./gradlew :app:testWebDebugUnitTest # tests; add -Plive to also run the ones that talk to YouTube Music
```

Release builds are signed with the key named in `keystore.properties`, which is never in
the repo. Create one with `tools/make-release-key.ps1` and keep it safe — anyone with the
key can ship updates to your users.

## Upstream

Sophia is original software under the GNU General Public License v3.0. It uses NewPipe Extractor (GPL-3.0) and other open-source libraries, listed in the app under Settings > About > Open-source licenses.

## License

Sophia is free software under the GNU General Public License v3.0 (see LICENSE).
The name Sophia, its logo and its icon are original to this fork.
