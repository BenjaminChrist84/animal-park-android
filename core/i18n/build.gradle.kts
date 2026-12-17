plugins {
    alias(libs.plugins.animalpark.android.library.compose)
    alias(libs.plugins.animalpark.koin)
}

dependencies {
    api(projects.core.model)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
}
