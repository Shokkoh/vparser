package com.shokkoh.vparser.loader;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.shokkoh.vparser.Json5Object;
import com.shokkoh.vparser.VParser;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.jar.Attributes;
import java.util.jar.JarEntry;
import java.util.jar.JarFile;
import java.util.jar.Manifest;
import org.junit.jupiter.api.Test;

class ModJarCompatibilityTest {

    private static final List<String> FORBIDDEN_CLASS_REFERENCES = List.of(
            "net/minecraft/", "net/fabricmc/", "net/neoforged/", "org/spongepowered/",
            "java/lang/reflect/", "sun/misc/Unsafe", "jdk/internal/", "java/util/ServiceLoader",
            "java/lang/instrument/", "registerTypeAdapter", "registerTypeHierarchyAdapter", "setLenient",
            "setStrictness", "GsonBuilder", "TypeAdapterFactory");

    private static final List<String> FORBIDDEN_MANIFEST_ATTRIBUTES = List.of(
            "MixinConfigs", "FMLModType", "Premain-Class", "Agent-Class", "Launcher-Agent-Class",
            "Fabric-Loom-Mixin-Remap-Type", "Fabric-Jar-Type");

    private static JarFile openJar() throws IOException {
        String path = System.getProperty("vparser.modJar");
        assertNotNull(path, "vparser.modJar is not set");
        return new JarFile(Path.of(path).toFile());
    }

    private static String text(JarFile jar, String name) throws IOException {
        JarEntry entry = jar.getJarEntry(name);
        assertNotNull(entry, name + " is missing");
        try (InputStream input = jar.getInputStream(entry)) {
            return new String(input.readAllBytes(), StandardCharsets.UTF_8);
        }
    }

    @Test
    void containsNoMixinsAccessWidenersOrServices() throws IOException {
        try (JarFile jar = openJar()) {
            List<String> offenders = new ArrayList<>();
            jar.stream().map(JarEntry::getName).forEach(name -> {
                String lower = name.toLowerCase(Locale.ROOT);
                if (lower.contains("mixin") || lower.endsWith(".accesswidener") || lower.endsWith("_at.cfg")
                        || lower.equals("meta-inf/accesstransformer.cfg") || lower.startsWith("meta-inf/services/")
                        || lower.startsWith("meta-inf/jarjar/") || lower.startsWith("meta-inf/jars/")
                        || lower.endsWith(".jar") || lower.endsWith(".refmap.json")) {
                    offenders.add(name);
                }
            });
            assertEquals(List.of(), offenders, "the library mod must not ship mixins, access wideners or services");
        }
    }

    @Test
    void shipsOnlyItsOwnClassesAndNoGson() throws IOException {
        try (JarFile jar = openJar()) {
            List<String> foreign = jar.stream().map(JarEntry::getName)
                    .filter(name -> name.endsWith(".class") && !name.startsWith("com/shokkoh/vparser/"))
                    .toList();
            assertEquals(List.of(), foreign, "classes outside com.shokkoh.vparser");
            assertNull(jar.getJarEntry("com/google/gson/Gson.class"), "Gson must not be bundled");
            assertNotNull(jar.getJarEntry("com/shokkoh/vparser/VParser.class"));
            assertNotNull(jar.getJarEntry("com/shokkoh/vparser/gson/Json5Gson.class"));
        }
    }

    private static void assertNull(Object value, String message) {
        assertTrue(value == null, message);
    }

    @Test
    void classesDoNotHookIntoTheGameOrGson() throws IOException {
        try (JarFile jar = openJar()) {
            List<String> offenders = new ArrayList<>();
            for (JarEntry entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                String bytes;
                try (InputStream input = jar.getInputStream(entry)) {
                    bytes = new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
                }
                for (String forbidden : FORBIDDEN_CLASS_REFERENCES) {
                    if (bytes.contains(forbidden)) {
                        offenders.add(entry.getName() + " -> " + forbidden);
                    }
                }
            }
            assertEquals(List.of(), offenders);
        }
    }

    @Test
    void manifestDeclaresNothingSpecial() throws IOException {
        try (JarFile jar = openJar()) {
            Manifest manifest = jar.getManifest();
            assertNotNull(manifest);
            Attributes attributes = manifest.getMainAttributes();
            for (String name : FORBIDDEN_MANIFEST_ATTRIBUTES) {
                assertFalse(attributes.containsKey(new Attributes.Name(name)), "manifest declares " + name);
            }
        }
    }

    @Test
    void fabricMetadataDeclaresAPlainLibraryMod() throws IOException {
        try (JarFile jar = openJar()) {
            String metadata = text(jar, "fabric.mod.json");
            assertFalse(metadata.contains("${"), "unexpanded placeholder in fabric.mod.json");
            Json5Object root = VParser.parse(metadata).asObject();
            assertEquals("vparser", root.getString("id", null));
            assertEquals("1.0.0", root.getString("version", null));
            assertEquals("MIT", root.getString("license", null));
            assertEquals("*", root.getString("environment", null));
            Json5Object depends = root.get("depends").asObject();
            assertEquals(">=1.21.1 <=26.4", depends.getString("minecraft", null));
            assertEquals(">=21", depends.getString("java", null));
            for (String key : List.of("mixins", "accessWidener", "entrypoints", "jars", "languageAdapters",
                    "provides")) {
                assertFalse(root.has(key), "fabric.mod.json declares " + key);
            }
            assertNotNull(jar.getJarEntry(root.getString("icon", "")), "icon file");
        }
    }

    @Test
    void neoForgeMetadataDeclaresAPlainLibraryMod() throws IOException {
        try (JarFile jar = openJar()) {
            String metadata = text(jar, "META-INF/neoforge.mods.toml");
            assertFalse(metadata.contains("${"), "unexpanded placeholder in neoforge.mods.toml");
            assertTrue(metadata.contains("modLoader = \"javafml\""));
            assertTrue(metadata.contains("loaderVersion = \"[4,)\""));
            assertTrue(metadata.contains("modId = \"vparser\""));
            assertTrue(metadata.contains("version = \"1.0.0\""));
            assertTrue(metadata.contains("license = \"MIT\""));
            assertTrue(metadata.contains("versionRange = \"[1.21.1,26.4]\""));
            String lower = metadata.toLowerCase(Locale.ROOT);
            assertFalse(lower.contains("lowcodefml"), "lowcodefml is deprecated from NeoForge 21.11 on");
            assertFalse(lower.contains("mixin"), "neoforge.mods.toml declares mixins");
            assertFalse(lower.contains("accesstransformer"), "neoforge.mods.toml declares access transformers");
            assertFalse(lower.contains("enumextensions"), "neoforge.mods.toml declares enum extensions");
            assertNotNull(jar.getJarEntry("vparser.png"), "logo file");
        }
    }

    @Test
    void hasNoEntrypointClasses() throws IOException {
        try (JarFile jar = openJar()) {
            for (JarEntry entry : jar.stream().filter(e -> e.getName().endsWith(".class")).toList()) {
                String bytes;
                try (InputStream input = jar.getInputStream(entry)) {
                    bytes = new String(input.readAllBytes(), StandardCharsets.ISO_8859_1);
                }
                assertFalse(bytes.contains("Lnet/neoforged/fml/common/Mod;"), entry.getName() + " is a @Mod class");
                assertFalse(bytes.contains("ModInitializer"), entry.getName() + " is a Fabric entrypoint");
            }
            assertTrue(jar.getJarEntry("quilt.mod.json") == null, "Quilt reads fabric.mod.json");
        }
    }
}
