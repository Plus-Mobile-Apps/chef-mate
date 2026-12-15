plugins { alias(libs.plugins.kmpLibrary) }

// Store-screenshot mode: the fakes and seeded content shared by the iOS and Android screenshot
// graphs (IosScreenshotApplicationComponent, AndroidScreenshotApplicationComponent). Only debug
// builds reach it: iOS gates it on Platform.isDebugBinary, Android pulls it in via
// debugImplementation.
kotlin {
    sourceSets {
        commonMain.dependencies {
            api(projects.client.shared)
            api(projects.client.database.core)
            api(projects.client.auth.data.public)
            api(projects.client.auth.data.testing)
            api(projects.client.browser.public)
            api(projects.client.family.data.public)
            api(projects.client.family.data.testing)
            api(projects.client.featureflag.public)
            api(projects.client.featureflag.testing)
            api(projects.client.grocery.data.public)
            api(projects.client.grocery.data.testing)
            api(projects.client.meal.data.public)
            api(projects.client.recipe.data.public)
            api(projects.client.recipebook.data.public)
            api(projects.client.recipebook.data.testing)
            api(projects.client.releasenotes.public)
            api(projects.client.releasenotes.testing)
            api(projects.client.subscription.public)
            api(projects.client.subscription.testing)
            implementation(libs.kotlinx.datetime)
            implementation(libs.supabase.client)
            implementation(libs.supabase.auth)
            implementation(libs.supabase.postgrest)
            implementation(libs.supabase.realtime)
            implementation(libs.supabase.storage)
            implementation(libs.supabase.functions)
        }
    }
}

plusLibrary {
    namespace = "com.plusmobileapps.chefmate.screenshot"
    enableDi = true
}
