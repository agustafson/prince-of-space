import io.princeofspace.gradle.LEGACY_GROUP
import io.princeofspace.gradle.ReleaseArtifact
import io.princeofspace.gradle.describe

plugins {
    `java-library`
    id("prince-of-space.publishing")
}

base {
    archivesName.set("prince-of-space-spotless")
}

dependencies {
    implementation(project(":core"))
    implementation(libs.spotless.lib)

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
                minimum = BigDecimal(1)
            }
        }
    }
}

tasks.check {
    dependsOn(tasks.jacocoTestCoverageVerification)
}

publishing {
    publications {
        create<MavenPublication>("maven") {
            groupId = LEGACY_GROUP
            describe(ReleaseArtifact.SPOTLESS)
            from(components["java"])
        }
    }
}

configurations.named("releaseBinaryElements") {
    outgoing.artifact(tasks.jar)
}
