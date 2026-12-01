# Publishing V-Parser

Nothing here publishes on its own. Every step is done by hand.

## Version

`mod_version` in `gradle.properties` is the version inside the jars and the mod metadata. Before a
release, update it and `CHANGELOG.md`, then run `./gradlew build` (it runs every test, including the
checks on the mod jar).

## JitPack (Maven for developers)

1. The repository must be public.
2. Tag the release commit and push the tag: `git tag v1.0.0` and `git push origin v1.0.0`.
3. Open `https://jitpack.io/#Shokkoh/vparser`, find `v1.0.0` and press **Get it**. JitPack builds the tag
   with `jitpack.yml` (JDK 21, `./gradlew build publishToMavenLocal`) and serves
   `com.github.Shokkoh.vparser:vparser-core:v1.0.0`, `...:vparser-gson:v1.0.0` and `...:vparser:v1.0.0`.
4. The build log on that page shows each published file. A red log means the tag must be fixed and
   tagged again with a new version.

`jitpack.yml` passes `-Ppublish_group=com.github.Shokkoh.vparser -Ppublish_version=$VERSION`, so the
POMs and Gradle module metadata use the same coordinates that JitPack serves; the jars keep
`mod_version` inside. To see the same layout locally:

```
./gradlew publishAllPublicationsToLocalFolderRepository -Ppublish_dir=<folder> \
  -Ppublish_group=com.github.Shokkoh.vparser -Ppublish_version=v1.0.0
```

## Modrinth and CurseForge (the mod jar for players)

Upload `mod/build/libs/vparser-1.0.0.jar` (not the `-sources` or `-javadoc` jars).

| Field | Value |
| --- | --- |
| Name | Shokkoh's V-Parser |
| Summary | A JSON5 reader and writer library mod for Fabric, Quilt and NeoForge. |
| Type / category | Library |
| Loaders | Fabric, Quilt, NeoForge |
| Minecraft versions | 1.21.1 to 26.4 (as in `fabric.mod.json` and `neoforge.mods.toml`) |
| Environment | Client and server (required on both when a mod needs it) |
| License | MIT |
| Source | https://github.com/Shokkoh/vparser |
| Issues | https://github.com/Shokkoh/vparser/issues |
| Icon | `mod/src/main/resources/assets/vparser/icon.png` |
| Changelog | the section of `CHANGELOG.md` for this version |
| Description | `publishing/description.md` |
