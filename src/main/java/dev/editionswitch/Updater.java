package dev.editionswitch;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.Modrinth;
import dev.editionswitch.core.OwnReleases;
import dev.editionswitch.core.Planner;
import dev.editionswitch.core.Settings;
import dev.editionswitch.core.Updates;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;

/** Gets the Bedrock mod out of this mod's own jar, and new versions of this mod, which bring a new Bedrock mod along, from GitHub. */
final class Updater {
    /** These can point at a local server for testing. */
    private static final String API = System.getProperty("editionswitch.api", "https://api.modrinth.com/v2");
    private static final String RELEASES = System.getProperty("editionswitch.releases",
        "https://raw.githubusercontent.com/rodrigoniebla-cyber/Bedrock-on-java/main/download/");
    private static final String USER_AGENT = "edition-switch/" + version(Planner.OWN_ID);

    static final Modrinth MODRINTH = new Modrinth(API, USER_AGENT);
    private static final OwnReleases OWN = new OwnReleases(RELEASES, USER_AGENT);

    private final Updates updates;

    Updater(Updates updates) {
        this.updates = updates;
    }

    /** Makes the bundled Bedrock mod available if it is missing or older. Needs no internet. */
    void unpackBundled(List<ModJar> mods, Settings settings) throws IOException {
        try (InputStream index = resource("index.json")) {
            if (index == null) {
                return;
            }
            JsonObject bundled = JsonParser.parseString(new String(index.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
            for (Map.Entry<String, JsonElement> entry : bundled.entrySet()) {
                String id = entry.getKey();
                String version = entry.getValue().getAsString();
                String fileName = id + "-" + version + ".jar";
                if (settings.isRejected(id, version) || !wanted(id, mods, settings) || has(id, version, mods, settings) || has(id, version, updates.waiting(), settings)) {
                    continue;
                }
                try (InputStream jar = resource(id + ".jar")) {
                    updates.add(id, fileName, jar, null, mod -> settings.isRejected(mod.id(), mod.version()), any -> installedVersion(any, mods, settings));
                }
            }
        }
    }

    /** Downloads a newer version of this mod, if there is one. */
    void download(List<ModJar> mods, Settings settings) throws IOException, InterruptedException {
        String id = Planner.OWN_ID;
        Optional<Modrinth.Release> latest = OWN.latest(version("minecraft"));
        if (latest.isEmpty()) {
            return;
        }
        Modrinth.Release release = latest.get();
        if (settings.isRejected(id, release.version()) || has(id, release.version(), mods, settings)
            || has(id, release.version(), updates.waiting(), settings)) {
            return;
        }
        try (InputStream content = OWN.download(release)) {
            if (updates.add(id, release.fileName(), content, release.sha512(),
                mod -> settings.isRejected(mod.id(), mod.version()), any -> installedVersion(any, mods, settings)) != null) {
                EditionSwitch.LOGGER.info("Downloaded {} {}", id, release.version());
            }
        }
    }

    /** Whether we look after this mod: not if the player turned it off. */
    private static boolean wanted(String id, List<ModJar> mods, Settings settings) {
        return mods.stream().noneMatch(mod -> mod.id().equals(id)) || installedVersion(id, mods, settings) != null;
    }

    /** Whether the version, or a newer one, is there. */
    private static boolean has(String id, String version, List<ModJar> mods, Settings settings) {
        return mods.stream().anyMatch(mod -> mod.id().equals(id) && (mod.enabled() || settings.turnedOff.contains(id))
            && (mod.version().equals(version) || Updates.isNewer(mod.version(), version)));
    }

    static String installedVersion(String id, List<ModJar> mods, Settings settings) {
        return mods.stream().filter(mod -> mod.id().equals(id) && (mod.enabled() || settings.turnedOff.contains(id)))
            .map(ModJar::version).reduce((a, b) -> Updates.isNewer(b, a) ? b : a).orElse(null);
    }

    static String version(String id) {
        return FabricLoader.getInstance().getModContainer(id)
            .map(mod -> mod.getMetadata().getVersion().getFriendlyString()).orElse(null);
    }

    private static InputStream resource(String name) {
        return Updater.class.getResourceAsStream("/edition_switch_bundled/" + name);
    }
}
