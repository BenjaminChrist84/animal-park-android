plugins {
    alias(libs.plugins.animalpark.android.library)
    alias(libs.plugins.animalpark.koin)
}

dependencies {
    implementation(libs.androidx.datastore.preferences)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.android)
    testImplementation(libs.turbine)
}
