plugins {
    `java-library`
    `maven-publish`
}

val junitVersion = providers.gradleProperty("junit_version").get()
val gsonVersion = providers.gradleProperty("gson_version").get()

val bench: SourceSet = sourceSets.create("bench") {
    compileClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
    runtimeClasspath += sourceSets.main.get().output + sourceSets.main.get().compileClasspath
}

dependencies {
    api(project(":core"))
    compileOnlyApi("com.google.code.gson:gson:$gsonVersion")

    testImplementation("com.google.code.gson:gson:$gsonVersion")
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")

    "benchImplementation"("com.google.code.gson:gson:$gsonVersion")
}

tasks.jar {
    manifest {
        attributes(
            "Automatic-Module-Name" to "com.shokkoh.vparser.gson",
            "Implementation-Title" to "vparser-gson",
            "Implementation-Version" to project.version,
            "Implementation-Vendor" to "Shokkoh"
        )
    }
}

tasks.register<JavaExec>("benchmark") {
    group = "verification"
    description = "Compares V-Parser and Gson on a large generated plain-JSON document."
    classpath = bench.runtimeClasspath
    mainClass = "com.shokkoh.vparser.bench.GsonComparisonBenchmark"
    maxHeapSize = "2g"
}

publishing {
    publications.withType<MavenPublication>().configureEach {
        pom.withXml {
            val dependencies = asElement().getElementsByTagName("dependency")
            for (index in 0 until dependencies.length) {
                val dependency = dependencies.item(index) as org.w3c.dom.Element
                val artifact = dependency.getElementsByTagName("artifactId").item(0)?.textContent
                if (artifact == "gson") {
                    val scope = dependency.getElementsByTagName("scope").item(0)
                        ?: dependency.appendChild(dependency.ownerDocument.createElement("scope"))
                    scope.textContent = "provided"
                }
            }
        }
    }
}
