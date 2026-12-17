package io.github.benjaminchrist84.animalpark.buildlogic

import org.gradle.api.Project
import org.gradle.api.artifacts.VersionCatalog
import org.gradle.api.artifacts.VersionCatalogsExtension
import org.gradle.kotlin.dsl.getByType

/** The shared version catalog `gradle/libs.versions.toml`. */
val Project.libs: VersionCatalog
    get() = extensions.getByType<VersionCatalogsExtension>().named("libs")

internal fun VersionCatalog.version(alias: String): String = findVersion(alias).get().requiredVersion

internal fun VersionCatalog.library(alias: String) = findLibrary(alias).get()

/** Base namespace; module namespaces are derived from the Gradle path, e.g. `:core:domain` -> `<base>.core.domain`. */
internal const val BASE_NAMESPACE = "io.github.benjaminchrist84.animalpark"

internal fun Project.derivedNamespace(): String =
    BASE_NAMESPACE + path.replace(':', '.').replace('-', '_').trimEnd('.')
