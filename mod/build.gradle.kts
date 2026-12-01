plugins {
    java
    `maven-publish`
}

val junitVersion = providers.gradleProperty("junit_version").get()

val bundle: Configuration = configurations.create("bundle") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Usage.USAGE_ATTRIBUTE, objects.named(Usage.JAVA_RUNTIME))
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.LIBRARY))
        attribute(LibraryElements.LIBRARY_ELEMENTS_ATTRIBUTE, objects.named(LibraryElements.JAR))
    }
}

val bundleSources: Configuration = configurations.create("bundleSources") {
    isCanBeConsumed = false
    isCanBeResolved = true
    isTransitive = false
    attributes {
        attribute(Category.CATEGORY_ATTRIBUTE, objects.named(Category.DOCUMENTATION))
        attribute(DocsType.DOCS_TYPE_ATTRIBUTE, objects.named(DocsType.SOURCES))
    }
}

dependencies {
    bundle(project(":core"))
    bundle(project(":gson"))
    bundleSources(project(":core"))
    bundleSources(project(":gson"))

    testImplementation(project(":core"))
    testImplementation(platform("org.junit:junit-bom:$junitVersion"))
    testImplementation("org.junit.jupiter:junit-jupiter")
    testRuntimeOnly("org.junit.platform:junit-platform-launcher")
}

val modProperties = mapOf(
    "version" to project.version.toString(),
    "mod_id" to providers.gradleProperty("mod_id").get(),
    "mod_name" to providers.gradleProperty("mod_name").get(),
    "mod_author" to providers.gradleProperty("mod_author").get(),
    "mod_license" to providers.gradleProperty("mod_license").get(),
    "mod_description" to providers.gradleProperty("mod_description").get(),
    "mod_sources" to providers.gradleProperty("mod_sources").get(),
    "mod_issues" to providers.gradleProperty("mod_issues").get(),
    "minecraft_version_range_fabric" to providers.gradleProperty("minecraft_version_range_fabric").get(),
    "minecraft_version_range_neoforge" to providers.gradleProperty("minecraft_version_range_neoforge").get(),
    "neoforge_version_range" to providers.gradleProperty("neoforge_version_range").get(),
    "fabric_loader_version_range" to providers.gradleProperty("fabric_loader_version_range").get(),
    "fml_loader_version_range" to providers.gradleProperty("fml_loader_version_range").get()
)

base {
    archivesName = "vparser"
}

tasks.processResources {
    inputs.properties(modProperties)
    filesMatching(listOf("fabric.mod.json", "META-INF/neoforge.mods.toml")) {
        expand(modProperties)
    }
}

tasks.jar {
    dependsOn(bundle)
    from(bundle.elements.map { jars -> jars.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF", "LICENSE_vparser")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
    manifest {
        attributes(
            "Implementation-Title" to "vparser",
            "Implementation-Version" to project.version,
            "Implementation-Vendor" to "Shokkoh"
        )
    }
}

tasks.named<Jar>("sourcesJar") {
    dependsOn(bundleSources)
    from(bundleSources.elements.map { jars -> jars.map { zipTree(it) } }) {
        exclude("META-INF/MANIFEST.MF", "LICENSE_vparser")
    }
    duplicatesStrategy = DuplicatesStrategy.EXCLUDE
}

tasks.test {
    dependsOn(tasks.jar)
    systemProperty("vparser.modJar", tasks.jar.get().archiveFile.get().asFile.absolutePath)
}
