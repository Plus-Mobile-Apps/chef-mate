# Release notes ("What's new")

The first time a user opens a new app version, ChefMate can show a **What's new** bottom sheet
listing that release's highlights. It appears once per install per version. Every published
release is also listed, newest first and loaded a page at a time, under **More → What's New**.

Content lives in the Supabase `release_notes` table
(`supabase/archived_migrations/20261203_add_release_notes.sql`), so notes can be written, corrected, or
published after the build ships. No row for a version means no sheet.

## Publishing notes for a release

`version` must match `versionName` in `client/composeApp/build.gradle.kts` exactly.

```sql
insert into release_notes (version, items, published, released_at)
values (
  '1.11.0',
  '[
     {"title": "Recipe search", "body": "Find any recipe by name, ingredient, or tag."},
     {"title": "Quick filters", "body": "Narrow your list to favorites or recent cooks in one tap."},
     {"title": "Bug fixes and polish"}
   ]'::jsonb,
  true,
  now()
);
```

- `items` is an ordered array. `title` is required. `body` is optional.
- `platforms` targets a release at some platforms only, for example
  `array['ios']`. Valid values are `android`, `ios`, and `jvm` (desktop). Leave it `NULL` for all
  platforms.
- Insert with `published = false` to draft, then flip it to `true` when the release goes out.
  Clients never see unpublished rows.
- `released_at` orders the Settings history. Set it when you publish.

Writes require an admin (a row in `admins`, the same allow-list as feature flags).

Notes for past releases are kept as re-runnable upsert scripts in `supabase/release_notes/`
(for example `1.10.x.sql`), so they can be reviewed in a PR and re-applied to any environment.

### Admin dashboard

The `:admin` dashboard (see [feature-flag-admin.md](feature-flag-admin.md)) has a **Releases**
section, next to **Flags** in the navigation rail (bottom bar on phones), so you don't need SQL:

- The list shows every row, drafts included, newest `released_at` first, with its Published/Draft
  state, release date, item count, and platforms.
- **New release** opens an editor: version (must match `versionName` exactly, and can't change
  after creation because it's the primary key), a Published switch, a release date
  (`YYYY-MM-DD`, defaulting to today in UTC; blank means now), platform chips (none = all), and an
  ordered list of items with title, optional description, move up/down, and remove.
- Creating a version that already has notes fails with a conflict error instead of overwriting it.
- A published release needs at least one item; drafts can be saved empty.
- Editing a row without touching its date keeps the exact `released_at` timestamp.
- **Delete** asks first. To hide notes without losing them, unpublish instead.

## When the sheet shows

`WhatsNewServiceImpl` runs once per launch, called from `RootBlocImpl`'s init:

1. If this install has already shown (or skipped) the running version, nothing happens and no
   network request is made.
2. A fresh install that is still onboarding skips the current version. The release that installed
   the app isn't news to a first-time user.
3. Otherwise it fetches the row for the running version. If the row exists and has items, the
   version is recorded as seen **before** the sheet opens. Killing the app mid-sheet does not bring
   it back.
4. If there's no row yet, or the fetch fails (offline), the version stays unseen and the next
   launch checks again. Notes published a day after a release still reach users on their next
   launch.

The last-seen version is stored in `Settings` under `whats_new.last_seen_version`. To test the
sheet, use **Developer settings → Reset What's New** (debug builds). It forgets the running
version, skips the onboarding rule, and checks again immediately: the sheet opens if there are
notes, otherwise a toast says there are none for this version or shows the error (for example, a
missing `release_notes` table). A normal launch check only logs that error, under the `WhatsNew`
tag.

## Where the code lives

| Concern | Path |
|---|---|
| Models, `ReleaseNotesRepository`, `WhatsNewService`, `ReleaseNotesBloc` | `client/releasenotes/public` |
| Compose sheet (`WhatsNewHost`, `WhatsNewSheet`) and history screen | `client/releasenotes/public/.../ui` |
| Supabase repository, launch check, history ViewModel | `client/releasenotes/impl` |
| Fakes | `client/releasenotes/testing` |
| SwiftUI sheet and history | `iosApp/iosApp/Redesign/ReleaseNotes` |
