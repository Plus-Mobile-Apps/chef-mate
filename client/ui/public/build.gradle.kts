plugins {
    alias(libs.plugins.kmpLibrary)
    alias(libs.plugins.compose)
}

kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.text.public)
            api(libs.arkivanov.decompose.core)
            api(libs.arkivanov.decompose.compose.extensions)
            api(libs.compose.material.expressive)
            api(libs.coil.compose)
            api(libs.coil.network.ktor3)
            implementation(compose.components.resources)
            // Backdrop blur for the glass navigation surfaces and the frosted
            // header/toolbar chrome. Kept as `implementation` (not `api`) —
            // AppBackdrop wraps HazeState so no Haze type leaks into this
            // module's public signatures.
            implementation(libs.haze)
            implementation(libs.haze.blur)
            implementation(libs.haze.glass)
        }
        // compose-rich-editor publishes no macOS artifact, so the targets that have it share the
        // implementation of RichMarkdownField from src/richEditorMain; macosMain has its own.
        listOf(androidMain.get(), jvmMain.get(), getByName("iosMain")).forEach { sourceSet ->
            sourceSet.kotlin.srcDir("src/richEditorMain/kotlin")
            sourceSet.dependencies { implementation(libs.richeditor.compose) }
        }
        jvmTest.dependencies {
            @OptIn(org.jetbrains.compose.ExperimentalComposeLibrary::class)
            implementation(compose.uiTest)
        }
    }
}

compose { resources { publicResClass = true } }

plusLibrary {
    namespace = "com.plusmobileapps.chefmate.ui"
    enableTesting = true
}
