import com.android.build.api.dsl.ApplicationExtension
import io.github.benjaminchrist84.animalpark.buildlogic.configureCompose
import io.github.benjaminchrist84.animalpark.buildlogic.configureKotlinAndroid
import io.github.benjaminchrist84.animalpark.buildlogic.configureKtlint
import io.github.benjaminchrist84.animalpark.buildlogic.libs
import io.github.benjaminchrist84.animalpark.buildlogic.version
import org.gradle.api.Plugin
import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure

/** `animalpark.android.application`: the `:app` module, with Compose. */
class AndroidApplicationConventionPlugin : Plugin<Project> {
    override fun apply(target: Project) = with(target) {
        pluginManager.apply("com.android.application")
        pluginManager.apply("org.jetbrains.kotlin.plugin.compose")

        extensions.configure<ApplicationExtension> {
            configureKotlinAndroid(this)
            defaultConfig.targetSdk = libs.version("androidTargetSdk").toInt()
            buildFeatures.compose = true
        }
        configureCompose()
        configureKtlint()
    }
}
