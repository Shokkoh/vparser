plugins {
    base
}

val modVersion = providers.gradleProperty("mod_version").get()
val mavenGroup = providers.gradleProperty("maven_group").get()
val sourceUrl = providers.gradleProperty("mod_sources").get()

fun optionalProperty(name: String): String? = providers.gradleProperty(name).orNull?.trim()?.takeIf { it.isNotEmpty() }

val publishGroup = optionalProperty("publish_group") ?: mavenGroup
val publishVersion = optionalProperty("publish_version") ?: modVersion
val publishDirectory = optionalProperty("publish_dir")

allprojects {
    group = mavenGroup
    version = modVersion
}

subprojects {
    repositories {
        mavenCentral()
    }

    plugins.withType<JavaPlugin> {
        if (project.name != "mod") {
            extensions.configure<BasePluginExtension> {
                archivesName = "vparser-${project.name}"
            }
        }

        extensions.configure<JavaPluginExtension> {
            withSourcesJar()
            withJavadocJar()
        }

        tasks.withType<JavaCompile>().configureEach {
            options.encoding = "UTF-8"
            options.release = 21
            options.compilerArgs.addAll(listOf("-Xlint:all", "-Xlint:-serial"))
        }

        tasks.withType<Javadoc>().configureEach {
            options.encoding = "UTF-8"
            (options as StandardJavadocDocletOptions).addBooleanOption("Xdoclint:all,-missing", true)
        }

        tasks.withType<Test>().configureEach {
            useJUnitPlatform()
            systemProperty("vparser.root", rootProject.projectDir.absolutePath)
            maxHeapSize = "512m"
            testLogging {
                events("failed")
                exceptionFormat = org.gradle.api.tasks.testing.logging.TestExceptionFormat.FULL
            }
        }

        tasks.withType<Jar>().configureEach {
            from(rootProject.file("LICENSE")) {
                rename { "LICENSE_vparser" }
            }
        }
    }

    plugins.withId("maven-publish") {
        extensions.configure<PublishingExtension> {
            publications {
                create<MavenPublication>("maven") {
                    groupId = publishGroup
                    version = publishVersion
                    artifactId = if (project.name == "mod") "vparser" else "vparser-${project.name}"
                    from(components["java"])
                    pom {
                        val modName = providers.gradleProperty("mod_name").get()
                        name = if (project.name == "mod") modName else "$modName (${project.name})"
                        description = providers.gradleProperty("mod_description")
                        url = sourceUrl
                        licenses {
                            license {
                                name = "MIT"
                                url = "https://opensource.org/licenses/MIT"
                            }
                        }
                        developers {
                            developer {
                                id = "Shokkoh"
                                name = "Shokkoh"
                            }
                        }
                        scm {
                            url = sourceUrl
                            connection = "scm:git:$sourceUrl.git"
                        }
                    }
                }
            }
            if (publishDirectory != null) {
                repositories {
                    maven {
                        name = "LocalFolder"
                        url = uri(rootProject.file(publishDirectory))
                    }
                }
            }
        }
    }
}
