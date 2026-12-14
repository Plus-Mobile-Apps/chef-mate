-- Adds `premium_grants`: admin-issued ChefMate Premium entitlements that sit
-- beside the store subscription. The client treats a user as premium when they
-- have a store entitlement OR an active grant here (see
-- client/subscription/impl), so admins can comp testers, support cases, and
-- friends from the admin dashboard without touching the App Store / Play.
--
--   user_id      - the Supabase auth user the grant is for (anonymous users
--                  included; look their uid up in the app's Developer Settings
--                  or the Supabase console).
--   entitlement  - which entitlement is granted. Only 'premium' today, named to
--                  match the RevenueCat entitlement so the two line up.
--   expires_at   - NULL for a grant that never expires; otherwise the grant is
--                  inactive from this instant on. Expired rows are kept as history.
--   reason       - free-text note on why the grant exists ("beta tester").
--   granted_by   - the admin who created it. Filled from auth.uid() by default.
--
-- Users may read only their own rows; every write is admin-only (`is_admin()`,
-- from 20260604_feature_flags_admin.sql). Revoking a grant deletes its row.

CREATE TABLE IF NOT EXISTS premium_grants (
    id UUID PRIMARY KEY DEFAULT gen_random_uuid(),
    user_id UUID NOT NULL REFERENCES auth.users(id) ON DELETE CASCADE,
    entitlement TEXT NOT NULL DEFAULT 'premium'
        CHECK (entitlement IN ('premium')),
    expires_at TIMESTAMPTZ,
    reason TEXT,
    granted_by UUID DEFAULT auth.uid() REFERENCES auth.users(id) ON DELETE SET NULL,
    created_at TIMESTAMPTZ NOT NULL DEFAULT now()
);

CREATE INDEX IF NOT EXISTS idx_premium_grants_user_id ON premium_grants (user_id);

ALTER TABLE premium_grants ENABLE ROW LEVEL SECURITY;

DROP POLICY IF EXISTS "Users can view their own premium grants" ON premium_grants;
CREATE POLICY "Users can view their own premium grants" ON premium_grants
    FOR SELECT TO authenticated
    USING (user_id = auth.uid() OR public.is_admin());

DROP POLICY IF EXISTS "Admins can insert premium grants" ON premium_grants;
CREATE POLICY "Admins can insert premium grants" ON premium_grants
    FOR INSERT TO authenticated
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "Admins can update premium grants" ON premium_grants;
CREATE POLICY "Admins can update premium grants" ON premium_grants
    FOR UPDATE TO authenticated
    USING (public.is_admin())
    WITH CHECK (public.is_admin());

DROP POLICY IF EXISTS "Admins can delete premium grants" ON premium_grants;
CREATE POLICY "Admins can delete premium grants" ON premium_grants
    FOR DELETE TO authenticated
    USING (public.is_admin());

GRANT SELECT, INSERT, UPDATE, DELETE ON premium_grants TO authenticated;

-- Whether the caller holds an active premium grant right now. The app calls
-- this rather than filtering rows itself so expiry is judged by the server
-- clock, not a device clock that may be wrong. SECURITY INVOKER: it reads
-- through the caller's own RLS, so it can only ever see the caller's rows.
-- The ai-chat edge function can call it the same way (with the user's JWT)
-- once premium is enforced server-side.
CREATE OR REPLACE FUNCTION public.has_active_premium_grant()
RETURNS BOOLEAN
LANGUAGE sql
STABLE
SECURITY INVOKER
SET search_path = public
AS $$
    SELECT EXISTS (
        SELECT 1
        FROM premium_grants
        WHERE user_id = auth.uid()
          AND entitlement = 'premium'
          AND (expires_at IS NULL OR expires_at > now())
    );
$$;

GRANT EXECUTE ON FUNCTION public.has_active_premium_grant() TO authenticated;

-- Admin dashboard listing: every grant with the grantee's and granter's email
-- (auth.users is not readable through the API, hence SECURITY DEFINER). Raises
-- for non-admins so the definer rights never leak emails.
CREATE OR REPLACE FUNCTION public.admin_list_premium_grants()
RETURNS TABLE (
    id UUID,
    user_id UUID,
    user_email TEXT,
    entitlement TEXT,
    expires_at TIMESTAMPTZ,
    reason TEXT,
    granted_by_email TEXT,
    created_at TIMESTAMPTZ
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'admin only' USING ERRCODE = '42501';
    END IF;
    RETURN QUERY
        SELECT g.id,
               g.user_id,
               u.email::TEXT,
               g.entitlement,
               g.expires_at,
               g.reason,
               gb.email::TEXT,
               g.created_at
        FROM premium_grants g
        LEFT JOIN auth.users u ON u.id = g.user_id
        LEFT JOIN auth.users gb ON gb.id = g.granted_by
        ORDER BY g.created_at DESC;
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_premium_grants() FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_list_premium_grants() TO authenticated;

-- Resolves what an admin typed into the grant form - an email address or a
-- user uuid - to an existing auth user id. Returns NULL when nobody matches.
-- Admin-only for the same reason as above: it can confirm whether an email has
-- an account.
CREATE OR REPLACE FUNCTION public.admin_resolve_user(identifier TEXT)
RETURNS UUID
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    trimmed TEXT := btrim(identifier);
    found UUID;
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'admin only' USING ERRCODE = '42501';
    END IF;
    IF trimmed ~* '^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$' THEN
        SELECT u.id INTO found FROM auth.users u WHERE u.id = trimmed::UUID;
    ELSE
        SELECT u.id INTO found FROM auth.users u WHERE lower(u.email) = lower(trimmed) LIMIT 1;
    END IF;
    RETURN found;
END;
$$;

REVOKE ALL ON FUNCTION public.admin_resolve_user(TEXT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_resolve_user(TEXT) TO authenticated;
