plugins {
    alias(libs.plugins.animalpark.android.library.compose)
}

dependencies {
    api(projects.core.designsystem)
    api(projects.core.domain)
    api(projects.core.i18n)
    api(projects.core.input)
}
