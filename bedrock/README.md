# Edition Switch Bedrock

The Bedrock part of Edition Switch. It is our own fork, maintained in this repository.

| Folder | What it does | Based on |
| --- | --- | --- |
| `mod` | Joining, sign-in, friends' worlds, Realms, screens | [ViaFabricPlusPeaks](https://github.com/Peaks2000/ViaFabricPlusPeaks) 6.12.21 (63f41112) by Peaks2000, itself based on [ViaFabricPlus](https://github.com/ViaVersion/ViaFabricPlus) by Florian Reuth and contributors |
| `translator` | Bedrock to Java translation: movement, inventories, blocks | [ViaBedrockPeaks](https://github.com/Peaks2000/ViaBedrockPeaks) (7e81981e) by Peaks2000, itself based on [ViaBedrock](https://github.com/RaphiMC/ViaBedrock) by RK_01 and contributors |
| `legacy` | Very old Java versions | [ViaLegacyPeaks](https://github.com/Peaks2000/ViaLegacyPeaks) (f716f063) by Peaks2000, itself based on [ViaLegacy](https://github.com/RaphiMC/ViaLegacy) by RK_01 and contributors |

All of it is licensed under GPL-3.0. The original license files, notices and authors are kept. Please don't report problems with this
version to the original authors.

## What we changed (since 30 December 2026)

- Own name, version numbers and links
- Runs on Minecraft 26.4 as well as 26.4.1
- Hides the "Bedrock Friends" button while playing Java
- Builds the translators from this repository
- Doesn't include the button that joins servers blocked by Mojang. Leave it out when taking over fixes, too

The mod keeps the id `viafabricplus`, because other mods look for it.

## Taking over fixes from the originals

Commit everything first, then from the top folder of the repository:

```bash
git subtree pull --prefix=bedrock/translator --squash https://github.com/Peaks2000/ViaBedrockPeaks.git release/6.12.21
```

```bash
git subtree pull --prefix=bedrock/mod --squash https://github.com/Peaks2000/ViaFabricPlusPeaks.git main
```

The translator uses a new branch for every version. Take the one named in `build.gradle.kts` of the version of the mod you pull.
Afterwards raise `project_version` in `bedrock/mod/gradle.properties` to the date.
