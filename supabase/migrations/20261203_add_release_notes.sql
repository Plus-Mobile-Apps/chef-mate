-- Adds the `release_notes` table behind the in-app "What's new" sheet and the
-- Settings -> What's new history (client/releasenotes).
--
-- One row per app version. When a user first launches a version that has a
-- published row, the client shows its `items` once in a bottom sheet; every
-- published row is also listed, newest `released_at` first, in Settings.
--
--   version      - the app's versionName exactly as BuildConfig.VERSION_NAME
--                  reports it (e.g. '1.10.6'). The launch check matches on it.
--   items        - ordered JSON array of highlights:
--                    [{"title": "Search", "body": "Find any recipe faster."}]
--                  `title` is required; `body` is optional.
--   platforms    - NULL for every platform, or a subset of 'android', 'ios',
--                  'jvm' (desktop) to target a platform-specific release.
--   published    - drafts stay invisible to clients until this is true.
--   released_at  - sort key for the history. Set it when publishing.
--
-- Clients (anon and signed-in alike) can only SELECT published rows; writes are
-- limited to admins (`is_admin()`, from 20260604_feature_flags_admin.sql).

CREATE TABLE IF NOT EXISTS release_notes (
    version TEXT PRIMARY KEY,
    items JSONB NOT NULL DEFAULT '[]'::jsonb
        CHECK (jsonb_typeof(items) = 'array'),
    platforms TEXT[]
        CHECK (platforms IS NULL OR platforms <@ ARRAY['android', 'ios', 'jvm']),
    published BOOLEAN NOT NULL DEFAULT false,
    released_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    created_at TIMESTAMPTZ NOT NULL DEFAULT now(),
    updated_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

-- The history pages through published rows newest first.
CREATE INDEX IF NOT EXISTS idx_release_notes_published_released_at
    ON release_notes (released_at DESC)
    WHERE published;

CREATE OR REPLACE FUNCTION set_release_notes_updated_at()
RETURNS TRIGGER AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$ LANGUAGE plpgsql;

DROP TRIGGER IF EXISTS release_notes_set_updated_at ON release_notes;
CREATE TRIGGER release_notes_set_updated_at
    BEFORE UPDATE ON release_notes
    FOR EACH ROW
    EXECUTE FUNCTION set_release_notes_updated_at();

ALTER TABLE release_notes ENABLE ROW LEVEL SECURITY;

-- Signed-out users see the sheet too, so both roles can read published rows.
DROP POLICY IF EXISTS "Anyone can view published release notes" ON release_notes;
CREATE POLICY "Anyone can view published release notes" ON release_notes
    FOR SELECT TO anon, authenticated
    USING (published OR public.is_admin());

DROP POLICY IF EXISTS "Admins can insert release notes" ON release_notes;
CREATE POLICY "Admins can insert release notes" ON release_notes
    FOR INSERT TO authenticated
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "Admins can update release notes" ON release_notes;
CREATE POLICY "Admins can update release notes" ON release_notes
    FOR UPDATE TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "Admins can delete release notes" ON release_notes;
CREATE POLICY "Admins can delete release notes" ON release_notes
    FOR DELETE TO authenticated
    USING (public.is_admin());

GRANT SELECT ON release_notes TO anon, authenticated;
GRANT INSERT, UPDATE, DELETE ON release_notes TO authenticated;
