-- What's New content for every 1.10.x release (see docs/release-notes.md).
--
-- Safe to re-run: each row is upserted on `version`, and re-running overwrites
-- items/platforms/published/released_at with what is written here.
-- `released_at` is the merge time of each "chore: bump version" PR, which tags
-- the release.
--
-- Versions with no user-visible change get no row, so they show no sheet and
-- don't appear in More -> What's New:
--   1.10.1 - 1.10.4  iOS redesign work that was only reachable behind the
--                    internal ios_swiftui_redesign flag. It is announced in
--                    1.10.5 (opt-in beta) and 1.10.7 (default) instead.
--
-- 1.10.10 is a draft (published = false): its only change, multi-photo scan
-- from photo, is still behind the scan_recipe_from_photo flag. Flip it to
-- published once the flag is on. Re-running this script resets it to a draft.
--
-- The release_notes table is part of migrations/20261212000000_baseline.sql
-- (originally archived_migrations/20261203_add_release_notes.sql). This is
-- data, not a migration, so it lives outside migrations/ and the CLI never
-- applies it. Run as an admin (or the service role), e.g. in the SQL editor.

insert into release_notes (version, items, platforms, published, released_at)
values
  (
    '1.10.0',
    '[
       {"title": "Manage Family loads on desktop",
        "body": "Manage Family no longer gets stuck on a loading spinner in the desktop app."}
     ]'::jsonb,
    array['jvm'],
    true,
    '2026-11-05T08:39:47Z'
  ),
  (
    '1.10.5',
    '[
       {"title": "A new way to search your recipes",
        "body": "Tap search on the Recipes tab to open a dedicated search screen. Start with quick filters for Favorites, Rated and recipes under 30 minutes, or browse by category. Results update as you type, and leaving search puts your list back the way it was."},
       {"title": "Try the new iPhone and iPad design",
        "body": "On iOS, turn on Settings → Beta → New iOS design to try a fully native look: a Liquid Glass tab bar, a redesigned grocery list with sticky aisle headers, swipe between days and weeks on the Meals tab, and landscape Cook Mode. Restart the app after switching. You can turn it off the same way."}
     ]'::jsonb,
    null,
    true,
    '2026-11-17T07:49:27Z'
  ),
  (
    '1.10.6',
    '[
       {"title": "Cook Mode fix in the new design",
        "body": "In landscape, recipe steps no longer scroll up behind the navigation bar."}
     ]'::jsonb,
    array['ios'],
    true,
    '2026-12-03T08:42:28Z'
  ),
  (
    '1.10.7',
    '[
       {"title": "The new design is here on iPhone and iPad",
        "body": "ChefMate on iOS now uses the new native design by default. If you prefer the previous look, turn on Settings → Beta → Use legacy UI and restart the app."},
       {"title": "One grocery list, everywhere",
        "body": "The Grocery tab and \"Add to grocery list\" now always agree on which list you are using, so ingredients land where you expect."},
       {"title": "Pick a default list after joining a family",
        "body": "When you join a family that already has grocery lists, ChefMate asks which list you want to use by default."}
     ]'::jsonb,
    null,
    true,
    '2026-12-04T08:31:17Z'
  ),
  (
    '1.10.8',
    '[
       {"title": "What''s New",
        "body": "After an update, ChefMate shows you what changed. Catch up on every release any time from More → What''s New."},
       {"title": "Cleaner Cook Mode in landscape on iOS",
        "body": "Fixed a dark bar that appeared next to the recipe title in the side-by-side layout."}
     ]'::jsonb,
    null,
    true,
    '2026-12-06T08:56:01Z'
  ),
  (
    '1.10.9',
    '[
       {"title": "Full recipe titles",
        "body": "Long recipe names now wrap at the top of the recipe instead of being cut off."}
     ]'::jsonb,
    array['ios'],
    true,
    '2026-12-11T08:14:31Z'
  ),
  (
    '1.10.10',
    '[
       {"title": "Scan recipes that span several pages",
        "body": "Scan from photo now takes up to 8 photos. Take pictures or choose them from your library, and ChefMate combines the pages into one recipe."},
       {"title": "Choose the recipe photo",
        "body": "Pick one of your scans and crop it to use as the recipe''s photo. Recipes no longer use a picture of the page by default."},
       {"title": "Scan from photo is now a Premium feature"}
     ]'::jsonb,
    null,
    false,  -- draft: scan_recipe_from_photo is not live yet; publish when it is
    '2026-12-13T08:09:03Z'
  )
on conflict (version) do update
  set items = excluded.items,
      platforms = excluded.platforms,
      published = excluded.published,
      released_at = excluded.released_at;
