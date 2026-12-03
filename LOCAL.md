# Koda Local

Koda Local plays audio stored on your Android device. Library and Search are its two
main tabs. It supports device playlists with M3U and CSV import and export, embedded
and sidecar lyrics, local profiles, likes, listening stats and Recap. The player,
widgets, Quick Settings tile, Android Auto browsing, Standby, themes and app lock
work with the local library. Backups, scheduled backups and crash reports are
handled locally.

Artist information is the app's only network feature. It uses MusicBrainz, Wikidata
and Wikipedia for artist details and loads artist artwork only from the associated
allowed hosts. Fonts are bundled.

The Local edition removes YouTube streaming and discovery, online accounts,
video playback, Shorts, channels and subscriptions, downloads, online playlist
and lyrics services, recommendations, radio, motion artwork, scrobbling, Discord
presence and the in-app updater. Existing audio files remain on disk.

## Build

Use JDK 17 and the Android SDK platform for API 37. Set `ANDROID_HOME` or put
`sdk.dir` in the gitignored `local.properties` if Gradle needs help finding the SDK.

```bash
./gradlew testDebugUnitTest assembleDebug
```

The package is `com.ivor.ivormusic.local` for release and
`com.ivor.ivormusic.local.debug` for debug. APKs are under
`app/build/outputs/apk/`. For a signed release, place the keystore at
`keystore/ivormusic.jks`, set the three signing credentials `KEYSTORE_PASSWORD`,
`KEY_ALIAS` and `KEY_PASSWORD`, and run `./gradlew assembleRelease`.

The [Local CI workflow](.github/workflows/local-ci.yml) runs on pushes to
`local-edition` and on manual dispatch from that branch. Set the three signing
credentials and `KEYSTORE_BASE64` as repository Actions secrets for a signed
release. Builds with incomplete signing credentials produce debug APKs.
Both variants publish arm64-v8a and universal APK artifacts for 14 days.

## Sync upstream

Syncs merge `ivorisnoob/Koda`'s `beta` branch into a fresh branch from
`local-edition`. From a clean full checkout with an up-to-date local
`local-edition`, run:

```bash
report_dir=$(mktemp -d)
bash scripts/local/sync-upstream.sh sync/manual-beta "$report_dir"
```

The script reports the upstream and base commits in `$report_dir/report.md`.
Exit 0 means upstream was already integrated or a merge candidate is ready.
Exit 2 means the merge needs review. Resolve any remaining conflicts on the
sync branch and review any workflow changes explicitly, or abort with
`git merge --abort`. Run `./gradlew compileReleaseKotlin testDebugUnitTest` before opening a PR into
`local-edition`. Use a merge commit when landing it so future syncs retain the
upstream merge history.

The [upstream sync workflow](.github/workflows/local-upstream-sync.yml) runs
weekly and on manual dispatch. Set the fork's default branch to
`local-edition` for scheduling. Enable Issues and the Actions setting that
allows PR creation. The workflow compiles and tests the candidate, opens or updates
a PR from `sync/upstream-beta`, or opens an issue when a sync needs attention.
Use a separate branch for manual repairs.

## Merge rules

- Delete whole files or directories when their feature is removed. Record each
  deleted repository-relative path in [the removal list](scripts/local/removed-paths.txt).
  Add a [directory prefix](scripts/local/removed-prefixes.txt) only when the whole directory is out of scope.
- Cut complete blocks or parameters in files that stay. Preserve surrounding
  code, formatting and order to reduce future conflicts.
- Keep listed deletions when upstream edits those files. The sync script drops
  ordinary additions under listed prefixes and reports other additions, renames
  and unresolved conflicts. Changes under `.github/workflows/` require manual review.
- String files are derived, never merged: every `values*/strings.xml` is upstream's
  copy minus the strings nothing references. The sync rebuilds them with
  `bash scripts/local/rebuild-strings.sh <upstream-commit> <changed-list>`, so a
  string upstream starts using again comes back with its translations. Never edit
  them by hand. A Local-only string goes in `values/strings_local.xml` under a
  `local_` name; to reword an upstream string, point the code at a new `local_` one.
- Review newly merged code for new network paths or restored features, even
  when the candidate compiles. Keep fork maintenance instructions in this file.
