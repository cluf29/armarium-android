# Changelog

All notable user-visible changes to Armarium are documented in this file.

The format is based on [Keep a Changelog](https://keepachangelog.com/en/1.1.0/),
and this project adheres to [Semantic Versioning](https://semver.org/).

## [Unreleased]

## [1.1.0] - 2027-01-01

### Added

- **Inventory PDF for insurance** (Settings → Inventory PDF): generates a
  local A4 report of owned items — quantities, purchase value and asking
  price per currency, grouped by wardrobe and zone — and opens Android's
  share sheet to send or print it. No network, no permission; the file is
  written to the app's cache before sharing.

## [1.0.0] - 2027-01-01

### Added

- **German, Italian and Spanish interface**: the whole app is now translated
  into five languages — French (default), English, German, Italian and
  Spanish — including the default wardrobe and zone names.
- **In-app language selector** (Settings → Appearance): follow the system
  language (or the Android 13+ per-app language) or force one of the five
  languages; the choice is applied immediately.

## [0.1.0] - 2027-01-01

### Added

- **Standalone wardrobe manager**: keep your wardrobe on your phone, without
  an account or a server. Works fully offline; the app requests no network
  permission.
- **Wardrobes and zones**: several wardrobes (name, location), each with zones
  (hanging, shelf, drawer, box, other), item counters per zone and wardrobe,
  and an *Unplaced* view for items without a zone. A simple wizard prefills the
  usual zones when creating a wardrobe.
- **Complete item sheet**: name, category, brand, size (with suggestions per
  category), colour, material, condition (new, great, good, fair, to repair),
  seasons, care, notes, quantity and location. Status: owned, for sale, sold,
  gifted, lost or discarded.
- **Purchase, asking price and sale in multiple currencies**: purchase date,
  price, currency and shop; asking price with its currency; sale date, price,
  currency and channel. Each amount keeps its own currency (CHF, EUR, USD, GBP
  or any 3-letter code; default CHF); totals are computed per currency, with
  no conversion.
- **Photos**: up to 10 photos per item, taken with the camera or picked from
  the gallery; the first photo is the cover. Images are copied and compressed
  locally in the app's private storage.
- **Wear journal**: "Worn today" toggle on the item (one entry per day and per
  item), wear count, last worn date and cost per wear (purchase price ÷ number
  of wears).
- **Search, filters and sorting**: accent- and case-insensitive text search,
  filters on status, category, wardrobe, season and for sale; sort by name,
  recently added, purchase price, asking price and least or most worn.
- **Share a photo and a price on WhatsApp**: the Share button opens Android's
  share sheet with the cover photo and a pre-filled caption (name and brand,
  size, condition, asking price), targeting WhatsApp when installed — pick
  Status or a contact in one tap; generic chooser otherwise.
- **Statistics**: item counts, totals per currency (purchase, asking price,
  realised sales), breakdown by category, top 5 most worn, items not worn for
  12 months and sales history.
- **Local backup**: export the whole wardrobe (wardrobes, zones, items, wear
  journal, photos) into a single zip file through the system file picker, and
  restore it after full validation and confirmation. No network, no new
  permission.
- **Settings**: default currency, theme (system, light, dark), local backup,
  about and a Revolut support link (opens the browser on tap only).
- **French and English interface** (French default, English localization);
  German, Italian and Spanish are planned before 1.0.0.
- **Local-first and private**: no ads, no analytics, no tracking, no data
  collection, no `INTERNET` permission; Android backup is disabled.
