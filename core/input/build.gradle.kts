plugins {
    alias(libs.plugins.animalpark.android.library.compose)
    alias(libs.plugins.animalpark.koin)
}

dependencies {
    implementation(libs.androidx.activity.compose)
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.turbine)
}
