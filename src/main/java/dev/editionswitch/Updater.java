package dev.editionswitch;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import dev.editionswitch.core.GameVersions;
import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.Modrinth;
import dev.editionswitch.core.Planner;
import dev.editionswitch.core.Settings;
import dev.editionswitch.core.Updates;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import net.fabricmc.loader.api.FabricLoader;

/** Gets the Bedrock mods out of this mod's own jar, and new versions of all three from Modrinth. */
final class Updater {
    /** Can point at a local server for testing. */
    private static final String API = System.getProperty("editionswitch.api", "https://api.MODRINTH.com/v2");
    private static final Map<String, String> PROJECTS = new LinkedHashMap<>();

    static {
        PROJECTS.put("viafabricplus", "rIC2XJV4");
        PROJECTS.put("viafabricplus-bedrock", "bKhHBluE");
    }

    static final Modrinth MODRINTH = new Modrinth(API, version("minecraft"), "edition-switch/" + version(Planner.OWN_ID));

    private final Updates updates;

    Updater(Updates updates) {
        this.updates = updates;
    }

    /** Makes the bundled Bedrock mods available if they are missing or older. Needs no internet. */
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

    /** Downloads what is new. A problem with one mod doesn't keep the others from updating. */
    void download(List<ModJar> mods, Settings settings) throws InterruptedException {
        for (Map.Entry<String, String> project : PROJECTS.entrySet()) {
            if (wanted(project.getKey(), mods, settings)) {
                try {
                    download(project.getKey(), MODRINTH.latest(project.getValue(), GameVersions.forBedrockMods(version("minecraft"))), mods, settings);
                } catch (IOException | RuntimeException e) {
                    EditionSwitch.LOGGER.warn("Couldn't check {} for updates: {}", project.getKey(), e.toString());
                }
            }
        }
        for (ModJar own : mods) {
            if (own.id().equals(Planner.OWN_ID) && own.enabled()) {
                try {
                    download(own.id(), MODRINTH.latestFor(Updates.sha512(own.file())), mods, settings);
                } catch (IOException | RuntimeException e) {
                    EditionSwitch.LOGGER.warn("Couldn't check {} for updates: {}", own.id(), e.toString());
                }
            }
        }
    }

    private void download(String id, Optional<Modrinth.Release> latest, List<ModJar> mods, Settings settings)
            throws IOException, InterruptedException {
        if (latest.isEmpty()) {
            return;
        }
        Modrinth.Release release = latest.get();
        if (settings.isRejected(id, release.version()) || has(id, release.version(), mods, settings)
            || has(id, release.version(), updates.waiting(), settings)) {
            return;
        }
        try (InputStream content = MODRINTH.download(release)) {
            if (updates.add(id, release.fileName(), content, release.sha512(),
                mod -> settings.isRejected(mod.id(), mod.version()), any -> installedVersion(any, mods, settings)) != null) {
                EditionSwitch.LOGGER.info("Downloaded {} {}", id, release.version());
            }
        }
    }

    /** Whether we look after this mod: not if the player turned it off or uses the Peaks fork instead. */
    private static boolean wanted(String id, List<ModJar> mods, Settings settings) {
        if (mods.stream().anyMatch(mod -> mod.provided().contains("viafabricpluspeaks"))) {
            return false;
        }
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
