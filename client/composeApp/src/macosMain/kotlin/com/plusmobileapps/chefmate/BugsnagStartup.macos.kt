package com.plusmobileapps.chefmate

/** bugsnag-kmp has no macOS artifact, so crash reporting is off in the native Mac app for now. */
actual class BugsnagInitializer {
    actual fun initialize(apiKey: String) = Unit
}
