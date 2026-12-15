package com.plusmobileapps.chefmate.aichat.impl

/** Desktop has no on-device model. */
internal actual fun platformOnDeviceLanguageModel(): OnDeviceLanguageModel =
    UnavailableOnDeviceLanguageModel
