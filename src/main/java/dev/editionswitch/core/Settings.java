package dev.editionswitch.core;

import com.google.gson.Gson;
import com.google.gson.GsonBuilder;
import com.google.gson.JsonParseException;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.TreeSet;

/** What is remembered between launches. */
public final class Settings {
    private static final Gson GSON = new GsonBuilder().setPrettyPrinting().create();

    public Edition edition = Edition.JAVA;
    /** Choices the player made, by mod id. Mods not listed here use their default. */
    public Map<String, Rule> rules = new TreeMap<>();
    /** Mods seen adding blocks, items or creatures. Kept because a mod that is off can't be inspected. */
    public Set<String> contentMods = new TreeSet<>();
    /** Mods this mod turned off. Only these are ever turned back on. */
    public Set<String> turnedOff = new TreeSet<>();
    /** Whether to look for new versions at every launch. */
    public boolean autoUpdate = true;
    /** Updates that haven't reached the home screen yet, with the number of launches that failed. */
    public Map<String, Integer> unproven = new TreeMap<>();
    /** Which version of the mods above is being tried. */
    public Map<String, String> unprovenVersions = new TreeMap<>();
    /** Mod id and version of what stopped the game from starting. These are not installed again by themselves. */
    public Set<String> rejected = new TreeSet<>();

    public boolean isRejected(String id, String version) {
        return rejected.stream().anyMatch(entry -> entry.startsWith(id + " ") && Updates.isVersion(entry.substring(id.length() + 1), version));
    }

    public static Settings load(Path file) throws IOException {
        if (!Files.exists(file)) {
            return new Settings();
        }
        Settings settings;
        try {
            settings = GSON.fromJson(Files.readString(file), Settings.class);
        } catch (JsonParseException e) {
            throw new IOException("Unreadable settings in " + file, e);
        }
        if (settings == null) {
            settings = new Settings();
        }
        Settings defaults = new Settings();
        if (settings.edition == null) settings.edition = defaults.edition;
        if (settings.rules == null) settings.rules = defaults.rules;
        if (settings.contentMods == null) settings.contentMods = defaults.contentMods;
        if (settings.turnedOff == null) settings.turnedOff = defaults.turnedOff;
        if (settings.unproven == null) settings.unproven = defaults.unproven;
        if (settings.rejected == null) settings.rejected = defaults.rejected;
        if (settings.unprovenVersions == null) settings.unprovenVersions = defaults.unprovenVersions;
        settings.unproven.values().removeIf(failures -> failures == null);
        settings.rules.values().removeIf(rule -> rule == null);
        return settings;
    }

    public void save(Path file) throws IOException {
        Files.createDirectories(file.getParent());
        Path temp = file.resolveSibling(file.getFileName() + ".tmp");
        Files.writeString(temp, GSON.toJson(this));
        Files.move(temp, file, StandardCopyOption.REPLACE_EXISTING);
    }
}
