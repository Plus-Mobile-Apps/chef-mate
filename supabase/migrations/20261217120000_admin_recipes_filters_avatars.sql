-- Follow-up to 20261217000000_admin_recipes.sql (already applied): adds
-- filters and owner avatars to the admin dashboard's Recipes section.
--
-- admin_list_recipes gains filter parameters and returns is_favorite +
-- owner_avatar_url; admin_get_recipe returns owner_avatar_url and falls back
-- to OAuth's full_name for owner_name. Both change their signature / result
-- columns, which CREATE OR REPLACE cannot do, so the old versions are dropped
-- first. Dropping the 3-arg admin_list_recipes also avoids an ambiguous
-- overload for PostgREST calls that pass only search/page_size/page_offset.
-- Both stay admin-only (`is_admin()`), as before.
--
-- admin_list_recipes:
--   search             - matched case-insensitively against the owner's email
--                        or the recipe title, or exactly against the owner's
--                        uid or the recipe id. NULL or blank lists everything.
--   public_filter      - true: public recipes only; false: private only;
--                        NULL: both.
--   photo_filter       - true: recipes with a photo only; false: without;
--                        NULL: both.
--   favorites_only     - only recipes the owner starred.
--   owner_premium_only - only recipes whose owner holds an active premium
--                        grant (store subscriptions are not visible here).
--   page_size          - clamped to 1..200.
--   page_offset        - rows to skip, for "Load more".
-- Owner name / avatar come from the auth user metadata the app writes
-- (`name` / `avatar_url`, falling back to OAuth's `full_name` / `picture`).
-- Each row carries `total_count` (all recipes matching, ignoring the page).

DROP FUNCTION IF EXISTS public.admin_list_recipes(TEXT, INT, INT);
DROP FUNCTION IF EXISTS public.admin_get_recipe(UUID);

CREATE OR REPLACE FUNCTION public.admin_list_recipes(
    search TEXT DEFAULT NULL,
    public_filter BOOLEAN DEFAULT NULL,
    photo_filter BOOLEAN DEFAULT NULL,
    favorites_only BOOLEAN DEFAULT false,
    owner_premium_only BOOLEAN DEFAULT false,
    page_size INT DEFAULT 50,
    page_offset INT DEFAULT 0
)
RETURNS TABLE (
    id UUID,
    title TEXT,
    image_url TEXT,
    is_public BOOLEAN,
    is_favorite BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    owner_id UUID,
    owner_email TEXT,
    owner_avatar_url TEXT,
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
        SELECT r.id,
               r.title,
               r.image_url,
               r.is_public,
               r.is_favorite,
               r.created_at,
               r.updated_at,
               r.owner_id,
               u.email::TEXT,
               COALESCE(
                   NULLIF(u.raw_user_meta_data ->> 'avatar_url', ''),
                   NULLIF(u.raw_user_meta_data ->> 'picture', '')
               )::TEXT,
               count(*) OVER ()
        FROM recipes r
        LEFT JOIN auth.users u ON u.id = r.owner_id
        WHERE (
                  trimmed IS NULL
                  OR u.email ILIKE pattern
                  OR r.title ILIKE pattern
                  OR r.owner_id::TEXT = lower(trimmed)
                  OR r.id::TEXT = lower(trimmed)
              )
          AND (public_filter IS NULL OR r.is_public = public_filter)
          AND (
                  photo_filter IS NULL
                  OR (NULLIF(btrim(r.image_url), '') IS NOT NULL) = photo_filter
              )
          AND (NOT COALESCE(favorites_only, false) OR r.is_favorite)
          AND (
                  NOT COALESCE(owner_premium_only, false)
                  OR EXISTS (
                      SELECT 1
                      FROM premium_grants pg
                      WHERE pg.user_id = r.owner_id
                        AND pg.entitlement = 'premium'
                        AND (pg.expires_at IS NULL OR pg.expires_at > now())
                  )
              )
        ORDER BY r.updated_at DESC, r.id
        LIMIT LEAST(GREATEST(COALESCE(page_size, 50), 1), 200)
        OFFSET GREATEST(COALESCE(page_offset, 0), 0);
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_recipes(TEXT, BOOLEAN, BOOLEAN, BOOLEAN, BOOLEAN, INT, INT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_list_recipes(TEXT, BOOLEAN, BOOLEAN, BOOLEAN, BOOLEAN, INT, INT) TO authenticated;

-- One recipe with its owner. Returns no row when the recipe does not exist.
-- `owner_recipe_count` counts every recipe the owner has, so the dashboard can
-- offer "see all N of their recipes".
CREATE OR REPLACE FUNCTION public.admin_get_recipe(p_recipe_id UUID)
RETURNS TABLE (
    id UUID,
    title TEXT,
    description TEXT,
    ingredients TEXT,
    directions TEXT,
    image_url TEXT,
    source_url TEXT,
    servings INT,
    prep_time INT,
    cook_time INT,
    total_time INT,
    calories INT,
    star_rating INT,
    is_favorite BOOLEAN,
    is_public BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    owner_id UUID,
    owner_email TEXT,
    owner_name TEXT,
    owner_avatar_url TEXT,
    owner_is_anonymous BOOLEAN,
    owner_created_at TIMESTAMPTZ,
    owner_last_sign_in_at TIMESTAMPTZ,
    owner_premium_active BOOLEAN,
    owner_premium_expires_at TIMESTAMPTZ,
    owner_recipe_count BIGINT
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
        SELECT r.id,
               r.title,
               r.description,
               r.ingredients,
               r.directions,
               r.image_url,
               r.source_url,
               r.servings,
               r.prep_time,
               r.cook_time,
               r.total_time,
               r.calories,
               r.star_rating,
               r.is_favorite,
               r.is_public,
               r.created_at,
               r.updated_at,
               r.owner_id,
               u.email::TEXT,
               COALESCE(
                   NULLIF(u.raw_user_meta_data ->> 'name', ''),
                   NULLIF(u.raw_user_meta_data ->> 'full_name', '')
               )::TEXT,
               COALESCE(
                   NULLIF(u.raw_user_meta_data ->> 'avatar_url', ''),
                   NULLIF(u.raw_user_meta_data ->> 'picture', '')
               )::TEXT,
               COALESCE(u.is_anonymous, false),
               u.created_at,
               u.last_sign_in_at,
               g.user_id IS NOT NULL,
               g.expires_at,
               (SELECT count(*) FROM recipes rc WHERE rc.owner_id = r.owner_id)
        FROM recipes r
        LEFT JOIN auth.users u ON u.id = r.owner_id
        LEFT JOIN LATERAL (
            SELECT pg.user_id, pg.expires_at
            FROM premium_grants pg
            WHERE pg.user_id = r.owner_id
              AND pg.entitlement = 'premium'
              AND (pg.expires_at IS NULL OR pg.expires_at > now())
            ORDER BY pg.expires_at DESC NULLS FIRST
            LIMIT 1
        ) g ON true
        WHERE r.id = p_recipe_id;
END;
$$;

REVOKE ALL ON FUNCTION public.admin_get_recipe(UUID) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_get_recipe(UUID) TO authenticated;
