# Releases

Armarium follows [Semantic Versioning](https://semver.org/)
(`MAJOR.MINOR.PATCH`) and publishes signed APKs through GitHub Releases.

## Versioning

- **`versionName`** in `app/build.gradle.kts` is the release version and
  **must equal the Git tag** without its leading `v` (tag `v0.1.0` ↔
  `versionName = "0.1.0"`).
- **`versionCode`** is a strictly increasing positive integer. Increment it on
  every release, even for a patch: Android and Obtainium refuse to install an
  update with a lower or equal `versionCode`.
- Version bump rules:
  - **MAJOR**: incompatible changes or a major milestone.
  - **MINOR**: new features, backwards compatible.
  - **PATCH**: bug fixes, small improvements, compatible security fixes.
- Bump `versionName` and `versionCode` in the same pull request that prepares
  the release and merge it through the normal PR flow before tagging.
- **Every version bump PR includes the matching `CHANGELOG.md` section**
  (`## [X.Y.Z] - YYYY-MM-DD`), written for end users: what changed for them,
  with no internal/CI jargon. That section is the GitHub release body. The
  release job fails if the section is missing, so a tag cannot publish
  without user-facing notes. For versions after the first release, end the
  section with a
  `**Full Changelog**: https://github.com/cluf29/armarium-android/compare/vPREV...vNEW`
  line.

## Pre-release candidate and internal smoke test

Before tagging a release, maintainers validate the exact signed APK that
would be published:

1. Trigger the CI workflow manually on `main` (`workflow_dispatch` — Actions
   → CI → Run workflow, or via the API). The `candidate` job runs on the
   self-hosted runner and:
   - builds `:app:assembleRelease` with the release keystore;
   - uploads the signed APK as artifact `armarium-candidate` (retention
     14 days, file `armarium-candidate.apk`);
   - writes `versionName` and the APK SHA-256 to the run summary.
   It creates no tag and no GitHub release; the `build` and `release` jobs do
   not run on `workflow_dispatch`.
2. Download the artifact and run the internal emulator smoke test on it
   (`scripts/test-apk-emulator.sh`, an internal script that is not part of the
   public branch): fresh boot, install, launch without any account (the app
   creates the default wardrobe), check main-screen texts and the
   Inventory / Wardrobes / Statistics / Settings tabs when present, check
   logcat for `FATAL EXCEPTION`, capture screenshots.
3. Go/no-go: if the smoke test is green, tag the release commit (`vX.Y.Z`)
   and push the tag. If it fails, fix in a pull request and restart from
   step 1.

## Release checklist

1. The release commit is on `main` (merged via pull request, `Unit tests`
   green) and includes the user-facing `CHANGELOG.md` section for the new
   version.
2. Update `fastlane/metadata/android/<locale>/changelogs/<versionCode>.txt`
   for all five locales (`en-US`, `fr`, `de`, `it`, `es`, at most 500
   characters each). F-Droid uses these notes for the new version; pushing
   the release tag is enough for F-Droid to detect it
   (`UpdateCheckMode: Tags`, see [`fdroid.md`](fdroid.md)).
3. `versionName` matches the intended tag; `versionCode` is strictly greater
   than the previous release.
4. The signed release candidate passed the internal emulator smoke test
   (see above).
5. For a published release, the build is also **tested on a real device** —
   ideally for a while with a real wardrobe; do not tag untested commits.
6. Create and push an annotated tag on the release commit:
   ```bash
   git tag -a v0.1.0 -m "Armarium 0.1.0"
   git push origin v0.1.0
   ```
7. The tag triggers the `release` workflow on the self-hosted runner: it
   extracts the matching `CHANGELOG.md` section as the release notes (failing
   if the section is missing), builds `:app:assembleRelease` signed with the
   release keystore, renames the APK to `armarium-vX.Y.Z.apk`, and creates
   the GitHub release with those notes.

## When to release

- **Every change delivered on the public branch ships as a release**: code,
  dependency update or user documentation (PATCH for a fix or a dependency
  update, MINOR for a feature). No delivered change without a release.
- **Batch tested changes**: release a coherent set of changes once it has been
  tested on a device, rather than on every commit.
- **Security hotfix**: release immediately as a PATCH version when a security
  issue affects users.
- Small, frequent, tested releases are preferred over large releases.

## Signing policy

- Release APKs are signed with the project's release keystore. The keystore
  lives outside the repository and its secrets are never committed.
- **The same keystore must be used for the entire lifetime of the app.**
  Android only accepts updates signed with the same certificate; changing the
  keystore would prevent Obtainium and existing installs from updating (users
  would have to uninstall and reinstall, losing local wardrobe data).
- If the release signing properties are absent on the build machine,
  `assembleRelease` produces an unsigned APK and the release step must not be
  used. The release runner (`armarium-vth`) has the keystore configured out of
  band (`~/.gradle/gradle.properties`, keys `armarium.storeFile`,
  `armarium.storePassword`, `armarium.keyAlias`, `armarium.keyPassword`).
- Certificate SHA-256 fingerprint (for verification):
  `58:3D:94:F9:60:E8:5B:66:79:45:47:85:40:94:8E:B1:01:5E:0F:5B:20:71:F9:FD:D3:AC:9C:63:92:04:DB:CA`.
  Verify any published APK with
  `apksigner verify --print-certs armarium-vX.Y.Z.apk`.

## Never re-tag a published release

Once a release and its tag are published, **never move, delete or re-push the
tag**. Obtainium and users rely on immutable releases; moving a tag creates
confusion, breaks checks and may trigger duplicate releases. If a published
release is wrong, publish a new PATCH version instead.

## Obtainium

- Obtainium tracks the GitHub repository
  `https://github.com/cluf29/armarium-android` (deep link
  `obtainium://add/https://github.com/cluf29/armarium-android`) and installs
  each new signed GitHub release.
- Because `versionCode` increases on every release and the signature never
  changes, updates install seamlessly over the previous version.
- Release asset name: `armarium-vX.Y.Z.apk` (one APK per release).
