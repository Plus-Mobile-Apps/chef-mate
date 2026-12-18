package com.plusmobileapps.chefmate.cook.ui

/** Test tags for [CookModeScreen], used by the cook mode UI test robot. */
object CookModeTestTags {
    const val SCREEN = "cookMode.screen"
    /** The control that opens the layout choices: the layout button, or on phones the overflow. */
    const val LAYOUT_MENU = "cookMode.layoutMenu"
    const val STEP_PROGRESS = "cookMode.stepProgress"
    const val STEP_LIST = "cookMode.stepList"
    const val STEP_TEXT = "cookMode.stepText"
    const val STEP_INGREDIENTS = "cookMode.stepIngredients"
    const val STEP_BACK = "cookMode.stepBack"
    const val STEP_NEXT = "cookMode.stepNext"
    /** Mise en place: "Mise en place · 2 of 9" above the ingredient list. */
    const val PREP_PROGRESS = "cookMode.prepProgress"
    const val PREP_LIST = "cookMode.prepList"
    /** Mise en place: the current ingredient's text. */
    const val PREP_INGREDIENT = "cookMode.prepIngredient"
    /** Mise en place: the steps that use the current ingredient. */
    const val PREP_USED_IN = "cookMode.prepUsedIn"
    const val PREP_SKIP = "cookMode.prepSkip"
    /** The microphone toggle in the walkthrough's Back/Next bar. */
    const val VOICE_CONTROL = "cookMode.voiceControl"
    const val DONE = "cookMode.done"
    const val DONE_FINISH = "cookMode.doneFinish"
    const val DONE_NOTE = "cookMode.doneNote"
    const val DONE_SAVE_NOTE = "cookMode.doneSaveNote"
    /** A step's timer chip: "start a timer" before it exists, then that timer's countdown. */
    const val STEP_TIMER = "cookMode.stepTimer"
    /** The floating button in the bottom-right corner that opens the [TIMERS_MENU]. */
    const val TIMERS_BUTTON = "cookMode.timersButton"
    /** The dropdown of every timer, opened from [TIMERS_BUTTON]. */
    const val TIMERS_MENU = "cookMode.timersMenu"
    /** A timer's row in the [TIMERS_MENU]: tap to pause or resume. */
    const val RUNNING_TIMER = "cookMode.runningTimer"
    /** The ✕ on a [RUNNING_TIMER]. */
    const val RUNNING_TIMER_DISMISS = "cookMode.runningTimerDismiss"
    /** The pencil on a [RUNNING_TIMER], opening the [TIMER_EDIT_DIALOG]. */
    const val RUNNING_TIMER_EDIT = "cookMode.runningTimerEdit"
    const val TIMER_EDIT_DIALOG = "cookMode.timerEditDialog"
    const val TIMER_EDIT_MINUTES = "cookMode.timerEditMinutes"
    const val TIMER_EDIT_SECONDS = "cookMode.timerEditSeconds"
    const val TIMER_EDIT_SAVE = "cookMode.timerEditSave"
}
