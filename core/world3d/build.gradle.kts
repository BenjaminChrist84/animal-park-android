plugins {
    alias(libs.plugins.animalpark.android.library.compose)
}

dependencies {
    api(projects.core.model)
    implementation(libs.androidx.lifecycle.runtime.compose)
    // Filament is used directly, only in this module (ADR 0004). Materials come from gltfio's ubershaders, the
    // math (camera, picking, routing) is our own, so filament-utils is not needed.
    implementation(libs.filament.android)
    implementation(libs.filament.gltfio.android)
}
