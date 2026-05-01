# Noterious Merge / Change Handling Notes

This file documents how Noterious currently handles concurrent page changes, and
what that means for the Android shopping companion.

It is written for the shopping client specifically, not as generic server docs.

## Short Version

Noterious currently supports:

- **save-time three-way merge** for page markdown
- **per-client change attribution** via `X-Noterious-Client-Id`
- **live change events** via SSE (`/api/events`)

The shopping companion already uses the first two for page saves:

- it sends `rawMarkdown`
- it sends `baseRawMarkdown`
- it sends `X-Noterious-Client-Id`

What it does **not** do yet:

- subscribe to server events
- auto-apply remote updates while the app is open
- locally merge remote changes into the shopping UI state before the next save

So current companion behavior is:

- save can auto-merge non-overlapping changes on the server
- overlapping changes return `409`
- the app tells the user to reload

## Server Contract

### 1. Page save merge

Relevant API:

- `PUT /api/pages/{page}`

Request body:

```json
{
  "rawMarkdown": "# Updated note\n",
  "baseRawMarkdown": "# Original note\n"
}
```

Behavior:

- if the server copy is still equal to `baseRawMarkdown`, the save is applied normally
- if the server copy changed, Noterious attempts a conservative three-way merge:
  - `baseRawMarkdown`
  - client `rawMarkdown`
  - current server markdown
- if edits are **non-overlapping**, save succeeds with `200`
- if edits overlap on the same lines, save fails with `409`

Important:

- the response body is the **saved page**
- when the server merged remote edits into the client save, the returned
  `rawMarkdown` may differ from the markdown the client submitted

So clients must always treat the response body as the new truth and replace
their local base markdown with the returned markdown.

### 2. Client instance ID

Mutating requests may send:

```http
X-Noterious-Client-Id: <session-or-process-id>
```

When the server later emits matching `page.changed` / `task.changed` events, it
can include:

```json
{
  "page": "foo/bar",
  "originClientId": "..."
}
```

That lets clients ignore their own echo events without also hiding real
external changes.

### 3. Live events

Relevant API:

- `GET /api/events`
- when scoped vaults are used: `GET /api/events?scope=<top-level-folder>`

Important event names:

- `page.changed`
- `page.deleted`
- `task.changed`
- `derived.changed`

For the shopping app, `page.changed` is the main one.

## What The Shopping Companion Already Does

### CompanionRepository

Current save path:

- [CompanionRepository.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/data/CompanionRepository.kt:96)

Already implemented:

- sends `rawMarkdown`
- sends `baseRawMarkdown`
- sends `X-Noterious-Client-Id`
- returns the server’s saved `rawMarkdown`

Relevant header code:

- [CompanionRepository.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/data/CompanionRepository.kt:497)

### MainViewModel

Current shopping save flow:

- [MainViewModel.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/ui/MainViewModel.kt:320)

Already implemented:

- keeps separate base markdown for the list and catalog
- saves each page with that base
- reparses the **returned** markdown into the shopping models
- updates the stored base markdown after save success

Conflict handling today:

- [MainViewModel.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/ui/MainViewModel.kt:411)

Current user-facing message:

- “Shopping notes changed on another client. Reload before saving again.”

That is correct for the current client behavior.

## What Is Still Missing In The Shopping Companion

### 1. Live remote updates while editing

Right now the companion does **not** open `/api/events`, so it only discovers
remote changes:

- on reload
- on refresh
- on save

That means:

- save-time auto-merge works
- live “another client changed this page” handling does not exist

### 2. Local three-way merge before save/reload

The shopping app edits structured models:

- shopping list model
- shopping catalog model

Those are rendered back to markdown before saving.

So if you want richer multi-client behavior, the merge point should still be
**markdown**, not the shopping data classes directly.

Recommended shape:

1. keep the loaded `baseRawMarkdown`
2. render current UI state to `localRawMarkdown`
3. fetch latest server markdown as `remoteRawMarkdown`
4. merge on markdown
5. parse the merged markdown back into the shopping model

That mirrors what the web frontend does conceptually.

## Recommended Next Steps For The Shopping Client

## Option A: Keep it simple

Good if you only want safe save behavior and clear messaging.

Keep:

- current `baseRawMarkdown` save flow
- current `409` handling

Possible improvement:

- on `409`, automatically fetch latest server markdown and show a better message
  like:
  - remote changed
  - local unsaved state still exists
  - reload now / cancel

This is the cheapest safe option.

## Option B: Add live remote detection

Good if you want the app to notice remote edits while open.

Add:

1. open `GET /api/events?scope=<scopePrefix>` while foregrounded
2. listen for `page.changed`
3. ignore events whose `originClientId` matches the companion’s current client ID
4. if the changed page is the shopping list or catalog page:
   - fetch latest page markdown
   - decide whether to auto-apply or warn

This still does not require local merge, but it makes the app aware earlier.

## Option C: Full shopping-side merge handling

Good if you want behavior closer to the web app.

For each shopping page:

1. store `baseRawMarkdown`
2. render current UI state to `localRawMarkdown`
3. fetch `remoteRawMarkdown`
4. run a local three-way merge
5. parse merged markdown back into shopping state
6. if merge conflicts:
   - keep local state intact
   - mark the page conflicted
   - require explicit user action

This is the richest option, but also the most work.

## Practical Design Notes

### Treat the returned markdown as authoritative

After every successful save:

- parse the returned `rawMarkdown`
- replace the local shopping state from that parsed result
- update the stored base markdown to that exact returned markdown

The companion already does this. Keep that behavior.

### Keep list and catalog independent

The shopping list page and catalog page should continue to have:

- separate dirty flags
- separate base markdown
- separate conflict state

Do not assume one page’s merge result applies to the other.

### Merge markdown, not data classes

The shopping models are projections of markdown.

If you merge on data classes directly, you risk losing markdown-level structure
that the server actually stores. The correct merge unit is still raw markdown.

### `409` means “stop”

If the server returns `409`, do not retry blindly with the same payload.

At that point the client should do one of:

- reload latest remote markdown
- open a conflict/review flow
- re-render from local state and retry only after the base was refreshed

## Suggested Minimal Plan

If you want the best payoff for the least work, do this:

1. keep current save-time merge behavior
2. add a better `409` recovery path:
   - fetch latest remote markdown
   - keep local dirty state
   - show explicit reload/retry guidance
3. optionally add SSE later for live detection

That gets you most of the value without needing a full conflict UI in Android.

## File Pointers

Shopping companion:

- [CompanionRepository.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/data/CompanionRepository.kt:96)
- [CompanionRepository.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/data/CompanionRepository.kt:497)
- [MainViewModel.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/ui/MainViewModel.kt:320)
- [MainViewModel.kt](/home/carnager/Code/Noterious-Shopping/android-companion/app/src/main/java/dev/carnager/noteriouscompanion/ui/MainViewModel.kt:411)

Server app:

- [docs/api.md](/home/carnager/Code/noterious/docs/api.md:1)
- [docs/architecture.md](/home/carnager/Code/noterious/docs/architecture.md:1)
- [README.md](/home/carnager/Code/noterious/README.md:1)
