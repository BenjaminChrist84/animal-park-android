import com.android.build.api.dsl.LibraryExtension
import io.github.benjaminchrist84.animalpark.buildlogic.configureKotlinAndroid
import io.github.benjaminchrist84.animalpark.buildlogic.configureKtlint
import io.github.benjaminchrist84.animalpark.buildlogic.derivedNamespace
import io.github.benjaminchrist84.animalpark.buildlogic.library
import io.github.benjaminchrist84.animalpark.buildlogic.libs
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies

/** `animalpark.android.library`: an Android library module. The namespace follows the Gradle path. */
class AndroidLibraryConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.library")
        configureKtlint()

        extensions.configure<LibraryExtension> {
            configureKotlinAndroid(this)
            namespace = derivedNamespace()
        }
        dependencies {
            add("testImplementation", libs.library("junit4"))
            add("testImplementation", libs.library("kotlin-test"))
            add("testImplementation", libs.library("kotlinx-coroutines-test"))
        }
    }
}
