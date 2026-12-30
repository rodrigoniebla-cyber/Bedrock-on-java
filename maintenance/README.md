# Weekly check

1. `python3 maintenance/check.py`. If nothing is new, stop.
2. Read what changed. Take over the original projects' work with `git subtree pull --squash` as described in `bedrock/README.md`.
   - Read every change that comes in before building it. Stop if anything is suspicious: new downloads or addresses, native files,
     anything that touches sign-in, or code that hides what it does.
   - Leave out the button that joins servers blocked by Mojang (the `blocked_server` folders, their entries in
     `viafabricplus.mixins.json` and their two texts).
   - Keep our name, links, version and 26.4 support when there are conflicts.
3. For a new Minecraft Java version, also change `minecraft_version`, `loader_version` and `fabric_api_version` in `gradle.properties`,
   the versions in `src/main/resources/fabric.mod.json` and in the `release` task in `build.gradle`, and
   `supported_minecraft_versions` in `bedrock/mod/gradle.properties`. This works only once the original projects support that version.
   Keep the older versions only if they still pass.
4. Raise the version numbers, add the version to `curseforge/changelog.md`, and update the jar name in `README.md` and
   `curseforge/HOW-TO-PUBLISH.md`.
5. `gradle release` (Java 25, Gradle 9.9 or newer). It runs all unit tests. Maven Central sometimes answers 429; wait and repeat.
6. Test in the real game, for every version in `download/latest.json`, one after the other (about three minutes each):

       bash tests/game/prepare.sh /some/empty/folder
       bash tests/game/run.sh /some/empty/folder download/edition-switch-VERSION.jar 26.4.1

   It has to say `PASS`. Look at the pictures in the folder too. The clicks are at fixed places on the screen, so if a screen moved,
   correct the test. Never weaken a check to make it pass.
7. **Release only if everything passed.** Pushing `download` to `main` updates every player's game. Put the new values in
   `maintenance/state.json`, push, check that the link in `README.md` gives the same file, then
   `bash maintenance/publish-curseforge.sh beta` (once).

If a new Bedrock version is out but the current release still passes against it, only update `state.json` and don't release.
If it can't be finished, push nothing to `main`, and say what is missing.
