package com.plusmobileapps.chefmate.cook.impl

import com.plusmobileapps.chefmate.cook.data.CookingProgress

/**
 * True while mise en place is the current part of the walkthrough: not finished or skipped, still
 * before the first step (a session cooked past it in another layout skips it), and the recipe has
 * ingredients ([prepIngredients]) to gather.
 */
internal fun CookingProgress.isPrepping(prepIngredients: List<Int>): Boolean =
    !isPrepDone && currentStep == 0 && prepIngredients.isNotEmpty()
