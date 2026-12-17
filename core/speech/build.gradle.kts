plugins {
    alias(libs.plugins.animalpark.android.library)
    alias(libs.plugins.animalpark.koin)
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.lifecycle.process)
    implementation(libs.kotlinx.coroutines.core)
}
