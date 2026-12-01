# Shokkoh's V-Parser

**A library mod.** Install it only when another mod needs it: by itself it changes nothing in the
game.

V-Parser reads and writes [JSON5](https://spec.json5.org/), the friendlier JSON with comments,
trailing commas, unquoted keys and more. Mods use it for config and data files that players can
comment and edit by hand.

## For players

- One jar for **Fabric**, **Quilt** and **NeoForge**, Minecraft **1.21.1 to 26.4**.
- Put it in the `mods` folder next to the mod that asks for it, on the client and on the server.
- No mixins, no hooks, no changes to how Minecraft or other mods read JSON.

## For developers

- Complete JSON5 1.0.0 reader with clear errors (line, column and what was expected).
- Writer for pretty or compact JSON5, or strict JSON, that writes comments above each entry, so your
  mod can export files that document every field.
- Optional Gson adapter that uses the Gson Minecraft already ships.
- Available from JitPack: `com.github.Shokkoh.vparser:vparser-core:v1.0.0`.

Usage guide, examples and source: https://github.com/Shokkoh/vparser

## License

MIT, © 2026 Shokkoh.
