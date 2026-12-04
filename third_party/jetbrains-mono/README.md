# JetBrains Mono

JetBrains Mono v2.304 (variable), redistributed unmodified under the SIL Open
Font License 1.1 (`OFL.txt`). Kumiho uses it for Latin and UI text in the
Windows GUI and the Android app; Vazirmatn remains the Persian family.

- Project: <https://github.com/JetBrains/JetBrainsMono>
- Variable TTF source: the canonical design-skill asset
  (`design/assets/fonts/JetBrainsMono-Variable.ttf`), copied from the approved
  Quill mockup assets on 2026-12-02. The WOFF2 is the byte-for-byte `ttf2woff2`
  derivation of the same file.

## Committed files

- `JetBrainsMono-Variable.ttf` — Android `res/font/jetbrains_mono_variable.ttf`.
- `JetBrainsMono-Variable.woff2` — Windows GUI `@font-face` asset.
- `OFL.txt` — the full license text.

Both formats are kept here because the two clients ship different formats
(D32). The single variable file covers weights 400, 500, 600 and 700.

Verify a checkout:

```
cd third_party/jetbrains-mono && sha256sum -c SHA256SUMS
```

## Replacing the font

1. Replace the TTF and WOFF2 from the canonical skill asset; do not edit the
   binaries.
2. Regenerate `SHA256SUMS`:

   ```
   sha256sum OFL.txt JetBrainsMono-Variable.ttf JetBrainsMono-Variable.woff2 > SHA256SUMS
   ```

3. Rebuild the GUI web assets and the Android font resources; run both client
   gates. Update `NOTICE` if the license or attribution changes.
