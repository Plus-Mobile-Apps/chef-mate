package com.plusmobileapps.chefmate.fakes

import com.plusmobileapps.chefmate.di.AppScope
import com.plusmobileapps.chefmate.review.InAppReviewService
import com.plusmobileapps.chefmate.review.impl.InAppReviewServiceImpl
import com.plusmobileapps.chefmate.review.testing.FakeInAppReviewService
import dev.zacsweers.metro.ContributesBinding
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn

/**
 * Replaces [InAppReviewServiceImpl] in UI tests so a milestone (finishing cook mode, saving
 * recipes) never raises the store review prompt. On iOS the prompt reaches for
 * `UIApplication.sharedApplication`, which a headless test process doesn't have, and the test
 * process dies with a segfault.
 */
@SingleIn(AppScope::class)
@Inject
@ContributesBinding(scope = AppScope::class, replaces = [InAppReviewServiceImpl::class])
class TestInAppReviewService(private val fake: FakeInAppReviewService = FakeInAppReviewService()) :
    InAppReviewService by fake
