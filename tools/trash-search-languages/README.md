# Vanilla item-name index for trash search

EClean uses this derived index to search by the player's selected vanilla
Minecraft language. It does not use the EClean menu's language setting. A
server receives the locale code, not the player's resource-pack translations;
custom translations and client-only locale codes therefore cannot be indexed.
Missing locale entries can use the separately indexed `en_us` labels.

The source is Mojang's [Minecraft: Java Edition 26.4.1 release metadata],
[asset index 36], and the `assets/minecraft/lang/en_us.json` entry of the
official client JAR (SHA-1 `c51ee711a01fe08367403248f57ab6be85b372ac`). The
index includes every `minecraft/lang/<locale>.json` asset in that pinned asset
index plus the embedded English-US locale. Only the item and block label keys
and the potion/arrow name variants present in `en_us` are retained. Locale
names, descriptions, chat messages, subtitles, and other game data are not
included. See the bundled [notice], Mojang's [Minecraft EULA] and [Minecraft
Usage Guidelines]. Public availability of the source files and attribution
do not grant a license to reuse Minecraft assets.

The generated `locales.tsv` lists a locale code, byte offset and byte length
into `names.bin`. Each slice is an independent gzip member wrapping a compact
UTF-8 JSON array of names (with `null` for a missing label); all locales share
the translation key order in `keys.txt`. All output is checked in: building
and running EClean do not download these resources or require Python or a
Minecraft client JAR.

## Regeneration

With Python 3.11+ and the official files in a local Loom cache, run from the
repository root:

```sh
python tools/trash-search-languages/generate.py
python tools/trash-search-languages/generate.py --check
```

Use `--loom-cache` or the individual `--client-jar`, `--asset-index`, and
`--objects-dir` paths if using another cache or a launcher install. Mojang can
update the language assets for the same release; pass `--download-missing`
to fetch the exact pinned index and missing/mismatched **language JSON only**
from Mojang. This neither modifies your cache nor downloads the client JAR.
SHA-1 values from Mojang are checked against the client JAR, index, and each
locale asset. Locale and key ordering and gzip metadata are fixed; use the
same Python/zlib version for byte-for-byte verification of compression.

[Minecraft: Java Edition 26.4.1 release metadata]: https://piston-meta.mojang.com/v1/packages/9e644161ef390571bf01f72f722d6a428aedbbfd/26.4.1.json
[asset index 36]: https://piston-meta.mojang.com/v1/packages/da4a23ffdc2e9251e3c2f374ea9ed7b8029a4f6c/36.json
[notice]: ../../common/src/main/resources/eclean/trash-search/NOTICE.txt
[Minecraft EULA]: https://www.minecraft.net/en-us/eula
[Minecraft Usage Guidelines]: https://www.minecraft.net/en-us/usage-guidelines
