package io.princeofspace.gradle

import org.gradle.api.publish.maven.MavenPublication
import org.gradle.kotlin.dsl.assign

const val LEGACY_GROUP = "io.github.agustafson.princeofspace"
const val LEGACY_PACKAGE = "io.princeofspace"
const val SPACE_FORMAT_PACKAGE = "io.github.spaceformat.princeofspace"

enum class ReleaseArtifact(val module: String, val description: String) {
    CORE("core", "Deterministic Java source formatter (core library)"),
    BUNDLED("core-bundled", "Shaded prince-of-space with no transitive dependencies"),
    SPOTLESS("spotless", "Spotless FormatterStep integration for prince-of-space"),
    CLI("cli", "Self-contained CLI for prince-of-space, runnable via java -jar"),
    ;

    val id: String get() = "prince-of-space-${name.lowercase()}"
}

fun MavenPublication.describe(artifact: ReleaseArtifact) {
    artifactId = artifact.id
    pom.name = artifact.id
    pom.description = artifact.description
}
