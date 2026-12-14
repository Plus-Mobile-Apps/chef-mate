package com.plusmobileapps.chefmate.cook.ui

/** Test tags for Cook Mode, used by `CookModeRobot`. */
object CookModeTestTags {
    const val SCREEN: String = "cook_mode_screen"

    /** A step's timer chip: "start a timer" before it exists, then that timer's countdown. */
    const val STEP_TIMER: String = "cook_mode_step_timer"

    /** A running timer in the bottom bar (tablet) or the peek row (phone). */
    const val RUNNING_TIMER: String = "cook_mode_running_timer"

    /** The ✕ on a [RUNNING_TIMER]. */
    const val RUNNING_TIMER_DISMISS: String = "cook_mode_running_timer_dismiss"
}
