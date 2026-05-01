<p align="center">
  <img src="logo.png" alt="Noterious Shopping logo" width="160">
</p>

# Noterious Shopping

Noterious Shopping keeps shopping data in normal notes and includes an Android companion app for list management, catalog editing, authentication against the normal API, and local reminder scheduling.

## What It Includes

- Markdown-based shopping list and article catalog examples
- Android companion app for browsing, editing, and syncing shopping data
- Reminder support based on task metadata and note frontmatter
- Deep-link support for `noteriousshopping://` and `noterious-shopping://`

## Components

- [`android-companion`](android-companion/README.md): Android app and build instructions
- [`Einkaufsliste.md`](Einkaufsliste.md): example shopping list note
- [`Artikelkatalog.md`](Artikelkatalog.md): example catalog note

## Android App

The Android companion currently covers:

- active shopping list view
- reusable item catalog view
- settings for server URL, scope, note paths, and auth
- refresh on open, foreground return, and manual sync
- local reminder scheduling after refresh and save operations

Build the app with:

```bash
cd android-companion
./gradlew :app:assembleDebug
```
