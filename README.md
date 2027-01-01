# Armarium

Standalone Android wardrobe manager: inventory, storage layout (wardrobe →
zone), photos, purchase value and sales, a wear journal with cost per wear,
and a photo + price share flow for WhatsApp — usable fully offline.

The app is **local-first**: it needs no account, requests **no `INTERNET`
permission** and contains no network code at all. No ads, no analytics, no
tracking. Android backup is disabled. Open source under **AGPL-3.0-only**.

## Features (v0.1.0)

- **Full inventory**: name, category (fixed taxonomy of clothing, shoes and
  accessories), brand, size (free text with suggestions per category), colour,
  material, condition (new, great, good, fair, to repair), seasons, care, notes
  and quantity (for pairs, packs and sets).
- **Item status**: owned, for sale, sold, gifted, lost or discarded — change it
  from the item screen.
- **Multiple wardrobes → zones**: wardrobe (name, location) with zones of a type
  (hanging, shelf, drawer, box, other) and item counters per zone and per
  wardrobe; a simple creation wizard prefills the usual zones. Items without a
  zone are listed under *Unplaced*.
- **Purchase, value and sale**: purchase date, price, currency and shop;
  asking price with its currency; sale date, price, currency and channel
  (WhatsApp, Vinted, flea market…). Each amount carries its own ISO 4217
  currency (CHF, EUR, USD, GBP or any 3-letter code; default CHF): totals are
  computed **per currency**, with no conversion and no exchange rate.
- **Photos**: several photos per item (up to 10), taken with the system camera
  app or picked from the gallery through the Android photo picker. The image is
  copied and compressed locally (JPEG, about 1600 px on the long edge) into the
  app's private storage; the first photo is the cover.
- **Wear journal**: a "Worn today" toggle on the item (one entry per day and
  per item), wear count, last worn date and the derived **cost per wear**
  (purchase price ÷ number of wears).
- **Search and filters**: text (case- and accent-insensitive, all words), plus
  filters on status, category, wardrobe, season and *for sale*; sorting by
  name, recently added, purchase price, asking price and least / most worn.
- **WhatsApp sharing** (the key flow): the **Share** button on an item opens
  Android's share sheet with the cover photo and a pre-filled caption, for
  example `Grey Zara pullover — size M — very good — 25 CHF` (name and brand,
  size, condition, asking price; empty parts are omitted). WhatsApp is targeted
  directly when it is installed, with a generic chooser otherwise; you then
  pick Status or a contact in one tap. Android offers no API to post directly
  to a Status or a group — this is the honest maximum, with no unofficial
  automation, and nothing is sent without your action.
- **Statistics**: item counts, totals per currency (purchase, asking price,
  realised sales), breakdown by category, top 5 most worn, items not worn for
  12 months (resale candidates) and sales history.
- **Local backup**: Settings → Local backup exports the whole wardrobe
  (wardrobes, zones, items, wear journal, photos) into a single `.zip`
  (`manifest.json`, `data.json`, `photos/`) through the system file picker — no
  network, no permission — and restores it after full validation and explicit
  confirmation.
- **Inventory PDF for insurance**: Settings → Inventory PDF generates a
  local A4 report of owned items (quantities, purchase value and asking price
  per currency, grouped by wardrobe and zone) and opens Android's share
  sheet to send or print it.
- **Settings**: default currency (CHF, EUR, USD, GBP or a custom 3-letter
  code), theme (System / Light / Dark), language (System, Français, English,
  Deutsch, Italiano, Español), local backup, About and a Revolut support
  link.
- **Languages**: French (default), English, German, Italian and Spanish, with
  an in-app language selector. User-visible strings are externalized (see
  [`docs/i18n.md`](docs/i18n.md)).

## Architecture

A single Gradle module `app`, Kotlin + Jetpack Compose (Material 3), local
SQLite via `SQLiteOpenHelper` and `org.json`. No network library, no
third-party photo or camera library, no `INTERNET` and no `CAMERA` permission:
photos come from the system photo picker and the system camera app through a
`FileProvider` intent.

```
app/src/main/java/ch/cluf/armarium/
├── MainActivity.kt              Compose entry point
├── ArmariumApp.kt               Application: initialises AppContainer
├── AppContainer.kt              singleton db / prefs / photo store / repository / backup service
├── core/                        pure Kotlin logic (dates, currencies, categories, seasons, search, filters, statistics)
├── data/model/                  entities, enums, inputs, views
├── data/db/                     SQLiteOpenHelper and mappers
├── data/photo/                  local photo storage
├── data/backup/                 zip backup export / import and validation
├── data/repo/                   ArmariumRepository (high-level API for the UI)
├── settings/                    local preferences (default currency, theme)
└── ui/                          Compose screens and theme
```

## Installation

- **GitHub release**: download the APK from
  [the latest release](https://github.com/cluf29/armarium-android/releases/latest)
  (signed release APK, same signature for life for updates).
- **Obtainium**: paste `https://github.com/cluf29/armarium-android` into
  *Add App*.
  - Deep link: `obtainium://add/https://github.com/cluf29/armarium-android`
- **F-Droid**: localized metadata and the fdroiddata recipe are prepared in
  `fastlane/` and [`docs/fdroid.md`](docs/fdroid.md); the app is available on
  F-Droid once its submission is accepted.
- **Zapstore**: distributed through Zapstore (`zapstore.yaml`).

Release versioning and signing policy are documented in
[`docs/releases.md`](docs/releases.md).

## Build and tests

Prerequisites: JDK 17 and Android SDK with platform **API 37.2**
(`platforms;android-37.2`) and `build-tools;36.0.0`.

```bash
export JAVA_HOME=/path/to/jdk-17
export ANDROID_HOME=/path/to/Android/Sdk
./gradlew :app:testDebugUnitTest
./gradlew :app:assembleDebug
```

The debug APK is produced at `app/build/outputs/apk/debug/app-debug.apk`.
Install on a connected device or emulator:

```bash
adb install -r app/build/outputs/apk/debug/app-debug.apk
```

The Gradle wrapper (9.9.4) is bundled and pinned by
`distributionSha256Sum`. Versions: AGP 9.5.3, Gradle 9.9.4, Kotlin 2.5.0,
Compose BOM 2026.12.00, `core-ktx` 1.20.0, `activity-compose` 1.13.1,
`coroutines` 1.11.0; `compileSdk = 37` (`compileSdkMinor = 2`),
`targetSdk = 36`, `minSdk = 26` (Android 8.0). `local.properties`
(`sdk.dir=...`) is not versioned.

Dependencies are locked in `app/gradle.lockfile`; regenerate it after a
dependency change with `./gradlew :app:dependencies --write-locks`.

## Contributing

Contributions are welcome! Open an issue first for non-trivial changes, then
open a pull request against `main`. See [`CONTRIBUTING.md`](CONTRIBUTING.md)
for guidelines and review criteria.

## Security

Armarium collects no data and makes no network request: version 0.1.0 declares
no `INTERNET` permission (see [`docs/privacy.md`](docs/privacy.md)). To report
a vulnerability, see [`SECURITY.md`](SECURITY.md). Dependencies are locked in
`app/gradle.lockfile` and scanned by `osv-scanner` in CI.

## Support

Armarium is free, with no account and no data collection. If you would like to
support its development, you can send a tip via
[Revolut](https://revolut.me/lucasp1e). The link opens in your browser on tap
only — the app makes no network request and uses no tracking.

## License

Armarium is distributed under the **GNU Affero General Public License v3.0**
(`AGPL-3.0-only`). See the full text in [`LICENSE`](LICENSE).
