@file:Suppress("FunctionName")

package com.plusmobileapps.chefmate.recipe.core.impl.scan

import com.arkivanov.decompose.DefaultComponentContext
import com.arkivanov.essenty.backhandler.BackDispatcher
import com.arkivanov.essenty.lifecycle.LifecycleRegistry
import com.arkivanov.essenty.lifecycle.resume
import com.plusmobileapps.chefmate.recipe.core.scan.ScanRecipeBloc
import com.plusmobileapps.chefmate.recipe.data.ExtractedRecipeData
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionError
import com.plusmobileapps.chefmate.recipe.data.RecipeExtractionException
import com.plusmobileapps.chefmate.recipe.data.RecipeImageInput
import com.plusmobileapps.chefmate.recipe.data.testing.FakePendingRecipePhotoStore
import com.plusmobileapps.chefmate.recipe.data.testing.FakeRecipeImageExtractor
import com.plusmobileapps.chefmate.testing.TestBlocContext
import com.plusmobileapps.chefmate.testing.TestConsumer
import com.plusmobileapps.chefmate.util.PickedImage
import io.kotest.matchers.collections.shouldBeEmpty
import io.kotest.matchers.nulls.shouldBeNull
import io.kotest.matchers.nulls.shouldNotBeNull
import io.kotest.matchers.shouldBe
import kotlin.test.Test

class ScanRecipeBlocImplTest {

    private val backDispatcher = BackDispatcher()
    private val context =
        TestBlocContext(
            componentContext =
                DefaultComponentContext(
                    lifecycle = LifecycleRegistry().apply { resume() },
                    backHandler = backDispatcher,
                ),
        )
    private val output = TestConsumer<ScanRecipeBloc.Output>()
    private val extractor = FakeRecipeImageExtractor()
    private val pendingPhotoStore = FakePendingRecipePhotoStore()

    private val bloc =
        ScanRecipeBlocImpl(
            context = context,
            output = output,
            viewModelFactory = {
                ScanRecipeViewModel(
                    mainContext = context.mainContext,
                    imageExtractor = extractor,
                    pendingPhotoStore = pendingPhotoStore,
                )
            },
        )

    private val extracted =
        ExtractedRecipeData(
            title = "Lasagna",
            description = null,
            ingredients = listOf("pasta", "sauce"),
            directions = listOf("layer", "bake"),
            imageUrl = null,
            sourceUrl = "",
            servings = 6,
            prepTime = null,
            cookTime = null,
            totalTime = null,
            calories = null,
        )

    private fun photo(seed: Byte, extension: String = "jpg") =
        PickedImage(bytes = byteArrayOf(seed, seed), fileExtension = extension)

    private val model
        get() = bloc.state.value

    @Test
    fun Initially_no_photos_and_cannot_extract() {
        model.photos.shouldBeEmpty()
        model.selectedPhoto.shouldBeNull()
        model.canExtract shouldBe false
    }

    @Test
    fun When_photos_added_Then_appended_in_order_and_newest_selected() {
        bloc.onPhotosAdded(listOf(photo(1)))
        bloc.onPhotosAdded(listOf(photo(2), photo(3)))

        model.photos.map { it.bytes.first() } shouldBe listOf<Byte>(1, 2, 3)
        model.selectedPhoto?.bytes?.first() shouldBe 3
        model.canExtract shouldBe true
    }

    @Test
    fun When_photos_exceed_cap_Then_extra_photos_dropped() {
        bloc.onPhotosAdded((1..ScanRecipeBloc.MAX_PHOTOS + 3).map { photo(it.toByte()) })

        model.photos.size shouldBe ScanRecipeBloc.MAX_PHOTOS
        model.canAddPhotos shouldBe false
    }

    @Test
    fun When_thumbnail_selected_Then_preview_follows() {
        bloc.onPhotosAdded(listOf(photo(1), photo(2)))
        val first = model.photos.first()

        bloc.onPhotoSelected(first.id)

        model.selectedPhoto shouldBe first
    }

    @Test
    fun When_selected_photo_removed_Then_neighbour_selected() {
        bloc.onPhotosAdded(listOf(photo(1), photo(2), photo(3)))
        val (first, second, third) = model.photos
        bloc.onPhotoSelected(second.id)

        bloc.onRemovePhotoClicked(second.id)

        model.photos shouldBe listOf(first, third)
        model.selectedPhoto shouldBe third
    }

