import io.princeofspace.gradle.LEGACY_GROUP
import io.princeofspace.gradle.ReleaseArtifact
import io.princeofspace.gradle.describe

plugins {
    `java-library`
    alias(libs.plugins.shadow)
    id("prince-of-space.publishing")
}

dependencies {
    implementation(project(":core"))
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
}

tasks.test {
    useJUnitPlatform()
    dependsOn(tasks.shadowJar)
    systemProperty(
        "bundled.jar.path",
        tasks.shadowJar.get().archiveFile.get().asFile.absolutePath,
    )
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveBaseName.set("prince-of-space-bundled")
    archiveClassifier.set("")
    mergeServiceFiles()
    relocate("com.github.javaparser", "io.princeofspace.shaded.com.github.javaparser")
    relocate("org.slf4j", "io.princeofspace.shaded.org.slf4j")
    relocate("org.jspecify", "io.princeofspace.shaded.org.jspecify")
    manifest {
        attributes["Implementation-Title"] = "prince-of-space-bundled"
        attributes["Implementation-Version"] = project.version.toString()
    }
    // Ensure the shadow JAR is the main artifact consumers resolve
    dependsOn(project(":core").tasks.named("jar"))
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = LEGACY_GROUP
            describe(ReleaseArtifact.BUNDLED)
            artifact(tasks.shadowJar)
            artifact(tasks.named("sourcesJar"))
            artifact(tasks.named("javadocJar"))
        }
    }
}

configurations.named("releaseBinaryElements") {
    outgoing.artifact(tasks.shadowJar)
}

