# Noterious Shopping Android App

Android shopping companion for the normal Noterious HTTP API.

## Current scope

- Shopping screen for the active list
- Katalog screen for reusable shopping items
- Settings screen for server URL, scope, list note, catalog note, and auth
- local reminder scheduling for task `remind` values and note frontmatter reminder fields
- normal API login via `/api/auth/login`
- optional top-level scope selection

The app talks to these endpoints:

- `/api/tasks`
- `/api/pages`
- `/api/pages/{path}`

Shopping data is stored in two normal notes:

- the shopping list note
- the shopping catalog note

The list reminder is stored in frontmatter as `notification: YYYY-MM-DD HH:MM`.

## Refresh model

The app refreshes shopping data when it opens, when it returns to the foreground, and when you trigger a manual refresh.

Reminder scheduling is also refreshed at those points and after shopping notes are saved, so local notifications stay in sync with task reminders and note-frontmatter reminders.

## Build

```bash
source /etc/profile
cd /home/carnager/Code/Noterious-Shopping/android-companion
./gradlew :app:assembleDebug
```

## Run

```bash
source /etc/profile
cd /home/carnager/Code/Noterious-Shopping/android-companion
./gradlew :app:installDebug
```
