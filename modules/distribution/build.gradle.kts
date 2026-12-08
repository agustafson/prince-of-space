import com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar
import io.princeofspace.gradle.LEGACY_PACKAGE
import io.princeofspace.gradle.ReleaseArtifact
import io.princeofspace.gradle.ReleaseArtifact.*
import io.princeofspace.gradle.SPACE_FORMAT_PACKAGE
import io.princeofspace.gradle.describe
import org.gradle.api.attributes.Bundling
import org.gradle.api.attributes.DocsType
import org.gradle.api.attributes.LibraryElements
import org.gradle.api.attributes.java.TargetJvmVersion
import org.gradle.api.component.SoftwareComponentFactory
import org.gradle.api.file.ArchiveOperations
import javax.inject.Inject

plugins {
    `java-base`
    alias(libs.plugins.shadow)
    id("prince-of-space.publishing")
}

interface DistributionServices {
    @get:Inject val archives: ArchiveOperations
    @get:Inject val components: SoftwareComponentFactory
}

val services = objects.newInstance<DistributionServices>()
val releaseVersion = version.toString()
val releaseGroup = group.toString()

// Resolve only the selected JAR from the producing project. Shadow must not resolve its dependencies.
fun releaseInput(name: String, artifact: ReleaseArtifact, elements: String) = configurations.resolvable(name) {
    isTransitive = false
    dependencies.addLater(provider { project.dependencies.project(":${artifact.module}").apply { targetConfiguration = elements } })
}

val relocatedJars = ReleaseArtifact.entries.associateWith { artifact ->
    val binary = releaseInput("${artifact.module}ReleaseBinary", artifact, "releaseBinaryElements")
    tasks.register<ShadowJar>("relocate${artifact.name.lowercase().replaceFirstChar(Char::uppercase)}Jar") {
        archiveBaseName.set(artifact.id)
        archiveVersion.set(releaseVersion)
        destinationDirectory.set(layout.buildDirectory.dir("libs"))
        configurations.set(binary.map { listOf(it) })
        exclude("META-INF/MANIFEST.MF")
        relocate(LEGACY_PACKAGE, SPACE_FORMAT_PACKAGE)
        mergeServiceFiles()
        if (artifact == BUNDLED || artifact == CLI) {
            manifest.attributes("Implementation-Title" to artifact.id, "Implementation-Version" to releaseVersion)
        }
        if (artifact == CLI) {
            mainClass.set("$SPACE_FORMAT_PACKAGE.cli.Main")
        }
    }
}

val coreApi = configurations.dependencyScope("relocatedCoreApi").get()
val coreImplementation = configurations.dependencyScope("relocatedCoreImplementation").get()
val spotlessExternal = configurations.dependencyScope("relocatedSpotlessExternal").get()
val spotlessCore = configurations.dependencyScope("relocatedSpotlessCore").get()
val cliExternal = configurations.dependencyScope("relocatedCliExternal").get()

dependencies {
    add(coreApi.name, libs.bundles.prince.core.api)
    add(coreImplementation.name, libs.javaparser.core)
    add(spotlessExternal.name, libs.spotless.lib)
    add(spotlessCore.name, "$releaseGroup:${CORE.id}:$releaseVersion")
    add(cliExternal.name, libs.picocli)
}

val coreDocsClasspath = configurations.resolvable("coreDocsClasspath") {
    extendsFrom(coreApi, coreImplementation)
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}
val spotlessDocsClasspath = configurations.resolvable("spotlessDocsClasspath") {
    extendsFrom(spotlessExternal)
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}
val cliDocsClasspath = configurations.resolvable("cliDocsClasspath") {
    extendsFrom(cliExternal)
    attributes { attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME)) }
}

