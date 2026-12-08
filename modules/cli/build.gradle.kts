import io.princeofspace.gradle.LEGACY_GROUP
import io.princeofspace.gradle.ReleaseArtifact
import io.princeofspace.gradle.describe

plugins {
    `java-library`
    alias(libs.plugins.shadow)
    id("prince-of-space.publishing")
}

base {
    archivesName.set("prince-of-space-cli")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.javaparser.core)
    implementation(libs.picocli)
    runtimeOnly(libs.slf4j.simple)
    testImplementation(platform(libs.junit.bom))
    testImplementation(libs.junit.jupiter.api)
    testRuntimeOnly(libs.junit.jupiter.engine)
    testRuntimeOnly(libs.junit.platform.launcher)
    testImplementation(libs.assertj.core)
}

tasks.test {
    useJUnitPlatform()
    finalizedBy(tasks.jacocoTestReport)
}

tasks.jacocoTestReport {
    dependsOn(tasks.test)
    reports {
        xml.required.set(true)
        html.required.set(true)
    }
}

tasks.jacocoTestCoverageVerification {
    dependsOn(tasks.test)
    violationRules {
        rule {
            limit {
                counter = "LINE"
                value = "COVEREDRATIO"
                minimum = BigDecimal(0.55)
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

tasks.jar {
    // Plain jar isn't published; keep its output filename off both the shadowJar's path and the
    // "prince-of-space-cli-*.jar" glob the VS Code extension scans for (see formatter.ts), so the
    // two jar tasks never race to write the same file and the IDE never picks up the unshaded jar.
    // (Gradle flags the path collision as an implicit-dependency validation problem since it can
    // otherwise publish/sign the wrong jar depending on task order.)
    archiveBaseName.set("cli")
}

tasks.named<com.github.jengelman.gradle.plugins.shadow.tasks.ShadowJar>("shadowJar") {
    archiveBaseName.set("prince-of-space-cli")
    archiveClassifier.set("")
    mergeServiceFiles()
    manifest {
        attributes["Main-Class"] = "io.princeofspace.cli.Main"
        attributes["Implementation-Title"] = "prince-of-space-cli"
        attributes["Implementation-Version"] = project.version.toString()
    }
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = LEGACY_GROUP
            describe(ReleaseArtifact.CLI)
            artifact(tasks.shadowJar)
            artifact(tasks.named("sourcesJar"))
            artifact(tasks.named("javadocJar"))
        }
    }
}

configurations.named("releaseBinaryElements") {
    outgoing.artifact(tasks.shadowJar)
}
