plugins {
    alias(libs.plugins.animalpark.android.library)
    alias(libs.plugins.animalpark.android.room)
    alias(libs.plugins.animalpark.koin)
}

android {
    // The exported schemas, for the migration tests (MigrationTestHelper reads them as assets).
    sourceSets.getByName("test").assets.directories.add("$projectDir/schemas")
}

dependencies {
    implementation(libs.kotlinx.coroutines.core)
    testImplementation(libs.robolectric)
    testImplementation(libs.androidx.test.core)
    testImplementation(libs.turbine)
}
