import io.github.benjaminchrist84.animalpark.buildlogic.libs
import io.github.benjaminchrist84.animalpark.buildlogic.library
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.dependencies

/**
 * `animalpark.koin`: Koin for dependency injection. Apply after the Android or JVM convention plugin;
 * Android modules also get the Android and Compose integrations.
 */
class KoinConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        val isAndroid = pluginManager.hasPlugin("com.android.library") ||
            pluginManager.hasPlugin("com.android.application")
        dependencies {
            val bom = libs.library("koin-bom")
            add("implementation", platform(bom))
            add("testImplementation", platform(bom))
            add("implementation", libs.library("koin-core"))
            if (isAndroid) {
                add("implementation", libs.library("koin-android"))
                add("implementation", libs.library("koin-androidx-compose"))
            }
            add("testImplementation", libs.library("koin-test"))
            add("testImplementation", libs.library("koin-test-junit4"))
        }
    }
}
