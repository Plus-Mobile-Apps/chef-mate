package com.plusmobileapps.chefmate.releasenotes.impl

import co.touchlab.kermit.Logger
import com.plusmobileapps.chefmate.buildconfig.BuildConfig
import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.di.OnboardingRepository
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesRepository
import com.plusmobileapps.chefmate.releasenotes.WhatsNewService
import com.russhwolf.settings.Settings
import com.russhwolf.settings.nullableString
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlin.coroutines.cancellation.CancellationException
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

@SingleIn(AppScope::class)
@ContributesBinding(AppScope::class)
class WhatsNewServiceImpl
internal constructor(
    private val repository: ReleaseNotesRepository,
    private val onboardingRepository: OnboardingRepository,
    settings: Settings,
    private val currentVersion: String,
) : WhatsNewService {

    @Inject
    constructor(
        repository: ReleaseNotesRepository,
        onboardingRepository: OnboardingRepository,
        settings: Settings,
    ) : this(repository, onboardingRepository, settings, BuildConfig.VERSION_NAME)

    private val log = Logger.withTag("WhatsNew")

    /** The last version whose sheet was shown (or deliberately skipped) on this install. */
    private var lastSeenVersion by settings.nullableString(KEY_LAST_SEEN_VERSION)

    private val _pending = MutableStateFlow<ReleaseNotes?>(null)
    override val pending: StateFlow<ReleaseNotes?> = _pending.asStateFlow()

    override suspend fun checkForNewRelease() {
        if (lastSeenVersion == currentVersion) return
        // Read before onboarding can finish this launch: a brand-new user lands in onboarding,
        // and the release that installed the app isn't news to them.
        if (!onboardingRepository.hasCompletedOnboarding) {
            lastSeenVersion = currentVersion
            return
        }
        val notes =
            try {
                repository.forVersion(currentVersion)
            } catch (e: CancellationException) {
                throw e
            } catch (e: Exception) {
                log.w(e) { "Couldn't check for release notes; trying again next launch." }
                return
            }
        // No notes (yet) for this version: leave it unseen so notes published later still show.
        if (notes == null || notes.items.isEmpty()) return
        lastSeenVersion = currentVersion
        _pending.value = notes
    }

    override fun onDismissed() {
        _pending.value = null
    }

    internal companion object {
        const val KEY_LAST_SEEN_VERSION = "whats_new.last_seen_version"
    }
}