val generatedDocs = listOf(CORE, SPOTLESS, CLI).associateWith { artifact ->
    val name = artifact.name.lowercase()
    val sources = files(releaseInput("${name}ReleaseSources", artifact, "sourcesElements"))
    val archives = services.archives
    val legacyPath = LEGACY_PACKAGE.replace('.', '/')
    val relocatedPath = SPACE_FORMAT_PACKAGE.replace('.', '/')
    val relocateSources = tasks.register<Sync>("${name}RelocateSources") {
        from(sources.elements.map { jars -> jars.map { archives.zipTree(it.asFile) } })
        into(layout.buildDirectory.dir("generated/${name}Sources"))
        exclude("META-INF/MANIFEST.MF")
        includeEmptyDirs = false
        filteringCharset = "UTF-8"
        filesMatching("**/*.java") {
            path = path.replace(legacyPath, relocatedPath)
            filter { line -> line.replace(LEGACY_PACKAGE, SPACE_FORMAT_PACKAGE) }
        }
    }
    val javadoc = tasks.register<Javadoc>("${name}RelocatedJavadoc") {
        val javaToolchains = project.extensions.getByType<JavaToolchainService>()
        javadocTool.set(javaToolchains.javadocToolFor { languageVersion.set(JavaLanguageVersion.of(21)) })
        source(relocateSources)
        classpath = when (artifact) {
            CORE -> files(coreDocsClasspath)
            SPOTLESS -> files(relocatedJars.getValue(CORE), coreDocsClasspath, spotlessDocsClasspath)
            CLI -> files(relocatedJars.getValue(CORE), coreDocsClasspath, cliDocsClasspath)
            else -> error("No Javadoc task for ${artifact.id}")
        }
        setDestinationDir(layout.buildDirectory.dir("docs/${name}Javadoc").get().asFile)
        options.encoding = "UTF-8"
    }
    relocateSources to javadoc
}

val documentation = ReleaseArtifact.entries.associateWith { artifact ->
    val name = artifact.name.lowercase()
    val (sources, javadoc) = generatedDocs.getValue(if (artifact == BUNDLED) CORE else artifact)
    val sourcesJar = tasks.register<Jar>("${name}RelocatedSourcesJar") {
        archiveBaseName.set(artifact.id)
        archiveVersion.set(releaseVersion)
        archiveClassifier.set("sources")
        from(sources)
    }
    val javadocJar = tasks.register<Jar>("${name}RelocatedJavadocJar") {
        archiveBaseName.set(artifact.id)
        archiveVersion.set(releaseVersion)
        archiveClassifier.set("javadoc")
        from(javadoc)
    }
    sourcesJar to javadocJar
}

// Publish thin JARs with dependency scopes and the matching documentation variants.
fun libraryComponent(artifact: ReleaseArtifact, sources: TaskProvider<Jar>, javadoc: TaskProvider<Jar>) =
    services.components.adhoc(artifact.name.lowercase()).apply {
        for ((usage, scope) in listOf(Usage.JAVA_API to "compile", Usage.JAVA_RUNTIME to "runtime")) {
            val variant = configurations.consumable("${name}${scope.replaceFirstChar(Char::uppercase)}Elements") {
                attributes {
                    attribute(Usage.USAGE_ATTRIBUTE, objects.named(usage))
                    attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
                    attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
                    attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
                    attribute(TargetJvmVersion.TARGET_JVM_VERSION_ATTRIBUTE, 17)
                }
                outgoing.artifact(relocatedJars.getValue(artifact))
                if (artifact == CORE) {
                    extendsFrom(coreApi)
                    if (scope == "runtime") extendsFrom(coreImplementation)
                } else if (scope == "runtime") {
                    extendsFrom(spotlessCore, spotlessExternal)
                }
            }
            addVariantsFromConfiguration(variant.get()) { mapToMavenScope(scope) }
        }
        for ((type, jar) in listOf(DocsType.SOURCES to sources, DocsType.JAVADOC to javadoc)) {
            val variant = configurations.consumable("${name}${type.replaceFirstChar(Char::uppercase)}Elements") {
                attributes {
                    attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
                    attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.DOCUMENTATION))
                    attribute(DocsType.DOCS_TYPE_ATTRIBUTE, objects.named(type))
                    attribute(Bundling.BUNDLING_ATTRIBUTE, objects.named(Bundling.EXTERNAL))
                }
                outgoing.artifact(jar)
            }
            addVariantsFromConfiguration(variant.get()) { }
        }
        project.components.add(this)
    }

publishing {
    for (artifact in ReleaseArtifact.entries) {
        val (sources, javadoc) = documentation.getValue(artifact)
        val component = if (artifact == CORE || artifact == SPOTLESS) libraryComponent(artifact, sources, javadoc) else null
        publications.register<MavenPublication>(artifact.name.lowercase()) {
            describe(artifact)
            if (component != null) {
                from(component)
            } else {
                artifact(relocatedJars.getValue(artifact))
                artifact(sources)
                artifact(javadoc)
            }
        }
    }
}
