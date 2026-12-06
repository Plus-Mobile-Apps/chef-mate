plugins {
    alias(libs.plugins.kmpLibrary)
    alias(libs.plugins.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies { implementation(projects.client.releasenotes.public) }
    }
}

plusLibrary {
    namespace = "com.plusmobileapps.chefmate.releasenotes.robots"
    uiTest = true
}
