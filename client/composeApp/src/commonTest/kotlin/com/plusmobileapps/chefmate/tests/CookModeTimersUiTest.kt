package com.plusmobileapps.chefmate.tests

import androidx.compose.ui.test.ExperimentalTestApi
import com.plusmobileapps.chefmate.cook.robots.cookMode
import com.plusmobileapps.chefmate.fakes.RecordingCookTimerAlarmScheduler
import com.plusmobileapps.chefmate.fixtures.TestRecipes
import com.plusmobileapps.chefmate.harness.TestUserState
import com.plusmobileapps.chefmate.harness.grantNotificationPermission
import com.plusmobileapps.chefmate.harness.runRootBlocTest
import com.plusmobileapps.chefmate.recipe.core.robots.recipeDetail
import com.plusmobileapps.chefmate.recipe.list.robots.recipeList
import kotlin.test.BeforeTest
import kotlin.test.Test
import kotlin.test.assertEquals
import kotlin.test.assertTrue

@OptIn(ExperimentalTestApi::class)
class CookModeTimersUiTest {

    // TestRecipes.withoutDescriptionOrImage ("Lasagna") says "bake at 375°F for 45 minutes".
    private val lasagna = TestRecipes.withoutDescriptionOrImage

    @BeforeTest
    fun setUp() {
        // Otherwise the first timer opens Android's notification permission dialog over Cook Mode.
        grantNotificationPermission()
    }

    @Test
    fun step_duration_starts_a_timer_that_can_be_paused_and_dismissed() =
        runRootBlocTest(userState = TestUserState.Authenticated(recipes = listOf(lasagna))) {
            component ->
            val alarms = component.cookTimerAlarmScheduler as RecordingCookTimerAlarmScheduler

            recipeList().clickRecipe(lasagna.title)
            recipeDetail().awaitDisplayed().tapCookMode()

            cookMode().awaitDisplayed().tapStepTimer("45 minutes").assertRunningTimerShown("Step 1")
            waitForIdle()
            assertEquals(45 * 60 * 1000L, alarms.scheduled.values.single().durationMillis)

            cookMode().tapRunningTimer("Step 1").assertRunningTimerPaused("Step 1")
            waitForIdle()
            assertTrue(alarms.scheduled.isEmpty(), "pausing cancels the notification")

            cookMode().dismissRunningTimer("Step 1").assertNoRunningTimers()
        }
}
