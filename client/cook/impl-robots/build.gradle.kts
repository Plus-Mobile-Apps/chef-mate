plugins {
    alias(libs.plugins.kmpLibrary)
    alias(libs.plugins.compose)
}

kotlin { sourceSets { commonMain.dependencies { implementation(projects.client.cook.public) } } }

plusLibrary {
    namespace = "com.plusmobileapps.chefmate.cook.robots"
    uiTest = true
}
