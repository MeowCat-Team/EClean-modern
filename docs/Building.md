# Building and updating dependencies

[Home](../README.md) · English | [简体中文](Building-zh.md)

The `architectury` branch contains six modules: `common` provides platform-independent rules and services; `paper` adapts them to Paper/Folia; `mod-common` contains the shared native Minecraft runtime; `fabric` and `neoforge` provide loader entrypoints and transformed artifacts; `velocity` provides centralized configuration from a proxy. The default build targets Minecraft 26.1.2 for both mod loaders and requires JDK 25. Paper artifacts live under `paper/build/libs/`; mod artifacts under `<loader>/build/<minecraftVersion>/libs/`. Paper API remains pinned to `26.1.2.build.74-stable`. Use `./gradlew :velocity:build` to build only the proxy companion under `velocity/build/libs/`; see [its setup guide](Velocity.md).

The repository includes Gradle dependency locks and SHA-256 verification metadata, verifies the wrapper download against its official checksum, and pins CI Actions to commits. The verification metadata records the dependencies used for the build; it is not a vulnerability scan or verification of every publisher's signature.

```shell
./gradlew build
```

On Windows, use `gradlew.bat build`.

Both mod loaders also support 26.2, 26.3 and 26.4 from the same source. Select the target with `./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.2`. Outputs and dependency locks are separate for each loader and game version; use `-PminecraftVersion=26.3` or `-PminecraftVersion=26.4` for those. Build CI verifies all eight combinations. See the [Fabric guide](Fabric.md) and [NeoForge guide](NeoForge.md) for installation and runtime behavior.

The pinned Paper compile API does not determine runtime compatibility. The exact tested builds and checksums are recorded in [`paper/compatibility.json`](../paper/compatibility.json); see the [Paper guide](Paper.md) for the 1.21.5–26.4 range and Java 25 requirement. Build CI runs the packaged plugin on every listed Paper version in addition to its unit tests.

Architectury transforms `mod-common` for the selected loader. Each final mod contains the domain code, transformed native implementation, common resources, and shaded Kotlin/configuration libraries. Architectury remains a build tool; EClean 0.3.8 and later use native loader events and do not require Architectury API at runtime. Fabric requires Fabric API. The production smoke verifies the actual packaged mod and matching runtime dependencies.

To update dependencies, first edit the version catalog, then explicitly generate candidate locks and verification metadata. Review artifact sources and checksum changes before committing them. Normal CI builds do not regenerate these files.

```shell
./gradlew build --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.2 --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.3 --write-locks --write-verification-metadata sha256
./gradlew :mod-common:check :fabric:build :neoforge:build -PminecraftVersion=26.4 --write-locks --write-verification-metadata sha256
```

## Releases

The manually dispatched `Release` workflow builds the exact dispatched commit on `architectury`. Before tagging, it runs Paper compatibility tests, production smoke tests for all eight Fabric/NeoForge builds, and real Velocity configuration sync against Paper, Folia, Fabric and NeoForge on Minecraft 26.1.2. It reads the version from `build.gradle.kts` and the release notes from `docs/Changelog.md`. The GitHub Release contains ten JARs: one Paper/Folia, one Velocity, four Fabric and four NeoForge. Separate jobs publish the same packages to [EClean-Modern on Modrinth](https://modrinth.com/plugin/ecl-modern).

Configure the repository Actions secret `MODRINTH_TOKEN` with a Modrinth token that can create versions for project `VW7EmMIj` (`ecl-modern`). A version like `0.4.0-beta.1` is a GitHub pre-release and does not become Latest; every Modrinth package for it uses the Beta channel. For stable releases, the existing NeoForge 26.3/26.4 packages still use Beta. Paper/Folia game metadata uses the compatibility manifest, and the Velocity package lists only the game version used for the four live sync tests. Each mod targets its exact Minecraft version; Fabric requires Fabric API, not Architectury API.

Modrinth version numbers and display names identify the platform and supported games:

| Artifact | Version number | Display name |
| --- | --- | --- |
| Paper/Folia | `<version>+paper.<minimum>-<maximum>` | `<version> (Paper / Folia, MC <minimum>-<maximum>)` |
| Velocity | `<version>+velocity.<minecraft>` | `<version> (Velocity, MC <minecraft>)` |
| Fabric | `<version>+fabric.<minecraft>` | `<version> (Fabric, MC <minecraft>)` |
| NeoForge | `<version>+neoforge.<minecraft>` | `<version> (NeoForge, MC <minecraft>)` |

For 0.3.7, the Paper number is `0.3.7+paper.1.21.5-26.3` and its display name is `0.3.7 (Paper / Folia, MC 1.21.5-26.3)`. A NeoForge example is `0.3.7+neoforge.26.2` / `0.3.7 (NeoForge, MC 26.2)`. The workflow sets `modrinth-version` and `modrinth-name` explicitly; Modrinth may show the version number in lists and selectors. If Modrinth publishing fails after the GitHub Release succeeds, use **Re-run failed jobs** to retry the affected publishing job without creating another tag or rebuilding.

For an already published stable release, run the **Modrinth version names** workflow with its base version (for example, `0.3.4`). It updates only that release's existing names and numbers using its declared game versions and preserves its files and game metadata. To preview the changes locally, run `python .github/scripts/modrinth-names.py --base-version 0.3.4 --check`.
