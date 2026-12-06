# `:admin` — ChefMate Admin Dashboard

Standalone Compose app (wasmJs + jvm) for managing:

- **Flags**: the Supabase `feature_flags` table — create, edit, archive, delete, and target flags at specific users.
- **Releases**: the `release_notes` table behind the app's "What's new" sheet — write, publish, edit, and delete notes per version. See [`docs/release-notes.md`](../docs/release-notes.md#admin-dashboard).

```bash
./gradlew :admin:wasmJsBrowserDevelopmentRun   # web (phone-reachable when deployed)
./gradlew :admin:run                           # desktop, fastest local iteration
./gradlew :admin:jvmTest                        # unit tests
./gradlew :admin:wasmJsBrowserDistribution      # static bundle for hosting
```

Full setup, security model (admin RLS), deployment, and usage — including the
"enable a flag for one user only" recipe — are in
[`docs/feature-flag-admin.md`](../docs/feature-flag-admin.md).
