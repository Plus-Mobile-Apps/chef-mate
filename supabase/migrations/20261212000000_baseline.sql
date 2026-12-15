


SET statement_timeout = 0;
SET lock_timeout = 0;
SET idle_in_transaction_session_timeout = 0;
SET client_encoding = 'UTF8';
SET standard_conforming_strings = on;
SELECT pg_catalog.set_config('search_path', '', false);
SET check_function_bodies = false;
SET xmloption = content;
SET client_min_messages = warning;
SET row_security = off;


COMMENT ON SCHEMA "public" IS 'standard public schema';



CREATE EXTENSION IF NOT EXISTS "pg_net" WITH SCHEMA "public";






CREATE EXTENSION IF NOT EXISTS "pg_stat_statements" WITH SCHEMA "extensions";






CREATE EXTENSION IF NOT EXISTS "pgcrypto" WITH SCHEMA "extensions";






CREATE EXTENSION IF NOT EXISTS "supabase_vault" WITH SCHEMA "vault";






CREATE EXTENSION IF NOT EXISTS "uuid-ossp" WITH SCHEMA "extensions";






CREATE TYPE "public"."family_role" AS ENUM (
    'owner',
    'admin',
    'member'
);


ALTER TYPE "public"."family_role" OWNER TO "postgres";


CREATE TYPE "public"."recipe_book_role" AS ENUM (
    'owner',
    'editor',
    'viewer'
);


ALTER TYPE "public"."recipe_book_role" OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."auto_add_grocery_list_owner"() RETURNS "trigger"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
BEGIN
  INSERT INTO grocery_list_members (list_id, user_id, role, invited_email, status)
  SELECT NEW.id, NEW.owner_id, 'owner',
    COALESCE((SELECT email FROM auth.users WHERE id = NEW.owner_id), ''),
    'accepted'
  WHERE NEW.owner_id IS NOT NULL AND NEW.family_id IS NULL;
  RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."auto_add_grocery_list_owner"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_access_grocery_list"("p_list_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT EXISTS (
    SELECT 1 FROM grocery_lists l
    WHERE l.id = p_list_id
      AND CASE WHEN l.family_id IS NOT NULL THEN is_family_member(l.family_id)
               ELSE l.owner_id = auth.uid() END
  ) OR EXISTS (
    SELECT 1 FROM grocery_list_members m
    JOIN grocery_lists l ON l.id = m.list_id
    WHERE m.list_id = p_list_id
      AND l.family_id IS NULL
      AND m.user_id = auth.uid()
      AND m.status = 'accepted'
  );
$$;


