package com.plusmobileapps.chefmate.di

import com.russhwolf.settings.Settings
import com.russhwolf.settings.boolean
import com.russhwolf.settings.int
import dev.zacsweers.metro.Inject
import dev.zacsweers.metro.SingleIn
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow

/**
 * Reading preferences for Cook Mode's ingredient and step text: a stepped size multiplier and a
 * bold / high-contrast toggle for reading at arm's length. Persisted app-wide, like
 * [KeepScreenOnRepository], so every recipe opens at the same size.
 */
@Inject
@SingleIn(AppScope::class)
class CookTextPreferencesRepository(settings: Settings) {
    private var stepPref by settings.int(KEY_STEP, defaultValue = 0)
    private var boldPref by settings.boolean(KEY_BOLD, defaultValue = false)

    private val _textScale = MutableStateFlow(scaleFor(stepPref))
    /** The current multiplier, one of [TEXT_SCALES]. */
    val textScale: StateFlow<Float> = _textScale.asStateFlow()

    private val _boldText = MutableStateFlow(boldPref)
    val boldText: StateFlow<Boolean> = _boldText.asStateFlow()

    fun increaseTextSize() = setStep(currentStep() + 1)

    fun decreaseTextSize() = setStep(currentStep() - 1)

    fun toggleBoldText() {
        val newValue = !_boldText.value
        boldPref = newValue
        _boldText.value = newValue
    }

    private fun currentStep(): Int = TEXT_SCALES.indexOf(_textScale.value).coerceAtLeast(0)

    private fun setStep(step: Int) {
        val clamped = step.coerceIn(0, TEXT_SCALES.lastIndex)
        stepPref = clamped
        _textScale.value = TEXT_SCALES[clamped]
    }

    companion object {
        /** The selectable text size steps, smallest first. */
        val TEXT_SCALES: List<Float> = listOf(1.0f, 1.25f, 1.5f, 1.75f)

        private const val KEY_STEP = "cook_mode_text_size_step"
        private const val KEY_BOLD = "cook_mode_bold_text"

        private fun scaleFor(step: Int): Float =
            TEXT_SCALES[step.coerceIn(0, TEXT_SCALES.lastIndex)]
    }
}
