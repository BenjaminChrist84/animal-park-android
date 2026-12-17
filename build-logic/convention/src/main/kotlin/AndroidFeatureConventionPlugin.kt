import io.github.benjaminchrist84.animalpark.buildlogic.libs
import io.github.benjaminchrist84.animalpark.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies
import org.gradle.kotlin.dsl.project

/**
 * `animalpark.android.feature`: a screen group or a mini-game. Features depend on `:core:*` only, never on each other.
 */
class AndroidFeatureConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("animalpark.android.library.compose")
        pluginManager.apply("animalpark.koin")

        dependencies {
            add("implementation", project(":core:model"))
            add("implementation", project(":core:domain"))
            add("implementation", project(":core:designsystem"))
            add("implementation", project(":core:ui"))
            add("implementation", project(":core:i18n"))
            add("implementation", project(":core:input"))

            add("implementation", libs.library("androidx-lifecycle-runtime-compose"))
            add("implementation", libs.library("androidx-lifecycle-viewmodel-compose"))
            add("implementation", libs.library("kotlinx-coroutines-android"))

            add("testImplementation", libs.library("turbine"))
        }
    }
}
