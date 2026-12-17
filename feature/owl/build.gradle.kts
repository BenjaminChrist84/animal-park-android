plugins {
    alias(libs.plugins.animalpark.android.feature)
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.pictures)
    implementation(projects.core.speech)
    implementation(projects.core.sound)
    implementation(projects.core.input)
    implementation(projects.core.ui)
    implementation(libs.androidx.compose.ui.tooling.preview)
    debugImplementation(libs.androidx.compose.ui.tooling)
}
