plugins {
    alias(libs.plugins.animalpark.android.application)
    alias(libs.plugins.animalpark.koin)
    alias(libs.plugins.kotlin.serialization)
}

android {
    namespace = "io.github.benjaminchrist84.animalpark"

    defaultConfig {
        applicationId = "io.github.benjaminchrist84.animalpark"
        versionCode = 1
        versionName = "0.1.0"
    }

    buildFeatures {
        buildConfig = true
    }

    buildTypes {
        release {
            isMinifyEnabled = true
            isShrinkResources = true
            proguardFiles(getDefaultProguardFile("proguard-android-optimize.txt"), "proguard-rules.pro")
        }
    }

    // The language is switched in the app per profile, so every language must be in the base APK.
    bundle {
        language {
            enableSplit = false
        }
    }
}

dependencies {
    implementation(projects.core.data)
    implementation(projects.core.designsystem)
    implementation(projects.core.domain)
    implementation(projects.core.i18n)
    implementation(projects.core.input)
    implementation(projects.core.model)
    implementation(projects.core.sound)
    implementation(projects.core.speech)
    implementation(projects.core.ui)
    implementation(projects.core.world3d)

    implementation(projects.feature.bear)
    implementation(projects.feature.beaver)
    implementation(projects.feature.bee)
    implementation(projects.feature.chameleon)
    implementation(projects.feature.dog)
    implementation(projects.feature.elephant)
    implementation(projects.feature.fox)
    implementation(projects.feature.frog)
    implementation(projects.feature.octopus)
    implementation(projects.feature.owl)
    implementation(projects.feature.parrot)
    implementation(projects.feature.penguin)
    implementation(projects.feature.rabbit)
    implementation(projects.feature.rooster)
    implementation(projects.feature.squirrel)
    implementation(projects.feature.island)
    implementation(projects.feature.parentarea)
    implementation(projects.feature.profiles)

    implementation(libs.androidx.activity.compose)
    implementation(libs.androidx.core.ktx)
    implementation(libs.androidx.lifecycle.runtime.compose)
    implementation(libs.androidx.lifecycle.viewmodel.compose)
    implementation(libs.androidx.lifecycle.viewmodel.navigation3)
    implementation(libs.androidx.navigation3.runtime)
    implementation(libs.androidx.navigation3.ui)
    implementation(libs.kotlinx.serialization.core)

    testImplementation(libs.junit4)
    testImplementation(libs.kotlin.test)
    testImplementation(libs.androidx.lifecycle.viewmodel.compose)
    testImplementation(libs.androidx.datastore.preferences)
}