    @Test
    fun When_cover_source_removed_Then_cover_cleared() {
        bloc.onPhotosAdded(listOf(photo(1), photo(2)))
        val source = model.photos.first()
        bloc.onCoverPhotoCropped(source.id, byteArrayOf(9))
        model.coverPhoto.shouldNotBeNull()

        bloc.onRemovePhotoClicked(source.id)

        model.coverPhoto.shouldBeNull()
    }

    @Test
    fun When_cover_cropped_then_cleared_Then_no_cover() {
        bloc.onPhotosAdded(listOf(photo(1)))
        bloc.onCoverPhotoCropped(model.photos.single().id, byteArrayOf(9))
        model.coverPhoto?.bytes?.toList() shouldBe listOf<Byte>(9)

        bloc.onClearCoverPhotoClicked()

        model.coverPhoto.shouldBeNull()
    }

    @Test
    fun When_extract_succeeds_Then_all_photos_sent_in_one_request_and_editor_opened() {
        extractor.response = extracted
        bloc.onPhotosAdded(listOf(photo(1), photo(2, extension = "png")))

        bloc.onExtractClicked()

        extractor.calls.single() shouldBe
            listOf(
                RecipeImageInput(bytes = byteArrayOf(1, 1), mimeType = "image/jpeg"),
                RecipeImageInput(bytes = byteArrayOf(2, 2), mimeType = "image/png"),
            )
        output.lastValue shouldBe
            ScanRecipeBloc.Output.Extracted(recipe = extracted, hasCoverPhoto = false)
        pendingPhotoStore.consume().shouldBeNull()
        model.isExtracting shouldBe false
    }

    @Test
    fun When_extract_succeeds_with_cover_Then_cover_handed_to_editor() {
        extractor.response = extracted
        bloc.onPhotosAdded(listOf(photo(1)))
        bloc.onCoverPhotoCropped(model.photos.single().id, byteArrayOf(7, 7, 7))

        bloc.onExtractClicked()

        output.lastValue shouldBe
            ScanRecipeBloc.Output.Extracted(recipe = extracted, hasCoverPhoto = true)
        val stashed = pendingPhotoStore.consume().shouldNotBeNull()
        stashed.bytes.toList() shouldBe listOf<Byte>(7, 7, 7)
        stashed.fileExtension shouldBe "jpg"
    }

    @Test
    fun When_extract_fails_Then_error_shown_photos_kept_and_dismissable() {
        extractor.error = RecipeExtractionException(RecipeExtractionError.INCOMPLETE_RECIPE)
        bloc.onPhotosAdded(listOf(photo(1)))

        bloc.onExtractClicked()

        model.error.shouldNotBeNull()
        model.photos.size shouldBe 1
        model.isExtracting shouldBe false
        output.values.shouldBeEmpty()

        bloc.onErrorDismissed()
        model.error.shouldBeNull()
    }

    @Test
    fun When_extract_clicked_without_photos_Then_nothing_requested() {
        bloc.onExtractClicked()

        extractor.calls.shouldBeEmpty()
    }

    @Test
    fun When_back_with_no_photos_Then_cancelled() {
        bloc.onBackClicked()

        output.lastValue shouldBe ScanRecipeBloc.Output.Cancelled
    }

    @Test
    fun When_back_with_photos_Then_discard_prompt_then_cancelled_on_confirm() {
        bloc.onPhotosAdded(listOf(photo(1)))

        bloc.onBackClicked()
        model.showDiscardDialog shouldBe true
        output.values.shouldBeEmpty()

        bloc.onDiscardConfirmed()
        output.lastValue shouldBe ScanRecipeBloc.Output.Cancelled
    }

    @Test
    fun When_discard_cancelled_Then_stays_with_photos() {
        bloc.onPhotosAdded(listOf(photo(1)))
        bloc.onBackClicked()

        bloc.onDiscardCancelled()

        model.showDiscardDialog shouldBe false
        model.photos.size shouldBe 1
        output.values.shouldBeEmpty()
    }

    @Test
    fun System_back_is_intercepted_only_once_photos_exist() {
        backDispatcher.back() shouldBe false

        bloc.onPhotosAdded(listOf(photo(1)))

        backDispatcher.back() shouldBe true
        model.showDiscardDialog shouldBe true
    }
}
