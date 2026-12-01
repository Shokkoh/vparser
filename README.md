# Shokkoh's V-Parser

A small, dependency-free JSON5 reader and writer for Java 21, with an optional Gson adapter and
one library-mod jar that runs on Fabric, Quilt and NeoForge for Minecraft 1.21.1 to 26.4.

- Complete [JSON5 1.0.0](https://spec.json5.org/) reader: comments, trailing commas, unquoted
  identifier keys (including Unicode and `\u` escapes), single quotes, escaped line breaks, every
  escape sequence, hexadecimal numbers, leading and trailing decimal points, `+` signs,
  `Infinity` / `-Infinity` / `NaN`, every JSON5 whitespace character and a byte order mark.
- Immutable tree (`Json5Object` keeps insertion order) with source positions and the comments that
  were attached to each entry. Numbers keep their exact source text (`0x1F` stays `0x1F`).
- Clear errors with line, column and what was expected. The parser recovers and reports several
  errors at once, or stops at the first one in fail-fast mode.
- Limits for nesting depth and input size.
- Writer for pretty or compact JSON5, or strict JSON, that writes comments above each entry so a
  program can export files that document every field.
- Passes the official [json5-tests](https://github.com/json5/json5-tests) suite.

## Modules and coordinates

Built from source the group is `com.shokkoh` and the version `1.0.0`; from JitPack the same
artifacts are `com.github.Shokkoh.vparser:<artifact>:v1.0.0` (see [Getting it](#getting-it)).

| Artifact | What it is |
| --- | --- |
| `com.shokkoh:vparser-core:1.0.0` | The parser, tree and writer. Pure Java, no dependencies. |
| `com.shokkoh:vparser-gson:1.0.0` | Converts to and from Gson `JsonElement`. Gson is a compile-only dependency: bring your own (Minecraft already ships it). |
| `com.shokkoh:vparser:1.0.0` | The library mod `vparser` (`vparser-1.0.0.jar`): core and Gson adapter classes plus `fabric.mod.json` and `META-INF/neoforge.mods.toml` in one jar. |

### The mod jar

One jar works everywhere:

| Loader | Minecraft | Loader version |
| --- | --- | --- |
| Fabric (and Quilt, through `fabric.mod.json`) | `>=1.21.1 <=26.4` | Fabric Loader `>=0.15.0` |
| NeoForge | `[1.21.1,26.4]` | NeoForge `[21.1,)`, `javafml` `[4,)` |

The bytecode targets Java 21, so it also runs on the Java 25 that Minecraft 26.x requires. The
NeoForge side is a regular `javafml` mod without an entry class, which every NeoForge from 21.1
(FML 4) to 26.x (FML 12) accepts; it shows up in the mod list and other mods can depend on
`vparser`.

Tested in game (client, with a probe mod that depends on `vparser` and calls it): Fabric 1.21.1,
1.21.11, 26.3 and 26.4-snapshot-8; Quilt 1.21.1; NeoForge 21.1.265 (1.21.1), 21.11.48 (1.21.11)
and 26.3.0.102 (26.3).

## Reading

```java
Json5Value tree = VParser.parse(Path.of("config/settings.json5"));
Json5Object settings = tree.asObject();
double speed = settings.getDouble("speed", 1.0);
String name = settings.getString("name", "Goku");

for (Json5Value tier : settings.get("tiers").asArray()) {
    int level = tier.asNumber().intValue();
}
```

Errors carry positions:

```java
try {
    VParser.parse("{\n  a: 1,\n  b: }\n");
} catch (Json5ParseException e) {
    e.getMessage();   // Invalid JSON5 at line 3, column 6: Unexpected '}' (expected a value)
    e.errors();       // every error found, with SourcePosition, message and expectation
}

ParseResult result = VParser.tryParse(text);   // never throws for bad input
result.errors();
result.value();                                 // the partial tree, when there is one
```

Settings:

```java
Json5Reader reader = VParser.reader(ParseOptions.builder()
        .failFast(true)
        .maxDepth(64)
        .maxInputLength(1_000_000)
        .duplicateKeys(ParseOptions.DuplicateKeys.ERROR)
        .build());
Json5Value value = reader.parse(text, "settings.json5");
```

## Writing, with comments

```java
Json5Object settings = Json5Object.builder()
        .comment(Comment.line("Example settings"))
        .put("speed", Json5Number.of(1.5), "Movement speed multiplier", "Range: 0.5 to 4")
        .put("name", Json5String.of("Goku"), Comment.block("Display name"))
        .put("enabled", true)
        .build();

VParser.write(settings, WriteOptions.defaults(), Path.of("config/settings.json5"));
```

```json5
// Example settings
{
  // Movement speed multiplier
  // Range: 0.5 to 4
  speed: 1.5,
  /* Display name */
  name: "Goku",
  enabled: true
}
```

Comments can also be attached to an existing tree by path:

```java
Json5Value documented = Json5Comments.attachLines(tree, Map.of(
        "combat.melee.damage", "Base damage before modifiers",
        "tiers.0", "The first tier"));
```

Writer options: `pretty(boolean)`, `indent(int)` or `indentWithTabs()`, `lineSeparator(...)`,
`quoteStyle(DOUBLE | SINGLE | AUTO)`, `unquotedKeys(boolean)`, `trailingCommas(boolean)`,
`comments(boolean)`, `keyOrder(INSERTION | SORTED)`, `escapeNonAscii(boolean)`,
`finalNewline(boolean)`, and `strictJson(true)` (see `WriteOptions.json()`) for plain JSON output,
with `nonFinite(FAIL | NULL | STRING)` for `NaN` and infinities.

Parsing, then writing, then parsing again gives an equal tree, and comments stay attached to their
entries. A comment written after an entry on the same line belongs to that entry and is written
above it.

## Gson

```java
JsonElement element = Json5Gson.parse(Path.of("config/settings.json5"));
MySettings settings = new Gson().fromJson(element, MySettings.class);

JsonElement out = new Gson().toJsonTree(settings);
Json5Value documented = Json5Gson.fromGson(out, Map.of("speed", "Movement speed multiplier"));
VParser.write(documented, WriteOptions.defaults(), Path.of("config/settings.json5"));
```

`Json5Gson.parse` builds the `JsonElement` tree directly. Finite numbers become `PreservedNumber`,
which Gson writes in strict JSON form (`0x1F` as `31`) and which converts back to the original
JSON5 spelling. Any other tree model can be built the same way with a `TreeFactory`.

## Getting it

### Players

Download `vparser-1.0.0.jar` from Modrinth or CurseForge and put it in the `mods` folder. The same
jar works on Fabric, Quilt and NeoForge. Install it only when another mod asks for it: by itself it
does nothing.

### Developers: Gradle

V-Parser is built from the Git tags of this repository by [JitPack](https://jitpack.io/#Shokkoh/vparser).
The JitPack coordinates are `com.github.Shokkoh.vparser:<artifact>:<tag>`:

```kotlin
repositories {
    maven("https://jitpack.io") {
        content { includeGroup("com.github.Shokkoh.vparser") }
    }
}

dependencies {
    implementation("com.github.Shokkoh.vparser:vparser-core:v1.0.0")
    implementation("com.github.Shokkoh.vparser:vparser-gson:v1.0.0")
}
```

`vparser-gson` already depends on `vparser-core`. The first request for a new tag makes JitPack build
it, which can take a few minutes.

### Developers: Maven

```xml
<repositories>
  <repository>
    <id>jitpack.io</id>
    <url>https://jitpack.io</url>
  </repository>
</repositories>

<dependencies>
  <dependency>
    <groupId>com.github.Shokkoh.vparser</groupId>
    <artifactId>vparser-core</artifactId>
    <version>v1.0.0</version>
  </dependency>
  <dependency>
    <groupId>com.github.Shokkoh.vparser</groupId>
    <artifactId>vparser-gson</artifactId>
    <version>v1.0.0</version>
  </dependency>
</dependencies>
```

Gson is a compile-only dependency of `vparser-gson`: add your own Gson (Minecraft already
ships it). The Maven POM declares Gson 2.10.1 with `provided` scope, so Maven does not bring it either.

### From source

`./gradlew publishToMavenLocal` installs `com.shokkoh:vparser-core`, `com.shokkoh:vparser-gson` and
`com.shokkoh:vparser` (version `1.0.0`) in `~/.m2`, for `repositories { mavenLocal() }`.

### Minecraft mods

Compile the shared code against the plain artifacts and put the library mod on each loader's run
classpath, so the classes come from the `vparser` mod at run time and are never bundled twice. Do not
put `vparser-core` on a NeoForge run classpath next to the mod jar: both hold the same packages.

```kotlin
// common
compileOnly("com.github.Shokkoh.vparser:vparser-core:v1.0.0")
compileOnly("com.github.Shokkoh.vparser:vparser-gson:v1.0.0")

// fabric or quilt (Loom)
modImplementation("com.github.Shokkoh.vparser:vparser:v1.0.0")

// neoforge (ModDevGradle or Loom)
implementation("com.github.Shokkoh.vparser:vparser:v1.0.0")
```

Players install the same `vparser-1.0.0.jar` on every loader. Declare the dependency in your mod
metadata so the loader tells players when it is missing:

```json
"depends": {
  "vparser": ">=1.0.0"
}
```

```toml
[[dependencies.yourmodid]]
modId = "vparser"
type = "required"
versionRange = "[1.0.0,)"
ordering = "NONE"
side = "BOTH"
```

## Compatibility

V-Parser is a companion library. It never changes how Minecraft or other mods read JSON.

- **Opt-in only.** It parses only text that a developer passes to it explicitly.
- **No mixins and no global hooks.** The mod jar contains no mixin configs, no access wideners or
  transformers, no entrypoints and no event listeners. Nothing touches resource, datapack or
  config loading.
- **Gson stays untouched.** The adapter only copies trees in both directions. It registers no type
  adapters, never calls `setLenient` or changes any shared reader or writer, and uses no
  reflection.
- **Ships no Gson.** Gson is a compile-only dependency; the mods use the Gson that Minecraft already
  provides. Nothing is relocated.
- **No class clashes.** Every class lives under `com.shokkoh.vparser`.
- **No service-loader tricks.** The jars declare no `META-INF/services` entries.

These points are checked by `ModJarCompatibilityTest`, which runs against the mod jar on every
build.

## Building

```
./gradlew build                 # compiles, runs all tests, builds every jar
./gradlew publishToMavenLocal   # installs vparser-core, vparser-gson and vparser in ~/.m2
./gradlew :gson:benchmark       # compares parsing speed with Gson on a 35 MB JSON file
```

## License

V-Parser is MIT licensed, © 2026 Shokkoh: see [LICENSE](LICENSE). Every jar carries the license as
`LICENSE_vparser`, and the mod metadata (`fabric.mod.json`, `META-INF/neoforge.mods.toml`) and the
Maven POMs declare `MIT`.

The JSON5 test suite in `testdata/json5-tests` is only used by the tests and is not shipped in any
jar. It is a copy of [json5/json5-tests](https://github.com/json5/json5-tests), MIT licensed (see its
`LICENSE.md`).
