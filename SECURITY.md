# Security

## Reporting a vulnerability

Please **do not open a public issue** for a vulnerability. Use the
repository's *GitHub Security Advisories* (**Security** tab → **Report a
vulnerability**, or
<https://github.com/cluf29/armarium-android/security/advisories/new>) for a
private report. Please include a description, reproduction steps and the
affected version (and Android version/device when relevant).

We aim to acknowledge reports within 3 working days. Please allow us a
reasonable time to fix the issue before any public disclosure; we will
coordinate disclosure with you in the private advisory.

## Response process

- **Critical or high severity** (for example a vulnerability exploitable by a
  malicious input, file, intent, backup archive or shared photo, or affecting
  user data): we target a patch and a new signed release within **a few days**
  (7 days at most), published as a PATCH version with a GitHub Security
  Advisory and user-facing release notes.
- **Moderate or low severity**: fixed in the next regular release.
- Once a fixed release is available, a GitHub Security Advisory is published
  and users are informed through GitHub Releases (and Obtainium).
- Dependency vulnerabilities are watched continuously: CI runs `osv-scanner`
  on the Gradle dependency lockfile (`app/gradle.lockfile`), Dependabot
  watches declared dependencies and GitHub Actions, and the dependency and
  permission surface is reviewed at each release.

## Supported versions

| Version | Supported |
| --- | --- |
| 0.1.x (current: 0.1.0) | Yes — security fixes |
| < 0.1 | No |

Only the latest released minor version receives security fixes. Upgrade to
the latest release (GitHub Releases, Obtainium or F-Droid) to stay supported.

## Scope

- Armarium is a **local-first** Android app. Version 0.1.0 declares **no
  `INTERNET` permission** (and no other network permission) and contains no
  network code: no account, no ads, no analytics, no tracking, no data
  collected or transmitted. See [`docs/privacy.md`](docs/privacy.md).
- The app declares **no `CAMERA` permission** either. Photos are taken by the
  system camera app through Android's image capture intent (with a
  `FileProvider` URI) or picked from the gallery through the system photo
  picker; the image is copied and compressed into the app's private files
  directory. Photos are never uploaded.
- Sharing an item (photo and caption) hands them to Android's share sheet and
  to the app you explicitly pick there (WhatsApp when installed, a generic
  chooser otherwise). Nothing is sent by Armarium itself.
- All wardrobe data (wardrobes, zones, items, wear journal, photos) stays on
  the device in the app's private storage. Android backup is disabled
  (`allowBackup=false`, cloud backup and device-to-device transfer excluded).
- The local backup archive exported through Settings → Local backup is a plain
  `.zip` (`manifest.json`, `data.json`, `photos/`), **not encrypted**, written
  where the user chooses through the system file picker. Importing an archive
  validates it (format, schema version, JSON, referential integrity, identifiers,
  file names, photo contents and size limits) before replacing any local data,
  and only after explicit confirmation.
- No keystore, password, token or secret should ever be present in the
  repository, and no personal wardrobe data (photos, item names) should appear
  in issues, pull requests or logs.
