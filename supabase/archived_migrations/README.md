# Archived migrations

Migrations from before the 2026-12-12 baseline. Most were applied by hand in the Supabase
SQL editor, so prod had no migration history to match them against.

`supabase/migrations/20261212000000_baseline.sql` is a dump of prod's schema that day and
replaces all of these. They're kept only as history: the Supabase CLI doesn't read this folder.

Create new migrations with `supabase migration new <name>` and apply them with
`supabase db push`, not by running SQL in the dashboard.
