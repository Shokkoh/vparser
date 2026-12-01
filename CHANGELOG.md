# Changelog

## 1.0.0 - 2026-11-11

First release.

- JSON5 1.0.0 reader with comments, trailing commas, identifier keys, single quotes, escaped line
  breaks, all escapes, hexadecimal numbers, leading and trailing decimal points, `+` signs,
  `Infinity` and `NaN`, every JSON5 whitespace character and a byte order mark.
- Immutable tree with insertion-ordered objects, source positions, attached comments and numbers
  that keep their source text.
- Error reporting with line, column and expectation; recovery that collects several errors, or
  fail-fast mode; depth and size limits; duplicate key policies.
- Writer for pretty or compact JSON5 and strict JSON, with comments above each entry, indentation,
  quote style, unquoted keys, trailing commas and key order options.
- `Json5Comments` to attach comments by path, `TreeFactory` to parse into other tree models.
- Gson adapter (`vparser-gson`).
- One library-mod jar (`com.shokkoh:vparser`, mod id `vparser`) for Fabric, Quilt and NeoForge,
  Minecraft 1.21.1 to 26.4, Java 21 bytecode.
