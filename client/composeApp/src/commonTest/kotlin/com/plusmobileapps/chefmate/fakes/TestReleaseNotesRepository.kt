package com.plusmobileapps.chefmate.fakes

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.impl.SupabaseReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.testing.FakeReleaseNotesRepository
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Replaces the Supabase-backed [SupabaseReleaseNotesRepository] in tests, so the launch check and
 * Settings → What's new never touch the network. Seed [releases] (newest first) before the root
 * BLoC is created to have the What's New sheet appear on launch.
 */
@SingleIn(AppScope::class)
@Inject
@ContributesBinding(scope = AppScope::class, replaces = [SupabaseReleaseNotesRepository::class])
class TestReleaseNotesRepository(
    private val fake: FakeReleaseNotesRepository = FakeReleaseNotesRepository(),
) : ReleaseNotesRepository by fake {

    var releases: List<ReleaseNotes>
        get() = fake.releases
        set(value) {
            fake.releases = value
        }
}
