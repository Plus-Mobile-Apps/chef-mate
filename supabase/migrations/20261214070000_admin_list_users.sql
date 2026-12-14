-- Adds `admin_list_users`: the admin dashboard's Users section, a searchable,
-- paged list of every auth user with their current premium grant (if any), so
-- an admin can find someone and grant premium without knowing their uid.
--
-- auth.users is not readable through the API, hence SECURITY DEFINER; it
-- raises for non-admins (`is_admin()`, from the baseline) so the definer
-- rights never leak emails. Depends on premium_grants
-- (20261214064342_add_premium_grants.sql).
--
--   search      - matched case-insensitively against the email, or exactly
--                 against the uid. NULL or blank lists everyone.
--   page_size   - clamped to 1..200.
--   page_offset - rows to skip, for "Load more".
--
-- Each row carries `total_count` (all users matching `search`, ignoring the
-- page) so the dashboard can tell whether there is another page.
-- `premium_active` is judged by the server clock; `premium_expires_at` is the
-- latest-expiring active grant's expiry (NULL with premium_active = true means
-- a grant that never expires).

CREATE OR REPLACE FUNCTION public.admin_list_users(
    search TEXT DEFAULT NULL,
    page_size INT DEFAULT 50,
    page_offset INT DEFAULT 0
)
RETURNS TABLE (
    id UUID,
    email TEXT,
    is_anonymous BOOLEAN,
    created_at TIMESTAMPTZ,
    last_sign_in_at TIMESTAMPTZ,
    premium_active BOOLEAN,
    premium_expires_at TIMESTAMPTZ,
    total_count BIGINT
)
LANGUAGE plpgsql
STABLE
SECURITY DEFINER
SET search_path = public
AS $$
DECLARE
    trimmed TEXT := NULLIF(btrim(search), '');
    pattern TEXT;
BEGIN
    IF NOT public.is_admin() THEN
        RAISE EXCEPTION 'admin only' USING ERRCODE = '42501';
    END IF;
    -- Escape LIKE wildcards so "a_b" matches literally.
    pattern := '%' || replace(replace(replace(trimmed, '\', '\\'), '%', '\%'), '_', '\_') || '%';
    RETURN QUERY
        SELECT u.id,
               u.email::TEXT,
               COALESCE(u.is_anonymous, false),
               u.created_at,
               u.last_sign_in_at,
               g.user_id IS NOT NULL,
               g.expires_at,
               count(*) OVER ()
        FROM auth.users u
        LEFT JOIN LATERAL (
            SELECT pg.user_id, pg.expires_at
            FROM premium_grants pg
            WHERE pg.user_id = u.id
              AND pg.entitlement = 'premium'
              AND (pg.expires_at IS NULL OR pg.expires_at > now())
            ORDER BY pg.expires_at DESC NULLS FIRST
            LIMIT 1
        ) g ON true
        WHERE u.deleted_at IS NULL
          AND (
              trimmed IS NULL
              OR u.email ILIKE pattern
              OR u.id::TEXT = lower(trimmed)
          )
        ORDER BY u.created_at DESC, u.id
        LIMIT LEAST(GREATEST(COALESCE(page_size, 50), 1), 200)
        OFFSET GREATEST(COALESCE(page_offset, 0), 0);
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_users(TEXT, INT, INT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_list_users(TEXT, INT, INT) TO authenticated;
