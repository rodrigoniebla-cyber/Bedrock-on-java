# Edition Switch

A Fabric mod for Minecraft Java 26.4 and 26.4.1 that adds a Java / Bedrock switch to the home screen.

In Bedrock mode you can join Bedrock servers, Realms, Xbox friends' worlds and worlds on the same Wi-Fi.
The Bedrock connection itself, including the Microsoft sign-in, is done by
[ViaFabricPlusPeaks](https://modrinth.com/mod/viafabricpluspeaks), a community fork of ViaFabricPlus.

**[Download edition-switch-1.3.0.jar](https://github.com/rodrigoniebla-cyber/Bedrock-on-java/raw/main/download/edition-switch-1.3.0.jar)** (32 MB)

## Install

Install [Fabric Loader](https://fabricmc.net/use/) 0.20.0 or newer, then put `edition-switch-1.3.0.jar` in your
`mods` folder. The Bedrock mod is inside it and is added to the folder the first time you choose Bedrock.

Coming from 1.2.0 or older? Just replace the jar. The two older Bedrock mods are replaced when Minecraft closes, so start it
twice, then sign in to Bedrock again.

## Use

- Pick **Java** or **Bedrock** on the home screen. If mods have to change, Minecraft closes. Start it again from your launcher.
- In Bedrock mode, choose **Bedrock Multiplayer > Sign In to Bedrock** once, with the Microsoft account you use for Bedrock.
- Singleplayer always opens your Java worlds. Bedrock servers are kept in their own list.

## Updates

Every launch, the mod asks [Modrinth](https://modrinth.com) for new releases of ViaFabricPlusPeaks and
itself. They download in the background and are installed when Minecraft closes. Each Minecraft instance with the mod
keeps itself up to date.

- Only full releases for your Minecraft version are used, and each download has to match Modrinth's checksum.
- An update waits until everything it requires is there.
- If the game crashes before the home screen after something was installed, that is undone when it closes.
- To turn updates off, press **...** next to the switch.
- Modrinth receives the checksum of this mod's file, your Minecraft version and this mod's version.

Edition Switch finds its own updates on Modrinth by its file, so that part only works for versions that are published there.
If you installed it with the CurseForge app, the app updates it instead. CurseForge's own API needs a private key that can't be
put in a mod, which is why updates and search use Modrinth.

## Find mods and texture packs

Press **+** next to the switch. Without a search it shows projects similar to what you have, and **Similar** on any result finds
more like it. Mods are installed with everything they require when Minecraft closes. Texture packs are there right away.
Betas are used only if there is no full release. Searching sends your search words, and checksums of your installed mod or pack
files, to Modrinth.

## Minecraft 26.4

ViaFabricPlusPeaks no longer gets updates for 26.4. The 26.4.1 one is used there: its version check is widened when it is
installed, and it is told to translate for 26.4.

## Which mods are on

Fabric can't unload a mod while the game is running, so mods change when Minecraft closes. A mod that is off gets
`.disabled` added to its file name, which Prism, Modrinth App and CurseForge also understand.

| Mod | Java | Bedrock |
| --- | --- | --- |
| ViaFabricPlusPeaks and mods that need it | off | on |
| Mods that add blocks, items or creatures | on | off |
| Everything else | on | on |

Press **...** next to the switch to change this for any mod. If a mod needs another one that is off, it is turned off too.
Mods you turned off yourself stay off.

If the game ever fails to start after switching editions, remove `.disabled` from the mod's file name, or add it to the mod that is
causing trouble.

## Known limits

- Bedrock play is incomplete, so some features behave differently or are missing.
- When Bedrock updates, joining can stop working until ViaFabricPlusPeaks is updated. That update then installs itself.
- For a new Minecraft Java version you need a build of this mod made for it. Fabric won't start with the old one.
- Some servers' anti-cheat may not accept a modified client.

## Build

Needs Java 25 and Gradle 9.9 or newer: `gradle build`. The mod ends up in `build/libs`.

To release a new version, raise `version` in `gradle.properties`, build, and upload the jar.
The `curseforge` folder has the project page and steps.

## Credits

The jar contains a copy of [ViaFabricPlusPeaks](https://github.com/Peaks2000/ViaFabricPlusPeaks), which is based on
[ViaFabricPlus](https://github.com/ViaVersion/ViaFabricPlus) and
[ViaBedrock](https://github.com/RaphiMC/ViaBedrock), all under GPL-3.0. It is
unmodified, except that on Minecraft 26.4 the accepted game version is widened during installation. Edition Switch is licensed under GPL-3.0 as well.
