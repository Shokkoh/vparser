plugins {
    `java-library`
    `maven-publish`
}

val junitVersion = providers.gradleProperty("junit_version").get()

dependencies {
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "com.shokkoh.vparser",
            "Implementation-Title" to "vparser-core",
            "Implementation-Version" to project.version,
            "Implementation-Vendor" to "Shokkoh"
        )
    }
}
