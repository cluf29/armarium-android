# Privacy

Armarium is a local-first Android app. Your wardrobe data (wardrobes, zones,
item sheets, wear journal, photos) is stored in the app's private storage and
Android backup is disabled. There are no ads, no analytics, no tracking and no
crash reporting.

This page describes version 0.1.0.

## No network

The app declares **no `INTERNET` permission** and no other network permission,
and it contains no network code: it cannot send or receive data over the
network. There is no account, no cloud service and no server. Nothing is
collected, transmitted or shared behind your back.

## Camera and photos

The app declares **no `CAMERA` permission**. To add a photo you either pick an
image from the gallery through the Android system photo picker, or take a
photo with the system camera app through Android's image capture intent. In
both cases the chosen image is copied and compressed locally (JPEG, about
1600 px on the long edge) into the app's private files; the original stays
where it is, and photos are never uploaded.

## Sharing a photo and a price

When you tap **Share** on an item, the app prepares the cover photo and a
pre-filled caption (name and brand, size, condition, asking price) and hands
them to Android's share sheet — targeting WhatsApp when it is installed, a
generic chooser otherwise. This only happens when you tap Share: nothing is
sent by Armarium itself. The photo and caption then go to the app you pick
(usually WhatsApp), and that app's own privacy policy applies. Without a
photo, only the text is shared.

## Local backup

Settings → Local backup exports a `.zip` archive (`manifest.json`,
`data.json`, `photos/`) containing your wardrobes, zones, items, wear journal
and photos, written through the system file picker to the location you choose.
The archive is **not encrypted**: anyone who can read the file can read your
wardrobe data and photos, so store it somewhere safe. Importing a backup reads
the archive through the file picker, fully validates it, and replaces all
local data only after your explicit confirmation.

## Local preferences

Only local settings are kept in the app's private `SharedPreferences`: the
default currency and the theme.

## Changes in future versions

If a later version adds an optional feature that uses the network or a new
permission, it will be opt-in, documented on this page before it ships, and
never enabled silently. Version 0.1.0 has no such feature.
