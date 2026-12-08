plugins {
    `maven-publish`
    signing
}

pluginManager.withPlugin("java") {
    configurations.consumable("releaseBinaryElements")
}

publishing {
    repositories {
        maven {
            name = "staging"
            url = uri(rootProject.layout.buildDirectory.dir("staging-deploy"))
        }
    }
    publications.withType<MavenPublication>().configureEach {
        pom {
            val repository = "https://github.com/space-format/prince-of-space"
            url.set(repository)
            licenses {
                license {
                    name.set("The Apache License, Version 2.0")
                    url.set("https://www.apache.org/licenses/LICENSE-2.0.txt")
                }
            }
            developers {
                developer {
                    id.set("prince-of-space")
                    name.set("prince-of-space contributors")
                }
            }
            scm {
                connection.set("scm:git:$repository.git")
                developerConnection.set("scm:git:ssh://git@github.com/space-format/prince-of-space.git")
                url.set(repository)
            }
        }
    }
}

signing {
    val key = providers.environmentVariable("GPG_PRIVATE_KEY").orNull
    val passphrase = providers.environmentVariable("GPG_PASSPHRASE").orNull
    if (!key.isNullOrBlank()) {
        useInMemoryPgpKeys(key, passphrase)
    }
    isRequired = !key.isNullOrBlank() || providers.gradleProperty("requireReleaseSigning").orNull == "true"
    sign(publishing.publications)
}
