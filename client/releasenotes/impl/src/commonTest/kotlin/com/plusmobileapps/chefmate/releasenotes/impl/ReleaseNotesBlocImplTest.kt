@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.releasenotes.impl

import com.plusmobileapps.chefmate.releasenotes.ReleaseNoteItem
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotes
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc
import com.plusmobileapps.chefmate.releasenotes.ReleaseNotesBloc.Status
import com.plusmobileapps.chefmate.releasenotes.impl.ReleaseNotesViewModel.Companion.PAGE_SIZE
import com.plusmobileapps.chefmate.releasenotes.testing.FakeReleaseNotesRepository
import com.plusmobileapps.chefmate.testing.TestBlocContext
import com.plusmobileapps.chefmate.testing.TestConsumer
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class ReleaseNotesBlocImplTest {

    private val context = TestBlocContext.create()
    private val output = TestConsumer<ReleaseNotesBloc.Output>()

    /** 25 releases, newest first: 1.24.0 … 1.0.0. */
    private val history =
        (24 downTo 0).map { minor ->
            ReleaseNotes("1.$minor.0", listOf(ReleaseNoteItem("Change in 1.$minor")))
        }
    private val repository = FakeReleaseNotesRepository(releases = history)

    private val bloc by lazy {
        ReleaseNotesBlocImpl(
            context = context,
            output = output,
            viewModelFactory = { ReleaseNotesViewModel(context.mainContext, repository) },
        )
    }

    @Test
    fun When_opened_Then_first_page_is_shown_newest_first() {
        val state = bloc.state.value

        state.releases shouldBe history.take(PAGE_SIZE)
        state.status shouldBe Status.Idle
        state.hasMore shouldBe true
    }

    @Test
    fun When_load_more_Then_next_page_is_appended() {
        bloc.onLoadMore()

        bloc.state.value.releases shouldBe history.take(PAGE_SIZE * 2)
        repository.pageRequests shouldBe listOf(0 to PAGE_SIZE, PAGE_SIZE to PAGE_SIZE)
    }

    @Test
    fun Given_last_page_loaded_When_load_more_Then_nothing_is_requested() {
        bloc.onLoadMore()
        bloc.onLoadMore()
        bloc.state.value.hasMore shouldBe false
        bloc.state.value.releases shouldBe history

        bloc.onLoadMore()

        repository.pageRequests.size shouldBe 3
    }

    @Test
    fun Given_cached_page_When_opened_offline_Then_cache_is_shown_with_an_error() {
        repository.cached = history.take(2)
        repository.failure = IllegalStateException("offline")

        val state = bloc.state.value

        state.releases shouldBe history.take(2)
        state.status shouldBe Status.Error
    }

    @Test
    fun Given_cached_page_When_first_page_loads_Then_cache_is_replaced_not_duplicated() {
        repository.cached = history.take(2)

        bloc.state.value.releases shouldBe history.take(PAGE_SIZE)
    }

    @Test
    fun Given_failed_load_When_retry_Then_page_loads() {
        repository.failure = IllegalStateException("offline")
        bloc.state.value.status shouldBe Status.Error

        repository.failure = null
        bloc.onRetry()

        bloc.state.value.releases shouldBe history.take(PAGE_SIZE)
        bloc.state.value.status shouldBe Status.Idle
    }

    @Test
    fun Given_load_more_failed_When_retry_Then_the_same_page_is_requested_again() {
        bloc.state.value.releases shouldBe history.take(PAGE_SIZE)
        repository.failure = IllegalStateException("offline")
        bloc.onLoadMore()
        bloc.state.value.status shouldBe Status.Error

        repository.failure = null
        bloc.onRetry()

        repository.pageRequests.last() shouldBe (PAGE_SIZE to PAGE_SIZE)
        bloc.state.value.releases shouldBe history.take(PAGE_SIZE * 2)
    }

    @Test
    fun Given_no_releases_When_opened_Then_empty_and_idle() {
        repository.releases = emptyList()

        bloc.state.value.releases shouldBe emptyList()
        bloc.state.value.status shouldBe Status.Idle
        bloc.state.value.hasMore shouldBe false
    }

    @Test
    fun When_back_Then_back_output() {
        bloc.onBack()

        output.values shouldBe listOf(ReleaseNotesBloc.Output.Back)
    }
}
