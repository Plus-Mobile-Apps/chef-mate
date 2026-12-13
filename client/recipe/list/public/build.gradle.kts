plugins {
    alias(libs.plugins.kmpLibrary)
    alias(libs.plugins.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(libs.kotlin.coroutines.core)
            api(libs.arkivanov.decompose.core)
            api(projects.client.shared)
            implementation(compose.components.resources)
            implementation(projects.client.ui.public)
            implementation(projects.client.subscription.public)
            implementation(projects.client.recipe.data.public)
            implementation(projects.client.util.public)
            api(projects.client.text.public)
            api(projects.client.recipebook.data.public)
        }
    }
}

compose { resources { publicResClass = true } }

plusLibrary { namespace = "com.plusmobileapps.chefmate.recipe.list" }
