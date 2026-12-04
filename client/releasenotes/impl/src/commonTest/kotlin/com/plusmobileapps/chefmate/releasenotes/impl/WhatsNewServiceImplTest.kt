@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.releasenotes.impl

import com.plusmobileapps.chefmate.di.OnboardingRepository
import com.plusmobileapps.chefmate.releasenotes.ReleaseNoteItem
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.WhatsNewCheckResult
import com.plusmobileapps.chefmate.releasenotes.testing.FakeReleaseNotesRepository
import com.russhwolf.settings.MapSettings
import io.kotest.matchers.shouldBe
import kotlin.test.Test
import kotlinx.coroutines.test.runTest

class WhatsNewServiceImplTest {

    private val settings = MapSettings()
    private val notes =
        ReleaseNotes(version = "1.11.0", items = listOf(ReleaseNoteItem("Search", "Find recipes")))
    private val repository = FakeReleaseNotesRepository(releases = listOf(notes))
    private val onboarding = OnboardingRepository(settings).apply { setOnboardingCompleted() }

    private fun service(version: String = "1.11.0") =
        WhatsNewServiceImpl(repository, onboarding, settings, currentVersion = version)

    @Test
    fun Given_unseen_notes_for_this_version_When_checked_Then_sheet_is_pending() = runTest {
        val service = service()

        service.checkForNewRelease()

        service.pending.value shouldBe notes
    }

    @Test
    fun Given_sheet_was_shown_When_next_launch_checks_Then_nothing_is_pending() = runTest {
        service().apply {
            checkForNewRelease()
            onDismissed()
        }

        val nextLaunch = service()
        nextLaunch.checkForNewRelease()

        nextLaunch.pending.value shouldBe null
        repository.forVersionCalls shouldBe 1
    }

    @Test
    fun Given_app_killed_before_dismissing_When_next_launch_checks_Then_sheet_is_not_shown_again() =
        runTest {
            service().checkForNewRelease()

            val nextLaunch = service()
            nextLaunch.checkForNewRelease()

            nextLaunch.pending.value shouldBe null
        }

    @Test
    fun When_dismissed_Then_nothing_is_pending() = runTest {
        val service = service()
        service.checkForNewRelease()

        service.onDismissed()

        service.pending.value shouldBe null
    }

    @Test
    fun Given_no_notes_for_this_version_When_published_later_Then_next_launch_shows_them() =
        runTest {
            repository.releases = emptyList()
            service().checkForNewRelease()

            repository.releases = listOf(notes)
            val nextLaunch = service()
            nextLaunch.checkForNewRelease()

            nextLaunch.pending.value shouldBe notes
        }

    @Test
    fun Given_offline_When_checked_Then_next_launch_tries_again() = runTest {
        repository.failure = IllegalStateException("offline")
        service().checkForNewRelease()

        repository.failure = null
        val nextLaunch = service()
        nextLaunch.checkForNewRelease()

        nextLaunch.pending.value shouldBe notes
    }

    @Test
    fun Given_fresh_install_still_onboarding_When_checked_Then_this_release_is_skipped() = runTest {
        val freshSettings = MapSettings()
        val fresh = OnboardingRepository(freshSettings)
        WhatsNewServiceImpl(repository, fresh, freshSettings, "1.11.0").checkForNewRelease()

        fresh.setOnboardingCompleted()
        val nextLaunch = WhatsNewServiceImpl(repository, fresh, freshSettings, "1.11.0")
        nextLaunch.checkForNewRelease()

        nextLaunch.pending.value shouldBe null
        repository.forVersionCalls shouldBe 0
    }

    @Test
    fun Given_seen_older_version_When_updated_to_a_version_with_notes_Then_sheet_is_pending() =
        runTest {
            val newer = ReleaseNotes("1.12.0", listOf(ReleaseNoteItem("Meal plans")))
            repository.releases = listOf(newer, notes)
            service("1.11.0").checkForNewRelease()

            val updated = service("1.12.0")
            updated.checkForNewRelease()

            updated.pending.value shouldBe newer
        }

    @Test
    fun Given_notes_with_no_items_When_checked_Then_nothing_is_pending() = runTest {
        repository.releases = listOf(ReleaseNotes("1.11.0", emptyList()))
        val service = service()

        service.checkForNewRelease()

        service.pending.value shouldBe null
    }

    @Test
    fun Given_sheet_already_seen_When_reset_Then_it_shows_again() = runTest {
        val service = service()
        service.checkForNewRelease()
        service.onDismissed()

        service.resetAndCheck() shouldBe WhatsNewCheckResult.Shown

        service.pending.value shouldBe notes
    }

    @Test
    fun Given_fresh_install_onboarding_skipped_it_When_reset_Then_it_shows() = runTest {
        val freshSettings = MapSettings()
        val fresh = OnboardingRepository(freshSettings)
        val service = WhatsNewServiceImpl(repository, fresh, freshSettings, "1.11.0")
        service.checkForNewRelease()

        service.resetAndCheck() shouldBe WhatsNewCheckResult.Shown

        service.pending.value shouldBe notes
    }

    @Test
    fun Given_no_notes_for_this_version_When_reset_Then_reports_no_notes() = runTest {
        repository.releases = emptyList()

        service().resetAndCheck() shouldBe WhatsNewCheckResult.NoNotes("1.11.0")
    }

    @Test
    fun Given_fetch_fails_When_reset_Then_reports_the_error() = runTest {
        repository.failure = IllegalStateException("relation release_notes does not exist")

        service().resetAndCheck() shouldBe
            WhatsNewCheckResult.Failed("relation release_notes does not exist")
    }
}
