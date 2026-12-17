import io.github.benjaminchrist84.animalpark.buildlogic.configureKotlinJvm
import io.github.benjaminchrist84.animalpark.buildlogic.configureKtlint
import io.github.benjaminchrist84.animalpark.buildlogic.library
import io.github.benjaminchrist84.animalpark.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/** `animalpark.jvm.library`: pure Kotlin without Android, checked by Android Lint as well. */
class JvmLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("org.jetbrains.kotlin.jvm")
        pluginManager.apply("com.android.lint")
        configureKotlinJvm()
        configureKtlint()
        dependencies {
            add("testImplementation", libs.library("junit4"))
            add("testImplementation", libs.library("kotlin-test"))
            add("testImplementation", libs.library("kotlinx-coroutines-test"))
        }
    }
}
