plugins {
    alias(libs.plugins.animalpark.android.library.compose)
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.compose.material3.adaptive)
}