ALTER FUNCTION "public"."can_access_grocery_list"("p_list_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_access_recipe"("p_recipe_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT can_access_recipe_via_book(p_recipe_id)
        OR can_access_recipe_via_family_meal(p_recipe_id);
$$;


ALTER FUNCTION "public"."can_access_recipe"("p_recipe_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_access_recipe_book"("p_book_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM recipe_books b
        WHERE b.id = p_book_id
          AND CASE WHEN b.family_id IS NOT NULL THEN is_family_member(b.family_id)
                   ELSE b.owner_id = auth.uid() END
    ) OR EXISTS (
        SELECT 1 FROM recipe_book_members m
        JOIN recipe_books b ON b.id = m.recipe_book_id
        WHERE m.recipe_book_id = p_book_id
          AND b.family_id IS NULL
          AND m.user_id = auth.uid()
          AND m.status = 'accepted'
    );
$$;


ALTER FUNCTION "public"."can_access_recipe_book"("p_book_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_access_recipe_via_book"("p_recipe_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM recipe_book_recipes rbr
        WHERE rbr.recipe_id = p_recipe_id
          AND can_access_recipe_book(rbr.recipe_book_id)
    );
$$;


ALTER FUNCTION "public"."can_access_recipe_via_book"("p_recipe_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_access_recipe_via_family_meal"("p_recipe_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM meal_plans mp
        WHERE mp.recipe_id = p_recipe_id
          AND mp.family_id IS NOT NULL
          AND is_family_member(mp.family_id)
    );
$$;


ALTER FUNCTION "public"."can_access_recipe_via_family_meal"("p_recipe_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_edit_grocery_list"("p_list_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT EXISTS (
    SELECT 1 FROM grocery_lists l
    WHERE l.id = p_list_id
      AND CASE WHEN l.family_id IS NOT NULL THEN is_family_member(l.family_id)
               ELSE l.owner_id = auth.uid() END
  ) OR EXISTS (
    SELECT 1 FROM grocery_list_members m
    JOIN grocery_lists l ON l.id = m.list_id
    WHERE m.list_id = p_list_id
      AND l.family_id IS NULL
      AND m.user_id = auth.uid()
      AND m.status = 'accepted'
      AND m.role IN ('owner', 'editor')
  );
$$;


ALTER FUNCTION "public"."can_edit_grocery_list"("p_list_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_edit_recipe"("p_recipe_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM recipe_book_recipes rbr
        JOIN recipe_books b ON b.id = rbr.recipe_book_id
        WHERE rbr.recipe_id = p_recipe_id
          AND b.family_id IS NULL
          AND can_edit_recipe_book(rbr.recipe_book_id)
    );
$$;


ALTER FUNCTION "public"."can_edit_recipe"("p_recipe_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_edit_recipe_book"("p_book_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM recipe_books b
        WHERE b.id = p_book_id
          AND CASE WHEN b.family_id IS NOT NULL THEN is_family_member(b.family_id)
                   ELSE b.owner_id = auth.uid() END
    ) OR EXISTS (
        SELECT 1 FROM recipe_book_members m
        JOIN recipe_books b ON b.id = m.recipe_book_id
        WHERE m.recipe_book_id = p_book_id
          AND b.family_id IS NULL
          AND m.user_id = auth.uid()
          AND m.status = 'accepted'
          AND m.role IN ('owner', 'editor')
    );
$$;


ALTER FUNCTION "public"."can_edit_recipe_book"("p_book_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."can_plan_recipe"("p_recipe_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (SELECT 1 FROM recipes r WHERE r.id = p_recipe_id AND r.owner_id = auth.uid())
        OR can_access_recipe(p_recipe_id);
$$;


ALTER FUNCTION "public"."can_plan_recipe"("p_recipe_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."create_family"("p_name" "text") RETURNS "uuid"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_family_id uuid;
    v_email text := current_user_email();
BEGIN
    IF auth.uid() IS NULL OR v_email IS NULL OR v_email = '' THEN
        PERFORM family_forbidden('a signed-in account is required');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;

    INSERT INTO families (name, owner_id) VALUES (trim(p_name), auth.uid())
    RETURNING id INTO v_family_id;

    INSERT INTO family_members (family_id, user_id, invited_email, role, status, invited_by)
    VALUES (v_family_id, auth.uid(), v_email, 'owner', 'accepted', auth.uid());

    RETURN v_family_id;
END;
$$;


ALTER FUNCTION "public"."create_family"("p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."create_family_grocery_list"("p_family_id" "uuid", "p_name" "text") RETURNS "uuid"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_id uuid;
BEGIN
    IF NOT is_family_admin(p_family_id) THEN
        PERFORM family_forbidden('only owners and admins can create family grocery lists');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;
    INSERT INTO grocery_lists (name, owner_id, family_id)
    VALUES (trim(p_name), auth.uid(), p_family_id)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$;


ALTER FUNCTION "public"."create_family_grocery_list"("p_family_id" "uuid", "p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."create_family_recipe_book"("p_family_id" "uuid", "p_name" "text") RETURNS "uuid"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_id uuid;
BEGIN
    IF NOT is_family_admin(p_family_id) THEN
        PERFORM family_forbidden('only owners and admins can create family recipe books');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;
    INSERT INTO recipe_books (name, owner_id, family_id, is_default)
    VALUES (trim(p_name), auth.uid(), p_family_id, false)
    RETURNING id INTO v_id;
    RETURN v_id;
END;
$$;


ALTER FUNCTION "public"."create_family_recipe_book"("p_family_id" "uuid", "p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."current_user_email"() RETURNS "text"
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT email FROM auth.users WHERE id = auth.uid();
$$;


ALTER FUNCTION "public"."current_user_email"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."delete_family"("p_family_id" "uuid") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
BEGIN
    IF family_role_of(p_family_id) IS DISTINCT FROM 'owner' THEN
        PERFORM family_forbidden('only the owner can delete a family');
    END IF;
    DELETE FROM families WHERE id = p_family_id;
END;
$$;


ALTER FUNCTION "public"."delete_family"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."delete_family_grocery_list"("p_list_id" "uuid") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_family_id uuid := (SELECT family_id FROM grocery_lists WHERE id = p_list_id);
BEGIN
    IF v_family_id IS NULL OR NOT is_family_admin(v_family_id) THEN
        PERFORM family_forbidden('only owners and admins can delete family grocery lists');
    END IF;
    DELETE FROM grocery_lists WHERE id = p_list_id;
END;
$$;


ALTER FUNCTION "public"."delete_family_grocery_list"("p_list_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."delete_family_recipe_book"("p_book_id" "uuid") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_family_id uuid := (SELECT family_id FROM recipe_books WHERE id = p_book_id);
BEGIN
    IF v_family_id IS NULL OR NOT is_family_admin(v_family_id) THEN
        PERFORM family_forbidden('only owners and admins can delete family recipe books');
    END IF;
    DELETE FROM recipe_books WHERE id = p_book_id;
END;
$$;


ALTER FUNCTION "public"."delete_family_recipe_book"("p_book_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."family_forbidden"("p_reason" "text") RETURNS "void"
    LANGUAGE "plpgsql"
    AS $$
BEGIN
    RAISE EXCEPTION 'family: %', p_reason USING ERRCODE = '42501';
END;
$$;


ALTER FUNCTION "public"."family_forbidden"("p_reason" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."family_grocery_lists"("p_family_id" "uuid") RETURNS TABLE("id" "uuid", "name" "text", "item_count" integer)
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT l.id, l.name::text,
           (SELECT count(*)::integer FROM grocery_items i WHERE i.list_id = l.id)
    FROM grocery_lists l
    WHERE l.family_id = p_family_id AND is_family_member(p_family_id)
    ORDER BY l.created_at, l.id;
$$;


ALTER FUNCTION "public"."family_grocery_lists"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."family_member_list"("p_family_id" "uuid") RETURNS TABLE("member_id" "uuid", "email" "text", "name" "text", "avatar_url" "text", "role" "text", "status" "text", "is_self" boolean)
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT m.id,
           coalesce(u.email::text, m.invited_email),
           (u.raw_user_meta_data ->> 'name')::text,
           (u.raw_user_meta_data ->> 'avatar_url')::text,
           m.role::text,
           m.status,
           m.user_id IS NOT DISTINCT FROM auth.uid() AND m.user_id IS NOT NULL
    FROM family_members m
    LEFT JOIN auth.users u ON u.id = m.user_id
    WHERE m.family_id = p_family_id AND is_family_member(p_family_id)
    ORDER BY
        CASE m.role WHEN 'owner' THEN 0 WHEN 'admin' THEN 1 ELSE 2 END,
        (m.status = 'accepted') DESC,
        lower(coalesce(u.email::text, m.invited_email));
$$;


ALTER FUNCTION "public"."family_member_list"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."family_recipe_books"("p_family_id" "uuid") RETURNS TABLE("id" "uuid", "name" "text", "recipe_count" integer)
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT b.id, b.name::text,
           (SELECT count(*)::integer FROM recipe_book_recipes rbr WHERE rbr.recipe_book_id = b.id)
    FROM recipe_books b
    WHERE b.family_id = p_family_id AND is_family_member(p_family_id)
    ORDER BY b.created_at, b.id;
$$;


ALTER FUNCTION "public"."family_recipe_books"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."family_role_of"("p_family_id" "uuid") RETURNS "public"."family_role"
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT m.role FROM family_members m
    WHERE m.family_id = p_family_id AND m.user_id = auth.uid() AND m.status = 'accepted'
    LIMIT 1;
$$;


ALTER FUNCTION "public"."family_role_of"("p_family_id" "uuid") OWNER TO "postgres";

SET default_tablespace = '';

SET default_table_access_method = "heap";


CREATE TABLE IF NOT EXISTS "public"."recipes" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "title" "text" NOT NULL,
    "description" "text",
    "ingredients" "text",
    "directions" "text",
    "image_url" "text",
    "source_url" "text",
    "servings" integer,
    "prep_time" integer,
    "cook_time" integer,
    "total_time" integer,
    "calories" integer,
    "star_rating" integer,
    "is_favorite" boolean DEFAULT false NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "client_id" "text",
    "is_public" boolean DEFAULT false NOT NULL
);


ALTER TABLE "public"."recipes" OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."get_accessible_recipes"() RETURNS SETOF "public"."recipes"
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT r.*
    FROM recipes r
    WHERE r.owner_id = auth.uid()
       OR can_access_recipe(r.id);
$$;


ALTER FUNCTION "public"."get_accessible_recipes"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."grocery_list_collaborators"("p_list_id" "uuid") RETURNS TABLE("member_id" "uuid", "email" "text", "name" "text", "role" "text", "status" "text", "is_owner" boolean, "avatar_url" "text")
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT c.member_id, c.email, c.name, c.role, c.status, c.is_owner, c.avatar_url
  FROM (
    SELECT NULL::uuid AS member_id, u.email::text AS email,
           (u.raw_user_meta_data ->> 'name')::text AS name,
           'owner'::text AS role, 'accepted'::text AS status, true AS is_owner,
           (u.raw_user_meta_data ->> 'avatar_url')::text AS avatar_url
    FROM grocery_lists l
    JOIN auth.users u ON u.id = l.owner_id
    WHERE l.id = p_list_id AND can_access_grocery_list(p_list_id)
    UNION ALL
    SELECT m.id, m.invited_email, (mu.raw_user_meta_data ->> 'name')::text,
           m.role::text, m.status::text, false,
           (mu.raw_user_meta_data ->> 'avatar_url')::text
    FROM grocery_list_members m
    LEFT JOIN auth.users mu ON mu.id = m.user_id
    JOIN grocery_lists l ON l.id = m.list_id
    WHERE m.list_id = p_list_id
      AND can_access_grocery_list(p_list_id)
      AND NOT (m.role = 'owner' AND m.user_id = l.owner_id)
  ) c
  ORDER BY c.is_owner DESC, (c.status = 'accepted') DESC, c.email ASC;
$$;


ALTER FUNCTION "public"."grocery_list_collaborators"("p_list_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."grocery_list_pending_invites"() RETURNS TABLE("member_id" "uuid", "list_id" "uuid", "list_name" "text", "role" "text", "status" "text")
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT m.id, m.list_id, l.name::text, m.role::text, m.status::text
  FROM grocery_list_members m
  JOIN grocery_lists l ON l.id = m.list_id
  WHERE m.status = 'pending'
    AND lower(m.invited_email) = lower(current_user_email())
  ORDER BY l.name ASC, m.created_at ASC;
$$;


ALTER FUNCTION "public"."grocery_list_pending_invites"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."invite_email_config"("p_name" "text") RETURNS "text"
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public', 'vault'
    AS $$
  SELECT decrypted_secret FROM vault.decrypted_secrets WHERE name = p_name LIMIT 1;
$$;


ALTER FUNCTION "public"."invite_email_config"("p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."invite_family_member"("p_family_id" "uuid", "p_email" "text", "p_role" "text") RETURNS "uuid"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_actor family_role := family_role_of(p_family_id);
    v_role family_role;
    v_email text := lower(trim(p_email));
    v_existing family_members%ROWTYPE;
    v_id uuid;
BEGIN
    IF v_actor IS NULL OR v_actor = 'member' THEN
        PERFORM family_forbidden('only owners and admins can invite');
    END IF;
    IF p_role NOT IN ('admin', 'member') THEN
        RAISE EXCEPTION 'family: invalid role %', p_role USING ERRCODE = '22023';
    END IF;
    v_role := p_role::family_role;
    IF v_role = 'admin' AND v_actor <> 'owner' THEN
        PERFORM family_forbidden('only the owner can invite admins');
    END IF;
    IF v_email IS NULL OR v_email = '' OR position('@' in v_email) = 0 THEN
        RAISE EXCEPTION 'family: invalid email' USING ERRCODE = '22023';
    END IF;

    SELECT * INTO v_existing FROM family_members
    WHERE family_id = p_family_id AND lower(invited_email) = v_email;

    IF FOUND THEN
        IF v_existing.status <> 'rejected' THEN
            RAISE EXCEPTION 'family: % is already invited or a member', v_email
                USING ERRCODE = '23505';
        END IF;
        UPDATE family_members
        SET status = 'pending', role = v_role, user_id = NULL, invited_by = auth.uid(),
            updated_at = now()
        WHERE id = v_existing.id
        RETURNING id INTO v_id;
    ELSE
        INSERT INTO family_members (family_id, invited_email, role, status, invited_by)
        VALUES (p_family_id, v_email, v_role, 'pending', auth.uid())
        RETURNING id INTO v_id;
    END IF;
    RETURN v_id;
END;
$$;


ALTER FUNCTION "public"."invite_family_member"("p_family_id" "uuid", "p_email" "text", "p_role" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."is_admin"() RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  select exists (select 1 from admins where user_id = auth.uid());
$$;


ALTER FUNCTION "public"."is_admin"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."is_family_admin"("p_family_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT coalesce(family_role_of(p_family_id) IN ('owner', 'admin'), false);
$$;


ALTER FUNCTION "public"."is_family_admin"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."is_family_member"("p_family_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT family_role_of(p_family_id) IS NOT NULL;
$$;


ALTER FUNCTION "public"."is_family_member"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."is_grocery_list_owner"("p_list_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
  SELECT EXISTS (
    SELECT 1 FROM grocery_lists l
    WHERE l.id = p_list_id AND l.owner_id = auth.uid() AND l.family_id IS NULL
  );
$$;


ALTER FUNCTION "public"."is_grocery_list_owner"("p_list_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."is_recipe_book_owner"("p_book_id" "uuid") RETURNS boolean
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT EXISTS (
        SELECT 1 FROM recipe_books b
        WHERE b.id = p_book_id AND b.owner_id = auth.uid() AND b.family_id IS NULL
    );
$$;


ALTER FUNCTION "public"."is_recipe_book_owner"("p_book_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."leave_family"("p_family_id" "uuid") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_actor family_role := family_role_of(p_family_id);
BEGIN
    IF v_actor IS NULL THEN
        RETURN;
    END IF;
    IF v_actor = 'owner' THEN
        PERFORM family_forbidden('the owner can''t leave; delete the family instead');
    END IF;
    DELETE FROM family_members
    WHERE family_id = p_family_id AND user_id = auth.uid();
END;
$$;


ALTER FUNCTION "public"."leave_family"("p_family_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."migrate_pending_grocery_invitations"() RETURNS "trigger"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
BEGIN
  UPDATE public.grocery_list_members
  SET user_id = NEW.id
  WHERE invited_email = NEW.email AND user_id IS NULL;

  RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."migrate_pending_grocery_invitations"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."my_families"() RETURNS TABLE("id" "uuid", "name" "text", "my_role" "text", "member_count" integer)
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT f.id, f.name, m.role::text,
           (SELECT count(*)::integer FROM family_members c
            WHERE c.family_id = f.id AND c.status = 'accepted')
    FROM families f
    JOIN family_members m ON m.family_id = f.id
    WHERE m.user_id = auth.uid() AND m.status = 'accepted'
    ORDER BY lower(f.name), f.created_at;
$$;


ALTER FUNCTION "public"."my_families"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."my_pending_family_invites"() RETURNS TABLE("member_id" "uuid", "family_id" "uuid", "family_name" "text", "role" "text")
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    SELECT m.id, f.id, f.name, m.role::text
    FROM family_members m
    JOIN families f ON f.id = m.family_id
    WHERE m.status = 'pending'
      AND lower(m.invited_email) = lower(current_user_email())
    ORDER BY m.created_at;
$$;


ALTER FUNCTION "public"."my_pending_family_invites"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."notify_family_invite_email"() RETURNS "trigger"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
  v_base_url text := invite_email_config('project_url');
  v_secret text := invite_email_config('invite_hook_secret');
BEGIN
  IF NEW.status <> 'pending' OR NEW.user_id IS NOT NULL THEN
    RETURN NEW;
  END IF;

  -- A re-invite after a decline is an UPDATE; anything else that touches an already-pending row
  -- is not a new invite and must not mail again.
  IF TG_OP = 'UPDATE' AND OLD.status = 'pending' THEN
    RETURN NEW;
  END IF;

  -- Missing config: skip the email rather than failing the invite. See the 20260707 migration.
  IF v_base_url IS NULL OR v_secret IS NULL THEN
    RETURN NEW;
  END IF;

  -- Async, exactly as the other kinds: a slow or failing send never blocks the invite.
  PERFORM net.http_post(
    url := rtrim(v_base_url, '/') || '/functions/v1/send-invite-email',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || v_secret
    ),
    body := jsonb_build_object(
      'kind', 'family',
      'memberId', NEW.id,
      'parentId', NEW.family_id,
      'invitedEmail', NEW.invited_email,
      'invitedBy', NEW.invited_by,
      'role', NEW.role
    )
  );

  RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."notify_family_invite_email"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."notify_invite_email"() RETURNS "trigger"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
  v_kind text := TG_ARGV[0];
  v_base_url text := invite_email_config('project_url');
  v_secret text := invite_email_config('invite_hook_secret');
  v_parent_id uuid;
  v_invited_by uuid;
BEGIN
  -- Only a genuine new invite: pending, not yet linked to a user (skips the accepted owner
  -- auto-row and any pre-linked self-add).
  IF NEW.status <> 'pending' OR NEW.user_id IS NOT NULL THEN
    RETURN NEW;
  END IF;

  -- Missing config: don't fail the invite insert — just skip the email. (Comment in the header
  -- explains the required vault.create_secret calls.)
  IF v_base_url IS NULL OR v_secret IS NULL THEN
    RETURN NEW;
  END IF;

  IF v_kind = 'grocery' THEN
    v_parent_id := NEW.list_id;
    v_invited_by := NEW.invited_by;
  ELSE
    v_parent_id := NEW.recipe_book_id;
    v_invited_by := NULL;
  END IF;

  -- Async: net.http_post queues into net.http_request_queue and returns immediately, so a slow or
  -- failing email never blocks or rolls back the invite insert. Delivery/errors land in
  -- net._http_response.
  PERFORM net.http_post(
    url := rtrim(v_base_url, '/') || '/functions/v1/send-invite-email',
    headers := jsonb_build_object(
      'Content-Type', 'application/json',
      'Authorization', 'Bearer ' || v_secret
    ),
    body := jsonb_build_object(
      'kind', v_kind,
      'memberId', NEW.id,
      'parentId', v_parent_id,
      'invitedEmail', NEW.invited_email,
      'invitedBy', v_invited_by,
      'role', NEW.role
    )
  );

  RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."notify_invite_email"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."recipe_book_collaborators"("p_book_id" "uuid") RETURNS TABLE("member_id" "uuid", "email" "text", "name" "text", "role" "text", "status" "text", "is_owner" boolean, "avatar_url" "text")
    LANGUAGE "sql" STABLE SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
    -- Sort outside the UNION: a set-operation ORDER BY can't use column expressions, only the
    -- union's output columns, so wrap it and order the combined result here. name + avatar_url come
    -- from each user's metadata; pending invites have no account yet so both are null.
    SELECT c.member_id, c.email, c.name, c.role, c.status, c.is_owner, c.avatar_url
    FROM (
        SELECT NULL::uuid AS member_id, u.email::text AS email,
               (u.raw_user_meta_data ->> 'name')::text AS name,
               'owner'::text AS role, 'accepted'::text AS status, true AS is_owner,
               (u.raw_user_meta_data ->> 'avatar_url')::text AS avatar_url
        FROM recipe_books b
        JOIN auth.users u ON u.id = b.owner_id
        WHERE b.id = p_book_id AND can_access_recipe_book(p_book_id)
        UNION ALL
        SELECT m.id, m.invited_email, (mu.raw_user_meta_data ->> 'name')::text,
               m.role::text, m.status, false,
               (mu.raw_user_meta_data ->> 'avatar_url')::text
        FROM recipe_book_members m
        LEFT JOIN auth.users mu ON mu.id = m.user_id
        WHERE m.recipe_book_id = p_book_id AND can_access_recipe_book(p_book_id)
    ) c
    ORDER BY c.is_owner DESC, (c.status = 'accepted') DESC, c.email ASC;
$$;


ALTER FUNCTION "public"."recipe_book_collaborators"("p_book_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."remove_family_member"("p_member_id" "uuid") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_target family_members%ROWTYPE;
    v_actor family_role;
BEGIN
    SELECT * INTO v_target FROM family_members WHERE id = p_member_id;
    IF NOT FOUND THEN
        RETURN;
    END IF;
    v_actor := family_role_of(v_target.family_id);

    IF v_target.role = 'owner' THEN
        PERFORM family_forbidden('the owner can''t be removed');
    ELSIF v_target.user_id IS NOT NULL AND v_target.user_id = auth.uid() THEN
        PERFORM family_forbidden('use leave_family to leave');
    ELSIF v_target.role = 'admin' AND v_actor IS DISTINCT FROM 'owner' THEN
        PERFORM family_forbidden('only the owner can remove an admin');
    ELSIF v_target.role = 'member' AND (v_actor IS NULL OR v_actor = 'member') THEN
        PERFORM family_forbidden('only owners and admins can remove members');
    END IF;

    DELETE FROM family_members WHERE id = p_member_id;
END;
$$;


ALTER FUNCTION "public"."remove_family_member"("p_member_id" "uuid") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."rename_family"("p_family_id" "uuid", "p_name" "text") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
BEGIN
    IF NOT is_family_admin(p_family_id) THEN
        PERFORM family_forbidden('only owners and admins can rename a family');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;
    UPDATE families SET name = trim(p_name), updated_at = now() WHERE id = p_family_id;
END;
$$;


ALTER FUNCTION "public"."rename_family"("p_family_id" "uuid", "p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."rename_family_grocery_list"("p_list_id" "uuid", "p_name" "text") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_family_id uuid := (SELECT family_id FROM grocery_lists WHERE id = p_list_id);
BEGIN
    IF v_family_id IS NULL OR NOT is_family_admin(v_family_id) THEN
        PERFORM family_forbidden('only owners and admins can rename family grocery lists');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;
    UPDATE grocery_lists SET name = trim(p_name), updated_at = now() WHERE id = p_list_id;
END;
$$;


ALTER FUNCTION "public"."rename_family_grocery_list"("p_list_id" "uuid", "p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."rename_family_recipe_book"("p_book_id" "uuid", "p_name" "text") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_family_id uuid := (SELECT family_id FROM recipe_books WHERE id = p_book_id);
BEGIN
    IF v_family_id IS NULL OR NOT is_family_admin(v_family_id) THEN
        PERFORM family_forbidden('only owners and admins can rename family recipe books');
    END IF;
    IF p_name IS NULL OR length(trim(p_name)) = 0 THEN
        RAISE EXCEPTION 'family: name is required' USING ERRCODE = '22023';
    END IF;
    UPDATE recipe_books SET name = trim(p_name), updated_at = now() WHERE id = p_book_id;
END;
$$;


ALTER FUNCTION "public"."rename_family_recipe_book"("p_book_id" "uuid", "p_name" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."respond_family_invite"("p_member_id" "uuid", "p_accept" boolean) RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_target family_members%ROWTYPE;
BEGIN
    SELECT * INTO v_target FROM family_members WHERE id = p_member_id;
    IF NOT FOUND
        OR v_target.status <> 'pending'
        OR lower(v_target.invited_email) IS DISTINCT FROM lower(current_user_email()) THEN
        PERFORM family_forbidden('no pending invite for this account');
    END IF;

    IF p_accept THEN
        UPDATE family_members
        SET status = 'accepted', user_id = auth.uid(), updated_at = now()
        WHERE id = p_member_id;
    ELSE
        UPDATE family_members SET status = 'rejected', updated_at = now()
        WHERE id = p_member_id;
    END IF;
END;
$$;


ALTER FUNCTION "public"."respond_family_invite"("p_member_id" "uuid", "p_accept" boolean) OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."set_family_member_role"("p_member_id" "uuid", "p_role" "text") RETURNS "void"
    LANGUAGE "plpgsql" SECURITY DEFINER
    SET "search_path" TO 'public'
    AS $$
DECLARE
    v_target family_members%ROWTYPE;
BEGIN
    SELECT * INTO v_target FROM family_members WHERE id = p_member_id;
    IF NOT FOUND THEN
        RAISE EXCEPTION 'family: member not found' USING ERRCODE = 'P0002';
    END IF;
    IF family_role_of(v_target.family_id) IS DISTINCT FROM 'owner' THEN
        PERFORM family_forbidden('only the owner can change roles');
    END IF;
    IF v_target.role = 'owner' THEN
        PERFORM family_forbidden('the owner''s role can''t be changed');
    END IF;
    IF p_role NOT IN ('admin', 'member') THEN
        RAISE EXCEPTION 'family: invalid role %', p_role USING ERRCODE = '22023';
    END IF;
    UPDATE family_members SET role = p_role::family_role, updated_at = now()
    WHERE id = p_member_id;
END;
$$;


ALTER FUNCTION "public"."set_family_member_role"("p_member_id" "uuid", "p_role" "text") OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."set_feature_flags_updated_at"() RETURNS "trigger"
    LANGUAGE "plpgsql"
    AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."set_feature_flags_updated_at"() OWNER TO "postgres";


CREATE OR REPLACE FUNCTION "public"."set_release_notes_updated_at"() RETURNS "trigger"
    LANGUAGE "plpgsql"
    AS $$
BEGIN
    NEW.updated_at = now();
    RETURN NEW;
END;
$$;


ALTER FUNCTION "public"."set_release_notes_updated_at"() OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."admins" (
    "user_id" "uuid" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."admins" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."browser_bookmarks" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "url" "text" NOT NULL,
    "title" "text" NOT NULL,
    "client_id" "text",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."browser_bookmarks" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."categories" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "name" "text" NOT NULL,
    "builtin_id" "text",
    "client_id" "text",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."categories" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."families" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "name" "text" NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    CONSTRAINT "families_name_check" CHECK (("length"(TRIM(BOTH FROM "name")) > 0))
);


ALTER TABLE "public"."families" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."family_members" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "family_id" "uuid" NOT NULL,
    "user_id" "uuid",
    "invited_email" "text" NOT NULL,
    "role" "public"."family_role" DEFAULT 'member'::"public"."family_role" NOT NULL,
    "status" "text" DEFAULT 'pending'::"text" NOT NULL,
    "invited_by" "uuid",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    CONSTRAINT "family_members_status_check" CHECK (("status" = ANY (ARRAY['pending'::"text", 'accepted'::"text", 'rejected'::"text"])))
);


ALTER TABLE "public"."family_members" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."feature_flags" (
    "key" "text" NOT NULL,
    "value_type" "text" NOT NULL,
    "value" "text" NOT NULL,
    "enabled" boolean DEFAULT true NOT NULL,
    "rollout_percent" integer DEFAULT 0 NOT NULL,
    "platforms" "text"[],
    "min_version" "text",
    "max_version" "text",
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "user_ids" "text"[],
    "archived" boolean DEFAULT false NOT NULL,
    "description" "text",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    CONSTRAINT "feature_flags_rollout_percent_check" CHECK ((("rollout_percent" >= 0) AND ("rollout_percent" <= 100))),
    CONSTRAINT "feature_flags_value_type_check" CHECK (("value_type" = ANY (ARRAY['bool'::"text", 'string'::"text"])))
);


ALTER TABLE "public"."feature_flags" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."grocery_autocomplete_items" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "name" "text" NOT NULL,
    "client_id" "text",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."grocery_autocomplete_items" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."grocery_items" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "list_id" "uuid" NOT NULL,
    "name" "text" NOT NULL,
    "is_checked" boolean DEFAULT false NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "client_id" "text",
    "recipe_name" "text",
    "aisle" "text"
);

ALTER TABLE ONLY "public"."grocery_items" REPLICA IDENTITY FULL;


ALTER TABLE "public"."grocery_items" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."grocery_list_members" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "list_id" "uuid" NOT NULL,
    "user_id" "uuid",
    "role" "text" DEFAULT 'editor'::"text" NOT NULL,
    "invited_by" "uuid",
    "invited_email" "text" NOT NULL,
    "status" "text" DEFAULT 'pending'::"text" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"(),
    "updated_at" timestamp with time zone DEFAULT "now"(),
    CONSTRAINT "grocery_list_members_role_check" CHECK (("role" = ANY (ARRAY['owner'::"text", 'editor'::"text", 'viewer'::"text"]))),
    CONSTRAINT "grocery_list_members_status_check" CHECK (("status" = ANY (ARRAY['pending'::"text", 'accepted'::"text", 'rejected'::"text"])))
);


ALTER TABLE "public"."grocery_list_members" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."grocery_lists" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "name" "text" DEFAULT 'My Grocery List'::"text" NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "family_id" "uuid"
);


ALTER TABLE "public"."grocery_lists" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."meal_plans" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "recipe_id" "uuid" NOT NULL,
    "date" "text" NOT NULL,
    "meal_type" "text" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "client_id" "text",
    "family_id" "uuid"
);


ALTER TABLE "public"."meal_plans" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."recipe_book_members" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "recipe_book_id" "uuid" NOT NULL,
    "user_id" "uuid",
    "invited_email" "text" NOT NULL,
    "role" "public"."recipe_book_role" DEFAULT 'editor'::"public"."recipe_book_role" NOT NULL,
    "status" "text" DEFAULT 'pending'::"text" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    CONSTRAINT "recipe_book_members_status_check" CHECK (("status" = ANY (ARRAY['pending'::"text", 'accepted'::"text", 'rejected'::"text"])))
);


ALTER TABLE "public"."recipe_book_members" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."recipe_book_recipes" (
    "recipe_book_id" "uuid" NOT NULL,
    "recipe_id" "uuid" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."recipe_book_recipes" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."recipe_books" (
    "id" "uuid" DEFAULT "gen_random_uuid"() NOT NULL,
    "owner_id" "uuid" NOT NULL,
    "name" "text" NOT NULL,
    "is_default" boolean DEFAULT false NOT NULL,
    "client_id" "text",
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "family_id" "uuid"
);


ALTER TABLE "public"."recipe_books" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."recipe_categories" (
    "recipe_id" "uuid" NOT NULL,
    "category_id" "uuid" NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL
);


ALTER TABLE "public"."recipe_categories" OWNER TO "postgres";


CREATE TABLE IF NOT EXISTS "public"."release_notes" (
    "version" "text" NOT NULL,
    "items" "jsonb" DEFAULT '[]'::"jsonb" NOT NULL,
    "platforms" "text"[],
    "published" boolean DEFAULT false NOT NULL,
    "released_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "created_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    "updated_at" timestamp with time zone DEFAULT "now"() NOT NULL,
    CONSTRAINT "release_notes_items_check" CHECK (("jsonb_typeof"("items") = 'array'::"text")),
    CONSTRAINT "release_notes_platforms_check" CHECK ((("platforms" IS NULL) OR ("platforms" <@ ARRAY['android'::"text", 'ios'::"text", 'jvm'::"text"])))
);


ALTER TABLE "public"."release_notes" OWNER TO "postgres";


ALTER TABLE ONLY "public"."admins"
    ADD CONSTRAINT "admins_pkey" PRIMARY KEY ("user_id");



ALTER TABLE ONLY "public"."browser_bookmarks"
    ADD CONSTRAINT "browser_bookmarks_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."browser_bookmarks"
    ADD CONSTRAINT "browser_bookmarks_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."categories"
    ADD CONSTRAINT "categories_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."categories"
    ADD CONSTRAINT "categories_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."families"
    ADD CONSTRAINT "families_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."family_members"
    ADD CONSTRAINT "family_members_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."feature_flags"
    ADD CONSTRAINT "feature_flags_pkey" PRIMARY KEY ("key");



ALTER TABLE ONLY "public"."grocery_autocomplete_items"
    ADD CONSTRAINT "grocery_autocomplete_items_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."grocery_autocomplete_items"
    ADD CONSTRAINT "grocery_autocomplete_items_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."grocery_items"
    ADD CONSTRAINT "grocery_items_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."grocery_list_members"
    ADD CONSTRAINT "grocery_list_members_list_id_invited_email_key" UNIQUE ("list_id", "invited_email");



ALTER TABLE ONLY "public"."grocery_list_members"
    ADD CONSTRAINT "grocery_list_members_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."grocery_lists"
    ADD CONSTRAINT "grocery_lists_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."meal_plans"
    ADD CONSTRAINT "meal_plans_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."meal_plans"
    ADD CONSTRAINT "meal_plans_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."recipe_book_members"
    ADD CONSTRAINT "recipe_book_members_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."recipe_book_recipes"
    ADD CONSTRAINT "recipe_book_recipes_pkey" PRIMARY KEY ("recipe_book_id", "recipe_id");



ALTER TABLE ONLY "public"."recipe_books"
    ADD CONSTRAINT "recipe_books_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."recipe_books"
    ADD CONSTRAINT "recipe_books_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."recipe_categories"
    ADD CONSTRAINT "recipe_categories_pkey" PRIMARY KEY ("recipe_id", "category_id");



ALTER TABLE ONLY "public"."recipes"
    ADD CONSTRAINT "recipes_client_id_key" UNIQUE ("client_id");



ALTER TABLE ONLY "public"."recipes"
    ADD CONSTRAINT "recipes_pkey" PRIMARY KEY ("id");



ALTER TABLE ONLY "public"."release_notes"
    ADD CONSTRAINT "release_notes_pkey" PRIMARY KEY ("version");



CREATE INDEX "idx_browser_bookmarks_owner" ON "public"."browser_bookmarks" USING "btree" ("owner_id");



CREATE UNIQUE INDEX "idx_categories_builtin_per_owner" ON "public"."categories" USING "btree" ("owner_id", "builtin_id") WHERE ("builtin_id" IS NOT NULL);



CREATE INDEX "idx_categories_owner" ON "public"."categories" USING "btree" ("owner_id");



CREATE INDEX "idx_family_members_email" ON "public"."family_members" USING "btree" ("lower"("invited_email"));



CREATE UNIQUE INDEX "idx_family_members_family_email" ON "public"."family_members" USING "btree" ("family_id", "lower"("invited_email"));



CREATE UNIQUE INDEX "idx_family_members_one_owner" ON "public"."family_members" USING "btree" ("family_id") WHERE ("role" = 'owner'::"public"."family_role");



CREATE INDEX "idx_family_members_user" ON "public"."family_members" USING "btree" ("user_id");



CREATE INDEX "idx_glm_invited_email" ON "public"."grocery_list_members" USING "btree" ("invited_email");



CREATE INDEX "idx_glm_list_id" ON "public"."grocery_list_members" USING "btree" ("list_id");



CREATE INDEX "idx_glm_user_id" ON "public"."grocery_list_members" USING "btree" ("user_id");



CREATE INDEX "idx_grocery_autocomplete_items_owner" ON "public"."grocery_autocomplete_items" USING "btree" ("owner_id");



CREATE UNIQUE INDEX "idx_grocery_items_client_id" ON "public"."grocery_items" USING "btree" ("client_id");



CREATE INDEX "idx_grocery_items_list_id" ON "public"."grocery_items" USING "btree" ("list_id");



CREATE INDEX "idx_grocery_lists_family" ON "public"."grocery_lists" USING "btree" ("family_id") WHERE ("family_id" IS NOT NULL);



CREATE INDEX "idx_meal_plans_family" ON "public"."meal_plans" USING "btree" ("family_id") WHERE ("family_id" IS NOT NULL);



CREATE INDEX "idx_meal_plans_family_recipe" ON "public"."meal_plans" USING "btree" ("recipe_id", "family_id") WHERE ("family_id" IS NOT NULL);



CREATE UNIQUE INDEX "idx_recipe_book_members_book_email" ON "public"."recipe_book_members" USING "btree" ("recipe_book_id", "lower"("invited_email"));



CREATE INDEX "idx_recipe_book_members_email" ON "public"."recipe_book_members" USING "btree" ("lower"("invited_email"));



CREATE INDEX "idx_recipe_book_members_user" ON "public"."recipe_book_members" USING "btree" ("user_id");



CREATE INDEX "idx_recipe_book_recipes_recipe" ON "public"."recipe_book_recipes" USING "btree" ("recipe_id");



CREATE UNIQUE INDEX "idx_recipe_books_default_per_owner" ON "public"."recipe_books" USING "btree" ("owner_id") WHERE "is_default";



CREATE INDEX "idx_recipe_books_family" ON "public"."recipe_books" USING "btree" ("family_id") WHERE ("family_id" IS NOT NULL);



CREATE INDEX "idx_recipe_books_owner" ON "public"."recipe_books" USING "btree" ("owner_id");



CREATE INDEX "idx_recipe_categories_category" ON "public"."recipe_categories" USING "btree" ("category_id");



CREATE INDEX "idx_recipes_public" ON "public"."recipes" USING "btree" ("id") WHERE "is_public";



CREATE INDEX "idx_release_notes_published_released_at" ON "public"."release_notes" USING "btree" ("released_at" DESC) WHERE "published";



CREATE OR REPLACE TRIGGER "feature_flags_set_updated_at" BEFORE UPDATE ON "public"."feature_flags" FOR EACH ROW EXECUTE FUNCTION "public"."set_feature_flags_updated_at"();



CREATE OR REPLACE TRIGGER "release_notes_set_updated_at" BEFORE UPDATE ON "public"."release_notes" FOR EACH ROW EXECUTE FUNCTION "public"."set_release_notes_updated_at"();



CREATE OR REPLACE TRIGGER "trg_auto_add_grocery_list_owner" AFTER INSERT ON "public"."grocery_lists" FOR EACH ROW EXECUTE FUNCTION "public"."auto_add_grocery_list_owner"();



CREATE OR REPLACE TRIGGER "trg_notify_family_invite_email" AFTER INSERT OR UPDATE OF "status" ON "public"."family_members" FOR EACH ROW EXECUTE FUNCTION "public"."notify_family_invite_email"();



CREATE OR REPLACE TRIGGER "trg_notify_grocery_invite_email" AFTER INSERT ON "public"."grocery_list_members" FOR EACH ROW EXECUTE FUNCTION "public"."notify_invite_email"('grocery');



CREATE OR REPLACE TRIGGER "trg_notify_recipe_book_invite_email" AFTER INSERT ON "public"."recipe_book_members" FOR EACH ROW EXECUTE FUNCTION "public"."notify_invite_email"('recipe_book');



ALTER TABLE ONLY "public"."admins"
    ADD CONSTRAINT "admins_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."browser_bookmarks"
    ADD CONSTRAINT "browser_bookmarks_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."categories"
    ADD CONSTRAINT "categories_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."families"
    ADD CONSTRAINT "families_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."family_members"
    ADD CONSTRAINT "family_members_family_id_fkey" FOREIGN KEY ("family_id") REFERENCES "public"."families"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."family_members"
    ADD CONSTRAINT "family_members_invited_by_fkey" FOREIGN KEY ("invited_by") REFERENCES "auth"."users"("id") ON DELETE SET NULL;



ALTER TABLE ONLY "public"."family_members"
    ADD CONSTRAINT "family_members_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."grocery_autocomplete_items"
    ADD CONSTRAINT "grocery_autocomplete_items_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."grocery_items"
    ADD CONSTRAINT "grocery_items_list_id_fkey" FOREIGN KEY ("list_id") REFERENCES "public"."grocery_lists"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."grocery_list_members"
    ADD CONSTRAINT "grocery_list_members_invited_by_fkey" FOREIGN KEY ("invited_by") REFERENCES "auth"."users"("id");



ALTER TABLE ONLY "public"."grocery_list_members"
    ADD CONSTRAINT "grocery_list_members_list_id_fkey" FOREIGN KEY ("list_id") REFERENCES "public"."grocery_lists"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."grocery_list_members"
    ADD CONSTRAINT "grocery_list_members_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."grocery_lists"
    ADD CONSTRAINT "grocery_lists_family_id_fkey" FOREIGN KEY ("family_id") REFERENCES "public"."families"("id") ON DELETE SET NULL;



ALTER TABLE ONLY "public"."grocery_lists"
    ADD CONSTRAINT "grocery_lists_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."meal_plans"
    ADD CONSTRAINT "meal_plans_family_id_fkey" FOREIGN KEY ("family_id") REFERENCES "public"."families"("id") ON DELETE SET NULL;



ALTER TABLE ONLY "public"."meal_plans"
    ADD CONSTRAINT "meal_plans_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."meal_plans"
    ADD CONSTRAINT "meal_plans_recipe_id_fkey" FOREIGN KEY ("recipe_id") REFERENCES "public"."recipes"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_book_members"
    ADD CONSTRAINT "recipe_book_members_recipe_book_id_fkey" FOREIGN KEY ("recipe_book_id") REFERENCES "public"."recipe_books"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_book_members"
    ADD CONSTRAINT "recipe_book_members_user_id_fkey" FOREIGN KEY ("user_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_book_recipes"
    ADD CONSTRAINT "recipe_book_recipes_recipe_book_id_fkey" FOREIGN KEY ("recipe_book_id") REFERENCES "public"."recipe_books"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_book_recipes"
    ADD CONSTRAINT "recipe_book_recipes_recipe_id_fkey" FOREIGN KEY ("recipe_id") REFERENCES "public"."recipes"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_books"
    ADD CONSTRAINT "recipe_books_family_id_fkey" FOREIGN KEY ("family_id") REFERENCES "public"."families"("id") ON DELETE SET NULL;



ALTER TABLE ONLY "public"."recipe_books"
    ADD CONSTRAINT "recipe_books_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_categories"
    ADD CONSTRAINT "recipe_categories_category_id_fkey" FOREIGN KEY ("category_id") REFERENCES "public"."categories"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipe_categories"
    ADD CONSTRAINT "recipe_categories_recipe_id_fkey" FOREIGN KEY ("recipe_id") REFERENCES "public"."recipes"("id") ON DELETE CASCADE;



ALTER TABLE ONLY "public"."recipes"
    ADD CONSTRAINT "recipes_owner_id_fkey" FOREIGN KEY ("owner_id") REFERENCES "auth"."users"("id") ON DELETE CASCADE;



CREATE POLICY "Admins can delete flags" ON "public"."feature_flags" FOR DELETE USING ("public"."is_admin"());



CREATE POLICY "Admins can delete release notes" ON "public"."release_notes" FOR DELETE TO "authenticated" USING ("public"."is_admin"());



CREATE POLICY "Admins can insert flags" ON "public"."feature_flags" FOR INSERT WITH CHECK ("public"."is_admin"());



CREATE POLICY "Admins can insert release notes" ON "public"."release_notes" FOR INSERT TO "authenticated" WITH CHECK ("public"."is_admin"());



CREATE POLICY "Admins can update flags" ON "public"."feature_flags" FOR UPDATE USING ("public"."is_admin"());



CREATE POLICY "Admins can update release notes" ON "public"."release_notes" FOR UPDATE TO "authenticated" USING ("public"."is_admin"()) WITH CHECK ("public"."is_admin"());



CREATE POLICY "Admins can view admins" ON "public"."admins" FOR SELECT USING ("public"."is_admin"());



CREATE POLICY "Anyone can read active flags" ON "public"."feature_flags" FOR SELECT USING ((("archived" = false) OR "public"."is_admin"()));



CREATE POLICY "Anyone can view public recipes" ON "public"."recipes" FOR SELECT TO "authenticated", "anon" USING (("is_public" = true));



CREATE POLICY "Anyone can view published release notes" ON "public"."release_notes" FOR SELECT TO "authenticated", "anon" USING (("published" OR "public"."is_admin"()));



CREATE POLICY "Editors can update recipes in shared books" ON "public"."recipes" FOR UPDATE USING ("public"."can_edit_recipe"("id"));



CREATE POLICY "Members and invitees can view families" ON "public"."families" FOR SELECT USING (("public"."is_family_member"("id") OR (EXISTS ( SELECT 1
   FROM "public"."family_members" "m"
  WHERE (("m"."family_id" = "families"."id") AND ("m"."status" = 'pending'::"text") AND ("lower"("m"."invited_email") = "lower"("public"."current_user_email"())))))));



CREATE POLICY "Members can view family members or own invites" ON "public"."family_members" FOR SELECT USING (("public"."is_family_member"("family_id") OR ("user_id" = "auth"."uid"()) OR ("lower"("invited_email") = "lower"("public"."current_user_email"()))));



CREATE POLICY "Members can view recipes in shared books" ON "public"."recipes" FOR SELECT USING ("public"."can_access_recipe"("id"));



CREATE POLICY "Members can view shared recipe categories" ON "public"."recipe_categories" FOR SELECT USING ("public"."can_access_recipe"("recipe_id"));



CREATE POLICY "Owner can invite members" ON "public"."recipe_book_members" FOR INSERT WITH CHECK ("public"."is_recipe_book_owner"("recipe_book_id"));



CREATE POLICY "Owner or invitee can delete membership" ON "public"."recipe_book_members" FOR DELETE USING (("public"."is_recipe_book_owner"("recipe_book_id") OR ("lower"("invited_email") = "lower"("public"."current_user_email"())) OR ("user_id" = "auth"."uid"())));



CREATE POLICY "Owner or invitee can update membership" ON "public"."recipe_book_members" FOR UPDATE USING (("public"."is_recipe_book_owner"("recipe_book_id") OR ("lower"("invited_email") = "lower"("public"."current_user_email"())) OR ("user_id" = "auth"."uid"())));



CREATE POLICY "Owners and family members can delete meal plans" ON "public"."meal_plans" FOR DELETE USING ((("owner_id" = "auth"."uid"()) OR (("family_id" IS NOT NULL) AND "public"."is_family_member"("family_id"))));



CREATE POLICY "Owners and family members can view meal plans" ON "public"."meal_plans" FOR SELECT USING ((("owner_id" = "auth"."uid"()) OR (("family_id" IS NOT NULL) AND "public"."is_family_member"("family_id"))));



CREATE POLICY "Owners can update their meal plans" ON "public"."meal_plans" FOR UPDATE USING (("owner_id" = "auth"."uid"())) WITH CHECK ((("owner_id" = "auth"."uid"()) AND (("family_id" IS NULL) OR "public"."is_family_member"("family_id")) AND "public"."can_plan_recipe"("recipe_id")));



CREATE POLICY "Users can add their own or family meal plans" ON "public"."meal_plans" FOR INSERT WITH CHECK ((("owner_id" = "auth"."uid"()) AND (("family_id" IS NULL) OR "public"."is_family_member"("family_id")) AND "public"."can_plan_recipe"("recipe_id")));



CREATE POLICY "Users can delete own browser bookmarks" ON "public"."browser_bookmarks" FOR DELETE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can delete own categories" ON "public"."categories" FOR DELETE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can delete own grocery autocomplete items" ON "public"."grocery_autocomplete_items" FOR DELETE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can delete own recipe categories" ON "public"."recipe_categories" FOR DELETE USING ((EXISTS ( SELECT 1
   FROM "public"."recipes"
  WHERE (("recipes"."id" = "recipe_categories"."recipe_id") AND ("recipes"."owner_id" = "auth"."uid"())))));



CREATE POLICY "Users can delete own recipes" ON "public"."recipes" FOR DELETE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can insert own browser bookmarks" ON "public"."browser_bookmarks" FOR INSERT WITH CHECK (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can insert own categories" ON "public"."categories" FOR INSERT WITH CHECK (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can insert own grocery autocomplete items" ON "public"."grocery_autocomplete_items" FOR INSERT WITH CHECK (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can insert own recipe categories" ON "public"."recipe_categories" FOR INSERT WITH CHECK (((EXISTS ( SELECT 1
   FROM "public"."recipes"
  WHERE (("recipes"."id" = "recipe_categories"."recipe_id") AND ("recipes"."owner_id" = "auth"."uid"())))) AND (EXISTS ( SELECT 1
   FROM "public"."categories"
  WHERE (("categories"."id" = "recipe_categories"."category_id") AND ("categories"."owner_id" = "auth"."uid"()))))));



CREATE POLICY "Users can insert own recipes" ON "public"."recipes" FOR INSERT WITH CHECK (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can select own recipes" ON "public"."recipes" FOR SELECT USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can update own browser bookmarks" ON "public"."browser_bookmarks" FOR UPDATE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can update own categories" ON "public"."categories" FOR UPDATE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can update own grocery autocomplete items" ON "public"."grocery_autocomplete_items" FOR UPDATE USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can update own recipes" ON "public"."recipes" FOR UPDATE USING (("auth"."uid"() = "owner_id")) WITH CHECK (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can view own browser bookmarks" ON "public"."browser_bookmarks" FOR SELECT USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can view own categories" ON "public"."categories" FOR SELECT USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can view own grocery autocomplete items" ON "public"."grocery_autocomplete_items" FOR SELECT USING (("auth"."uid"() = "owner_id"));



CREATE POLICY "Users can view own recipe categories" ON "public"."recipe_categories" FOR SELECT USING ((EXISTS ( SELECT 1
   FROM "public"."recipes"
  WHERE (("recipes"."id" = "recipe_categories"."recipe_id") AND ("recipes"."owner_id" = "auth"."uid"())))));



CREATE POLICY "View members of accessible books or own invites" ON "public"."recipe_book_members" FOR SELECT USING (("public"."can_access_recipe_book"("recipe_book_id") OR ("user_id" = "auth"."uid"()) OR ("lower"("invited_email") = "lower"("public"."current_user_email"()))));



ALTER TABLE "public"."admins" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."browser_bookmarks" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."categories" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."families" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."family_members" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."feature_flags" ENABLE ROW LEVEL SECURITY;


CREATE POLICY "feature_flags read" ON "public"."feature_flags" FOR SELECT TO "authenticated", "anon" USING (true);



CREATE POLICY "glm_delete" ON "public"."grocery_list_members" FOR DELETE USING (("public"."is_grocery_list_owner"("list_id") OR ("user_id" = "auth"."uid"()) OR ("lower"("invited_email") = "lower"("public"."current_user_email"()))));



CREATE POLICY "glm_insert" ON "public"."grocery_list_members" FOR INSERT WITH CHECK ("public"."is_grocery_list_owner"("list_id"));



CREATE POLICY "glm_select" ON "public"."grocery_list_members" FOR SELECT USING (("public"."can_access_grocery_list"("list_id") OR ("user_id" = "auth"."uid"()) OR ("lower"("invited_email") = "lower"("public"."current_user_email"()))));



CREATE POLICY "glm_update" ON "public"."grocery_list_members" FOR UPDATE USING (("public"."is_grocery_list_owner"("list_id") OR ("user_id" = "auth"."uid"()) OR ("lower"("invited_email") = "lower"("public"."current_user_email"()))));



ALTER TABLE "public"."grocery_autocomplete_items" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."grocery_items" ENABLE ROW LEVEL SECURITY;


CREATE POLICY "grocery_items_delete" ON "public"."grocery_items" FOR DELETE USING ("public"."can_edit_grocery_list"("list_id"));



CREATE POLICY "grocery_items_insert" ON "public"."grocery_items" FOR INSERT WITH CHECK ("public"."can_edit_grocery_list"("list_id"));



CREATE POLICY "grocery_items_select" ON "public"."grocery_items" FOR SELECT USING ("public"."can_access_grocery_list"("list_id"));



CREATE POLICY "grocery_items_update" ON "public"."grocery_items" FOR UPDATE USING ("public"."can_edit_grocery_list"("list_id")) WITH CHECK ("public"."can_edit_grocery_list"("list_id"));



ALTER TABLE "public"."grocery_list_members" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."grocery_lists" ENABLE ROW LEVEL SECURITY;


CREATE POLICY "grocery_lists_delete" ON "public"."grocery_lists" FOR DELETE USING ((("owner_id" = "auth"."uid"()) AND ("family_id" IS NULL)));



CREATE POLICY "grocery_lists_insert" ON "public"."grocery_lists" FOR INSERT WITH CHECK ((("owner_id" = "auth"."uid"()) AND ("family_id" IS NULL)));



CREATE POLICY "grocery_lists_invitees_select" ON "public"."grocery_lists" FOR SELECT USING ((EXISTS ( SELECT 1
   FROM "public"."grocery_list_members" "m"
  WHERE (("m"."list_id" = "grocery_lists"."id") AND ("m"."status" = 'pending'::"text") AND ("lower"("m"."invited_email") = "lower"("public"."current_user_email"()))))));



CREATE POLICY "grocery_lists_select" ON "public"."grocery_lists" FOR SELECT USING ((
CASE
    WHEN ("family_id" IS NOT NULL) THEN "public"."is_family_member"("family_id")
    ELSE ("owner_id" = "auth"."uid"())
END OR "public"."can_access_grocery_list"("id")));



CREATE POLICY "grocery_lists_update" ON "public"."grocery_lists" FOR UPDATE USING ((("family_id" IS NULL) AND "public"."can_edit_grocery_list"("id"))) WITH CHECK (("family_id" IS NULL));



ALTER TABLE "public"."meal_plans" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."recipe_book_members" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."recipe_book_recipes" ENABLE ROW LEVEL SECURITY;


CREATE POLICY "recipe_book_recipes_delete" ON "public"."recipe_book_recipes" FOR DELETE USING (("public"."can_edit_recipe_book"("recipe_book_id") OR (EXISTS ( SELECT 1
   FROM ("public"."recipes" "r"
     JOIN "public"."recipe_books" "b" ON (("b"."id" = "recipe_book_recipes"."recipe_book_id")))
  WHERE (("r"."id" = "recipe_book_recipes"."recipe_id") AND ("r"."owner_id" = "auth"."uid"()) AND ("b"."family_id" IS NULL))))));



CREATE POLICY "recipe_book_recipes_insert" ON "public"."recipe_book_recipes" FOR INSERT WITH CHECK (("public"."can_edit_recipe_book"("recipe_book_id") AND "public"."can_plan_recipe"("recipe_id")));



CREATE POLICY "recipe_book_recipes_select" ON "public"."recipe_book_recipes" FOR SELECT USING (((EXISTS ( SELECT 1
   FROM "public"."recipes" "r"
  WHERE (("r"."id" = "recipe_book_recipes"."recipe_id") AND ("r"."owner_id" = "auth"."uid"())))) OR "public"."can_access_recipe_book"("recipe_book_id")));



ALTER TABLE "public"."recipe_books" ENABLE ROW LEVEL SECURITY;


CREATE POLICY "recipe_books_delete" ON "public"."recipe_books" FOR DELETE USING ((("owner_id" = "auth"."uid"()) AND ("family_id" IS NULL)));



CREATE POLICY "recipe_books_insert" ON "public"."recipe_books" FOR INSERT WITH CHECK ((("owner_id" = "auth"."uid"()) AND ("family_id" IS NULL)));



CREATE POLICY "recipe_books_invitees_select" ON "public"."recipe_books" FOR SELECT USING ((EXISTS ( SELECT 1
   FROM "public"."recipe_book_members" "m"
  WHERE (("m"."recipe_book_id" = "recipe_books"."id") AND ("lower"("m"."invited_email") = "lower"("public"."current_user_email"()))))));



CREATE POLICY "recipe_books_select" ON "public"."recipe_books" FOR SELECT USING ((
CASE
    WHEN ("family_id" IS NOT NULL) THEN "public"."is_family_member"("family_id")
    ELSE ("owner_id" = "auth"."uid"())
END OR "public"."can_access_recipe_book"("id")));



CREATE POLICY "recipe_books_update" ON "public"."recipe_books" FOR UPDATE USING ((("family_id" IS NULL) AND "public"."can_edit_recipe_book"("id"))) WITH CHECK (("family_id" IS NULL));



ALTER TABLE "public"."recipe_categories" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."recipes" ENABLE ROW LEVEL SECURITY;


ALTER TABLE "public"."release_notes" ENABLE ROW LEVEL SECURITY;




ALTER PUBLICATION "supabase_realtime" OWNER TO "postgres";






ALTER PUBLICATION "supabase_realtime" ADD TABLE ONLY "public"."grocery_items";



ALTER PUBLICATION "supabase_realtime" ADD TABLE ONLY "public"."grocery_list_members";



ALTER PUBLICATION "supabase_realtime" ADD TABLE ONLY "public"."grocery_lists";



GRANT USAGE ON SCHEMA "public" TO "postgres";
GRANT USAGE ON SCHEMA "public" TO "anon";
GRANT USAGE ON SCHEMA "public" TO "authenticated";
GRANT USAGE ON SCHEMA "public" TO "service_role";

























































































































































GRANT ALL ON FUNCTION "public"."auto_add_grocery_list_owner"() TO "anon";
GRANT ALL ON FUNCTION "public"."auto_add_grocery_list_owner"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."auto_add_grocery_list_owner"() TO "service_role";



GRANT ALL ON FUNCTION "public"."can_access_grocery_list"("p_list_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_access_grocery_list"("p_list_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_access_grocery_list"("p_list_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_access_recipe"("p_recipe_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_access_recipe"("p_recipe_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_access_recipe"("p_recipe_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_access_recipe_book"("p_book_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_access_recipe_book"("p_book_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_access_recipe_book"("p_book_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_access_recipe_via_book"("p_recipe_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_access_recipe_via_book"("p_recipe_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_access_recipe_via_book"("p_recipe_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_access_recipe_via_family_meal"("p_recipe_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_access_recipe_via_family_meal"("p_recipe_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_access_recipe_via_family_meal"("p_recipe_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_edit_grocery_list"("p_list_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_edit_grocery_list"("p_list_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_edit_grocery_list"("p_list_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_edit_recipe"("p_recipe_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_edit_recipe"("p_recipe_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_edit_recipe"("p_recipe_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_edit_recipe_book"("p_book_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_edit_recipe_book"("p_book_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_edit_recipe_book"("p_book_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."can_plan_recipe"("p_recipe_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."can_plan_recipe"("p_recipe_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."can_plan_recipe"("p_recipe_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."create_family"("p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."create_family"("p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."create_family"("p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."create_family_grocery_list"("p_family_id" "uuid", "p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."create_family_grocery_list"("p_family_id" "uuid", "p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."create_family_grocery_list"("p_family_id" "uuid", "p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."create_family_recipe_book"("p_family_id" "uuid", "p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."create_family_recipe_book"("p_family_id" "uuid", "p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."create_family_recipe_book"("p_family_id" "uuid", "p_name" "text") TO "service_role";



GRANT ALL ON FUNCTION "public"."current_user_email"() TO "anon";
GRANT ALL ON FUNCTION "public"."current_user_email"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."current_user_email"() TO "service_role";



REVOKE ALL ON FUNCTION "public"."delete_family"("p_family_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."delete_family"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."delete_family"("p_family_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."delete_family_grocery_list"("p_list_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."delete_family_grocery_list"("p_list_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."delete_family_grocery_list"("p_list_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."delete_family_recipe_book"("p_book_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."delete_family_recipe_book"("p_book_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."delete_family_recipe_book"("p_book_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."family_forbidden"("p_reason" "text") TO "anon";
GRANT ALL ON FUNCTION "public"."family_forbidden"("p_reason" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."family_forbidden"("p_reason" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."family_grocery_lists"("p_family_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."family_grocery_lists"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."family_grocery_lists"("p_family_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."family_member_list"("p_family_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."family_member_list"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."family_member_list"("p_family_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."family_recipe_books"("p_family_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."family_recipe_books"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."family_recipe_books"("p_family_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."family_role_of"("p_family_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."family_role_of"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."family_role_of"("p_family_id" "uuid") TO "service_role";



GRANT ALL ON TABLE "public"."recipes" TO "anon";
GRANT ALL ON TABLE "public"."recipes" TO "authenticated";
GRANT ALL ON TABLE "public"."recipes" TO "service_role";



GRANT ALL ON FUNCTION "public"."get_accessible_recipes"() TO "anon";
GRANT ALL ON FUNCTION "public"."get_accessible_recipes"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."get_accessible_recipes"() TO "service_role";



GRANT ALL ON FUNCTION "public"."grocery_list_collaborators"("p_list_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."grocery_list_collaborators"("p_list_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."grocery_list_collaborators"("p_list_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."grocery_list_pending_invites"() TO "anon";
GRANT ALL ON FUNCTION "public"."grocery_list_pending_invites"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."grocery_list_pending_invites"() TO "service_role";



GRANT ALL ON FUNCTION "public"."invite_email_config"("p_name" "text") TO "anon";
GRANT ALL ON FUNCTION "public"."invite_email_config"("p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."invite_email_config"("p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."invite_family_member"("p_family_id" "uuid", "p_email" "text", "p_role" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."invite_family_member"("p_family_id" "uuid", "p_email" "text", "p_role" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."invite_family_member"("p_family_id" "uuid", "p_email" "text", "p_role" "text") TO "service_role";



GRANT ALL ON FUNCTION "public"."is_admin"() TO "anon";
GRANT ALL ON FUNCTION "public"."is_admin"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."is_admin"() TO "service_role";



GRANT ALL ON FUNCTION "public"."is_family_admin"("p_family_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."is_family_admin"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."is_family_admin"("p_family_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."is_family_member"("p_family_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."is_family_member"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."is_family_member"("p_family_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."is_grocery_list_owner"("p_list_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."is_grocery_list_owner"("p_list_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."is_grocery_list_owner"("p_list_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."is_recipe_book_owner"("p_book_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."is_recipe_book_owner"("p_book_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."is_recipe_book_owner"("p_book_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."leave_family"("p_family_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."leave_family"("p_family_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."leave_family"("p_family_id" "uuid") TO "service_role";



GRANT ALL ON FUNCTION "public"."migrate_pending_grocery_invitations"() TO "anon";
GRANT ALL ON FUNCTION "public"."migrate_pending_grocery_invitations"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."migrate_pending_grocery_invitations"() TO "service_role";



REVOKE ALL ON FUNCTION "public"."my_families"() FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."my_families"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."my_families"() TO "service_role";



REVOKE ALL ON FUNCTION "public"."my_pending_family_invites"() FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."my_pending_family_invites"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."my_pending_family_invites"() TO "service_role";



GRANT ALL ON FUNCTION "public"."notify_family_invite_email"() TO "anon";
GRANT ALL ON FUNCTION "public"."notify_family_invite_email"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."notify_family_invite_email"() TO "service_role";



GRANT ALL ON FUNCTION "public"."notify_invite_email"() TO "anon";
GRANT ALL ON FUNCTION "public"."notify_invite_email"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."notify_invite_email"() TO "service_role";



GRANT ALL ON FUNCTION "public"."recipe_book_collaborators"("p_book_id" "uuid") TO "anon";
GRANT ALL ON FUNCTION "public"."recipe_book_collaborators"("p_book_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."recipe_book_collaborators"("p_book_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."remove_family_member"("p_member_id" "uuid") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."remove_family_member"("p_member_id" "uuid") TO "authenticated";
GRANT ALL ON FUNCTION "public"."remove_family_member"("p_member_id" "uuid") TO "service_role";



REVOKE ALL ON FUNCTION "public"."rename_family"("p_family_id" "uuid", "p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."rename_family"("p_family_id" "uuid", "p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."rename_family"("p_family_id" "uuid", "p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."rename_family_grocery_list"("p_list_id" "uuid", "p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."rename_family_grocery_list"("p_list_id" "uuid", "p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."rename_family_grocery_list"("p_list_id" "uuid", "p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."rename_family_recipe_book"("p_book_id" "uuid", "p_name" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."rename_family_recipe_book"("p_book_id" "uuid", "p_name" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."rename_family_recipe_book"("p_book_id" "uuid", "p_name" "text") TO "service_role";



REVOKE ALL ON FUNCTION "public"."respond_family_invite"("p_member_id" "uuid", "p_accept" boolean) FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."respond_family_invite"("p_member_id" "uuid", "p_accept" boolean) TO "authenticated";
GRANT ALL ON FUNCTION "public"."respond_family_invite"("p_member_id" "uuid", "p_accept" boolean) TO "service_role";



REVOKE ALL ON FUNCTION "public"."set_family_member_role"("p_member_id" "uuid", "p_role" "text") FROM PUBLIC;
GRANT ALL ON FUNCTION "public"."set_family_member_role"("p_member_id" "uuid", "p_role" "text") TO "authenticated";
GRANT ALL ON FUNCTION "public"."set_family_member_role"("p_member_id" "uuid", "p_role" "text") TO "service_role";



GRANT ALL ON FUNCTION "public"."set_feature_flags_updated_at"() TO "anon";
GRANT ALL ON FUNCTION "public"."set_feature_flags_updated_at"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."set_feature_flags_updated_at"() TO "service_role";



GRANT ALL ON FUNCTION "public"."set_release_notes_updated_at"() TO "anon";
GRANT ALL ON FUNCTION "public"."set_release_notes_updated_at"() TO "authenticated";
GRANT ALL ON FUNCTION "public"."set_release_notes_updated_at"() TO "service_role";


















GRANT ALL ON TABLE "public"."admins" TO "anon";
GRANT ALL ON TABLE "public"."admins" TO "authenticated";
GRANT ALL ON TABLE "public"."admins" TO "service_role";



GRANT ALL ON TABLE "public"."browser_bookmarks" TO "anon";
GRANT ALL ON TABLE "public"."browser_bookmarks" TO "authenticated";
GRANT ALL ON TABLE "public"."browser_bookmarks" TO "service_role";



GRANT ALL ON TABLE "public"."categories" TO "anon";
GRANT ALL ON TABLE "public"."categories" TO "authenticated";
GRANT ALL ON TABLE "public"."categories" TO "service_role";



GRANT ALL ON TABLE "public"."families" TO "anon";
GRANT ALL ON TABLE "public"."families" TO "authenticated";
GRANT ALL ON TABLE "public"."families" TO "service_role";



GRANT ALL ON TABLE "public"."family_members" TO "anon";
GRANT ALL ON TABLE "public"."family_members" TO "authenticated";
GRANT ALL ON TABLE "public"."family_members" TO "service_role";



GRANT ALL ON TABLE "public"."feature_flags" TO "anon";
GRANT ALL ON TABLE "public"."feature_flags" TO "authenticated";
GRANT ALL ON TABLE "public"."feature_flags" TO "service_role";



GRANT ALL ON TABLE "public"."grocery_autocomplete_items" TO "anon";
GRANT ALL ON TABLE "public"."grocery_autocomplete_items" TO "authenticated";
GRANT ALL ON TABLE "public"."grocery_autocomplete_items" TO "service_role";



GRANT ALL ON TABLE "public"."grocery_items" TO "anon";
GRANT ALL ON TABLE "public"."grocery_items" TO "authenticated";
GRANT ALL ON TABLE "public"."grocery_items" TO "service_role";



GRANT ALL ON TABLE "public"."grocery_list_members" TO "anon";
GRANT ALL ON TABLE "public"."grocery_list_members" TO "authenticated";
GRANT ALL ON TABLE "public"."grocery_list_members" TO "service_role";



GRANT ALL ON TABLE "public"."grocery_lists" TO "anon";
GRANT ALL ON TABLE "public"."grocery_lists" TO "authenticated";
GRANT ALL ON TABLE "public"."grocery_lists" TO "service_role";



GRANT ALL ON TABLE "public"."meal_plans" TO "anon";
GRANT ALL ON TABLE "public"."meal_plans" TO "authenticated";
GRANT ALL ON TABLE "public"."meal_plans" TO "service_role";



GRANT ALL ON TABLE "public"."recipe_book_members" TO "anon";
GRANT ALL ON TABLE "public"."recipe_book_members" TO "authenticated";
GRANT ALL ON TABLE "public"."recipe_book_members" TO "service_role";



GRANT ALL ON TABLE "public"."recipe_book_recipes" TO "anon";
GRANT ALL ON TABLE "public"."recipe_book_recipes" TO "authenticated";
GRANT ALL ON TABLE "public"."recipe_book_recipes" TO "service_role";



GRANT ALL ON TABLE "public"."recipe_books" TO "anon";
GRANT ALL ON TABLE "public"."recipe_books" TO "authenticated";
GRANT ALL ON TABLE "public"."recipe_books" TO "service_role";



GRANT ALL ON TABLE "public"."recipe_categories" TO "anon";
GRANT ALL ON TABLE "public"."recipe_categories" TO "authenticated";
GRANT ALL ON TABLE "public"."recipe_categories" TO "service_role";



GRANT ALL ON TABLE "public"."release_notes" TO "anon";
GRANT ALL ON TABLE "public"."release_notes" TO "authenticated";
GRANT ALL ON TABLE "public"."release_notes" TO "service_role";









ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON SEQUENCES TO "postgres";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON SEQUENCES TO "anon";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON SEQUENCES TO "authenticated";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON SEQUENCES TO "service_role";






ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON FUNCTIONS TO "postgres";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON FUNCTIONS TO "anon";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON FUNCTIONS TO "authenticated";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON FUNCTIONS TO "service_role";






ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON TABLES TO "postgres";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON TABLES TO "anon";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON TABLES TO "authenticated";
ALTER DEFAULT PRIVILEGES FOR ROLE "postgres" IN SCHEMA "public" GRANT ALL ON TABLES TO "service_role";































