plugins { alias(libs.plugins.kmpLibrary) }

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.releasenotes.public)
            implementation(libs.kotlin.coroutines.core)
        }
    }
}

plusLibrary { namespace = "com.plusmobileapps.chefmate.releasenotes.testing" }
