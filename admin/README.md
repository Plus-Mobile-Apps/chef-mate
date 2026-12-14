# `:admin` — ChefMate Admin Dashboard

Standalone Compose app (wasmJs + jvm) for managing:

- **Flags**: the Supabase `feature_flags` table — create, edit, archive, delete, and target flags at specific users.
- **Releases**: the `release_notes` table behind the app's "What's new" sheet — write, publish, edit, and delete notes per version. See [`docs/release-notes.md`](../docs/release-notes.md#admin-dashboard).
- **Premium**: the `premium_grants` table — comp ChefMate Premium to a user (by email, or user id for anonymous users) with an optional expiry and reason, and revoke it. The app treats a user as premium when they have a store subscription **or** an active grant, and re-checks on every return to the foreground. Schema, RLS, and the admin-only RPCs are in [`20261214064342_add_premium_grants.sql`](../supabase/migrations/20261214064342_add_premium_grants.sql).

```bash
./gradlew :admin:wasmJsBrowserDevelopmentRun   # web (phone-reachable when deployed)
./gradlew :admin:run                           # desktop, fastest local iteration
./gradlew :admin:jvmTest                        # unit tests
./gradlew :admin:wasmJsBrowserDistribution      # static bundle for hosting
```

Full setup, security model (admin RLS), deployment, and usage — including the
"enable a flag for one user only" recipe — are in
[`docs/feature-flag-admin.md`](../docs/feature-flag-admin.md).
