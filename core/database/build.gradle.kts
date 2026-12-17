plugins {
    alias(libs.plugins.animalpark.android.library)
    alias(libs.plugins.animalpark.android.room)
    alias(libs.plugins.animalpark.koin)
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
}
