# Edition Switch

A Fabric mod for Minecraft Java 26.4 and 26.4.1 that adds a Java / Bedrock switch to the home screen.

In Bedrock mode you can join Bedrock servers, Realms, Xbox friends' worlds and worlds on the same Wi-Fi.
The Bedrock connection itself, including the Microsoft sign-in, is done by
our own Bedrock mod, which is based on [ViaFabricPlusPeaks](https://github.com/Peaks2000/ViaFabricPlusPeaks). Its source is in
the [`bedrock`](bedrock) folder.

**[Download edition-switch-1.6.3.jar](https://github.com/rodrigoniebla-cyber/Bedrock-on-java/raw/main/download/edition-switch-1.6.3.jar)** (32 MB)

## Install

Install [Fabric Loader](https://fabricmc.net/use/) 0.20.0 or newer, then put `edition-switch-1.6.3.jar` in your
`mods` folder. The Bedrock mod is inside it and is added to the folder when Minecraft closes for the first time, so start it twice.

Coming from an older version? Just replace the jar. The older Bedrock mods are replaced when Minecraft closes, so start it twice.
Coming from 1.2.0 or older, sign in to Bedrock again.

## Use

- Pick **Java** or **Bedrock** on the home screen. It switches right away, unless you have mods that add blocks, items or
  creatures. Those have to be turned off for Bedrock, so Minecraft closes and you start it again from your launcher.
- In Bedrock mode, choose **Bedrock Multiplayer > Sign In to Bedrock** once, with the Microsoft account you use for Bedrock.
- Singleplayer always opens your Java worlds. Bedrock servers are kept in their own list.

## Updates

Every launch, the mod looks in the `download` folder of this repository for a new version of itself, which also brings the
matching Bedrock mod. It downloads in the background and is installed when Minecraft closes. Each Minecraft instance with the mod
keeps itself up to date. After an update, start Minecraft twice to get the new Bedrock mod as well.

- The download has to match the checksum in `latest.json`.
- If the game crashes before the home screen after something was installed, that is undone when it closes.
- To turn updates off, press **...** next to the switch.

## Find mods and texture packs

Press **+** next to the switch. Without a search it shows projects similar to what you have, and **Similar** on any result finds
more like it. Mods are installed with everything they require when Minecraft closes. Texture packs are there right away.
Betas are used only if there is no full release. Searching sends your search words, and checksums of your installed mod or pack
files, to Modrinth.

## Which mods are on

Bedrock support stays loaded but does nothing while you play Java, so most players never need a restart.
Mods that add blocks, items or creatures stop you from joining Bedrock, and Fabric can't unload a mod while the game is running.
So those change when Minecraft closes. A mod that is off gets
`.disabled` added to its file name, which Prism, Modrinth App and CurseForge also understand.

| Mod | Java | Bedrock |
| --- | --- | --- |
| Mods that add blocks, items or creatures | on | off |
| Everything else | on | on |

Press **...** next to the switch to change this for any mod. If a mod needs another one that is off, it is turned off too.
Mods you turned off yourself stay off.

If the game ever fails to start after switching editions, remove `.disabled` from the mod's file name, or add it to the mod that is
causing trouble.

## Known limits

- Bedrock play is incomplete, so some features behave differently or are missing.
- When Bedrock updates, joining can stop working until this mod is updated. That update then installs itself.
- For a new Minecraft Java version you need a build of this mod made for it. Fabric won't start with the old one.
- Some servers' anti-cheat may not accept a modified client.

## Maintenance

The steps for a weekly look at new Minecraft versions are in [`maintenance/README.md`](maintenance/README.md).

## Build

Needs Java 25 and Gradle 9.9 or newer: `gradle build`. The mod ends up in `build/libs`. The first build takes a while, because it
also builds everything in `bedrock`.

To release a new version:

1. Raise `version` in `gradle.properties`. If something in `bedrock` changed, also set `project_version` in
   `bedrock/mod/gradle.properties` to the date.
2. Run `gradle release`. It puts the jar and `latest.json` in `download`.
3. Push to `main`. From then on, players' games update to it, so test it first.
4. Upload the jar to CurseForge. The `curseforge` folder has the project page and steps.

## Credits

The Bedrock mod is based on [ViaFabricPlusPeaks](https://github.com/Peaks2000/ViaFabricPlusPeaks) by Peaks2000,
[ViaFabricPlus](https://github.com/ViaVersion/ViaFabricPlus) by Florian Reuth and [ViaBedrock](https://github.com/RaphiMC/ViaBedrock)
by RK_01, and their contributors. [`bedrock/README.md`](bedrock/README.md) lists what we changed. Everything here is licensed under
GPL-3.0.
