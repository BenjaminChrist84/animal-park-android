package io.github.benjaminchrist84.animalpark.buildlogic

import org.gradle.api.Project
import org.gradle.kotlin.dsl.configure
import org.gradle.kotlin.dsl.dependencies
import org.jlleitschuh.gradle.ktlint.KtlintExtension
import org.jlleitschuh.gradle.ktlint.reporter.ReporterType

/**
 * ktlint with the rules from `.editorconfig` plus the Compose rules (io.nlopez.compose.rules).
 * `ktlintCheck` is part of `check` (and so of `build`); `ktlintFormat` fixes what it can.
 */
internal fun Project.configureKtlint() {
    pluginManager.apply("org.jlleitschuh.gradle.ktlint")
    extensions.configure<KtlintExtension> {
        version.set(libs.version("ktlint"))
        reporters {
            reporter(ReporterType.PLAIN)
            reporter(ReporterType.CHECKSTYLE)
        }
        filter {
            exclude { it.file.path.contains("/build/") }
        }
    }
    dependencies {
        add("ktlintRuleset", libs.library("compose-rules-ktlint"))
    }
}
