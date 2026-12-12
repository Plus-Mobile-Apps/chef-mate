package com.plusmobileapps.chefmate.recipe.core.scan

/** Stable test tags for the scan-recipe screen, shared with its UI-test robot. */
object ScanRecipeTestTags {
    const val SCREEN: String = "scan_recipe_screen"
    const val EMPTY_STATE: String = "scan_recipe_empty_state"
    const val TAKE_PHOTO: String = "scan_recipe_take_photo"
    const val CHOOSE_PHOTOS: String = "scan_recipe_choose_photos"
    const val CAROUSEL: String = "scan_recipe_carousel"
    const val SELECTED_PREVIEW: String = "scan_recipe_selected_preview"
    const val SET_COVER: String = "scan_recipe_set_cover"
    const val CLEAR_COVER: String = "scan_recipe_clear_cover"
    const val EXTRACT: String = "scan_recipe_extract"
    const val EXTRACTING: String = "scan_recipe_extracting"

    fun thumbnail(photoId: Long): String = "scan_recipe_thumbnail_$photoId"

    fun removePhoto(photoId: Long): String = "scan_recipe_remove_$photoId"
}
