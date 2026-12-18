-- Adds the admin dashboard's Recipes section: browse anyone's recipes and see
-- who owns each one.
--
--   admin_list_recipes - a searchable, paged list of every recipe with its
--                        owner's email.
--   admin_get_recipe   - one recipe in full (ingredients, directions, …) plus
--                        its owner's account info and premium status.
--
-- recipes RLS only lets a user see their own / shared / public rows, and
-- auth.users is not readable through the API, hence SECURITY DEFINER. Both
-- raise for non-admins (`is_admin()`, from the baseline) so the definer rights
-- never leak another user's recipes or email. Depends on premium_grants
-- (20261214064342_add_premium_grants.sql).
--
-- admin_list_recipes:
--   search      - matched case-insensitively against the owner's email or the
--                 recipe title, or exactly against the owner's uid or the
--                 recipe id. NULL or blank lists every recipe.
--   page_size   - clamped to 1..200.
--   page_offset - rows to skip, for "Load more".
-- Each row carries `total_count` (all recipes matching `search`, ignoring the
-- page) so the dashboard can tell whether there is another page.

CREATE OR REPLACE FUNCTION public.admin_list_recipes(
    search TEXT DEFAULT NULL,
    page_size INT DEFAULT 50,
    page_offset INT DEFAULT 0
)
RETURNS TABLE (
    id UUID,
    title TEXT,
    image_url TEXT,
    is_public BOOLEAN,
    created_at TIMESTAMPTZ,
    updated_at TIMESTAMPTZ,
    owner_id UUID,
    owner_email TEXT,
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
               r.created_at,
               r.updated_at,
               r.owner_id,
               u.email::TEXT,
               count(*) OVER ()
        FROM recipes r
        LEFT JOIN auth.users u ON u.id = r.owner_id
        WHERE trimmed IS NULL
           OR u.email ILIKE pattern
           OR r.title ILIKE pattern
           OR r.owner_id::TEXT = lower(trimmed)
           OR r.id::TEXT = lower(trimmed)
        ORDER BY r.updated_at DESC, r.id
        LIMIT LEAST(GREATEST(COALESCE(page_size, 50), 1), 200)
        OFFSET GREATEST(COALESCE(page_offset, 0), 0);
END;
$$;

REVOKE ALL ON FUNCTION public.admin_list_recipes(TEXT, INT, INT) FROM PUBLIC, anon;
GRANT EXECUTE ON FUNCTION public.admin_list_recipes(TEXT, INT, INT) TO authenticated;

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
               (u.raw_user_meta_data ->> 'name')::TEXT,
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
