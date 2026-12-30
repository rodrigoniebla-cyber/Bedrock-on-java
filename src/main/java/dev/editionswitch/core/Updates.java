package dev.editionswitch.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.security.DigestInputStream;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;
import java.util.stream.Stream;
import net.fabricmc.loader.api.SemanticVersion;
import net.fabricmc.loader.api.Version;
import net.fabricmc.loader.api.VersionParsingException;
import net.fabricmc.loader.api.metadata.version.VersionPredicate;

/**
 * New versions waiting to be put in the mods folder when the game closes, and the ones they replaced.
 *
 * <p>A waiting file stays here until everything it requires is present, so an update can't stop the game from starting
 * because of a missing requirement. The replaced file is kept until the new one has reached the home screen.
 */
public final class Updates {
    /** What the fork that is used now calls itself, next to the id it took over. */
    private static final String PEAKS = "viafabricpluspeaks";
    /** Was used up to version 1.2.0 of this mod. */
    private static final String ADDON = "viafabricplus-bedrock";

    private final Path waiting;
    private final Path previous;
    private final Path discarded;
    private final Path mods;

    private final String gameVersion;

    /** @param mods the folder after the updates, @param moves what to do to get there */
    public record Result(List<ModJar> mods, List<Move> moves) {
        /** Files for the first install of a mod are only moved if the plan turns that mod on. */
        public List<ModFiles.Move> movesFor(Planner.Plan plan) {
            List<ModFiles.Move> all = new ArrayList<>();
            for (Move move : moves) {
                if (!move.firstInstall() || plan.turnOn().stream().anyMatch(mod -> mod.file().equals(move.files().to()))) {
                    all.add(move.files());
                }
            }
            all.addAll(plan.moves());
            return all;
        }

        public String version(String id) {
            return mods.stream().filter(mod -> mod.id().equals(id) && moves.stream().anyMatch(move -> move.installs()
                && move.files().to().equals(mod.file()))).map(ModJar::version).findFirst().orElse("");
        }

        /** Ids of mods that get a different file. */
        public List<String> changed(Planner.Plan plan) {
            return moves.stream().filter(move -> move.installs()
                && (!move.firstInstall() || plan.turnOn().stream().anyMatch(mod -> mod.id().equals(move.id())))).map(Move::id).toList();
        }
    }

    public record Move(String id, ModFiles.Move files, boolean installs, boolean firstInstall) {
    }

    public Updates(Path dir, Path mods, String gameVersion) {
        this.gameVersion = gameVersion;
        this.waiting = dir.resolve("waiting");
        this.previous = dir.resolve("previous");
        this.discarded = dir.resolve("discarded");
        this.mods = mods;
    }

    public List<ModJar> waiting() throws IOException {
        return ModScanner.scan(waiting);
    }

    /**
     * Adds a file, unless it was rejected before or isn't newer than what is there.
     *
     * @param id     the mod this has to be, or null for any mod
     * @param sha512 what the file has to match, or null if it comes from this mod's own jar
     * @param installedVersion gives the version of a mod that is installed, or null
     * @return the mod if it is now waiting, or else null
     */
    public synchronized ModJar add(String id, String fileName, InputStream content, String sha512, Predicate<ModJar> rejected,
                                   Function<String, String> installedVersion) throws IOException {
        Files.createDirectories(waiting);
        Path part = Files.createTempFile(waiting, "download", ".part");
        try {
            String actual = copy(content, part);
            if (sha512 != null && !sha512.equalsIgnoreCase(actual)) {
                throw new IOException(fileName + " doesn't match its checksum");
            }
            ModJar mod = read(part);
            if (mod == null || id != null && !mod.id().equals(id)) {
                throw new IOException(fileName + " isn't the mod " + id);
            }
            String installed = installedVersion.apply(mod.id());
            if (rejected.test(mod) || installed != null && !isNewer(mod.version(), installed)) {
                return null;
            }
            if (Planner.BEDROCK_MODS.contains(mod.id()) && !accepts(mod.requires().getOrDefault("minecraft", List.of("*")), gameVersion)) {
                GameVersions.allow(part, gameVersion);
            }
            for (ModJar other : waiting()) {
                if (other.id().equals(mod.id())) {
                    if (!isNewer(mod.version(), other.version())) {
                        return null;
                    }
                    Files.delete(other.file());
                }
            }
            Files.move(part, waiting.resolve(safeName(fileName, mod.id(), mod.version())), StandardCopyOption.REPLACE_EXISTING);
            return mod;
        } finally {
            Files.deleteIfExists(part);
        }
    }

    /** Takes back waiting files that were just added. */
    public synchronized void remove(List<ModJar> added) throws IOException {
        for (ModJar mod : waiting()) {
            if (added.stream().anyMatch(any -> any.id().equals(mod.id()) && any.version().equals(mod.version()))) {
                Files.deleteIfExists(mod.file());
            }
        }
    }

    /** Puts a texture pack in its folder. Returns false if a file with that name is already there. */
    public static boolean addPack(Path folder, String fileName, String id, InputStream content, String sha512) throws IOException {
        Files.createDirectories(folder);
        // Pack names often have spaces and symbols, which are fine as long as they can't lead to another folder.
        String name = fileName.replaceAll("[^\\p{L}\\p{N} ._+()\\[\\]'!&-]", "_");
        Path target = folder.resolve(name.matches("[\\p{L}\\p{N}(\\[].{0,150}\\.zip") ? name : id + ".zip");
        if (Files.exists(target)) {
            return false;
        }
        Path part = Files.createTempFile(folder, "download", ".part");
        try {
            if (!sha512.equalsIgnoreCase(copy(content, part))) {
                throw new IOException(fileName + " doesn't match its checksum");
            }
            Files.move(part, target);
            return true;
        } finally {
            Files.deleteIfExists(part);
        }
    }

    private static ModJar read(Path part) throws IOException {
        // The scanner goes by file name, so it gets a folder with just this file under a jar name.
        Path dir = Files.createTempDirectory(part.getParent(), "check");
        Path jar = dir.resolve("mod.jar");
        try {
            Files.move(part, jar);
            List<ModJar> found = ModScanner.scan(dir);
            return found.isEmpty() ? null : found.getFirst();
        } finally {
            if (Files.exists(jar)) {
                Files.move(jar, part);
            }
            Files.deleteIfExists(dir);
        }
    }

    /**
     * Shows what the mods folder looks like with the waiting files in it.
     *
     * @param loaderVersion version of something that isn't a mod file, such as the game or Java, or null
     */
    public Result overlay(List<ModJar> current, Settings settings, Function<String, String> loaderVersion) throws IOException {
        List<ModJar> usable = new ArrayList<>();
        for (ModJar update : waiting()) {
            ModJar installed = active(current, settings, update.id());
            boolean present = current.stream().anyMatch(mod -> mod.id().equals(update.id()));
            // A mod that is there but was turned off by the player is left alone.
            if (installed != null ? isNewer(update.version(), installed.version()) : !present) {
                usable.add(update);
            }
        }
        List<ModJar> chosen = compatible(usable, current, settings, loaderVersion);

        List<ModJar> result = new ArrayList<>(current);
        List<Move> moves = new ArrayList<>();
        for (ModJar update : chosen) {
            ModJar old = active(current, settings, update.id());
            boolean enabled = old != null && old.enabled();
            Path target = mods.resolve(update.file().getFileName() + (enabled ? "" : ModScanner.OFF_SUFFIX));
            if (old != null) {
                result.remove(old);
                moves.add(new Move(update.id(), new ModFiles.Move(old.file(), previous.resolve(update.id()).resolve(enabledName(old))), false, false));
            } else {
                settings.turnedOff.add(update.id());
            }
            if (update.provided().contains(PEAKS)) {
                // Contains the addon, so the separate one has to go. It comes back if the update is undone.
                ModJar addon = active(current, settings, ADDON);
                if (addon != null) {
                    result.remove(addon);
                    moves.add(new Move(update.id(), new ModFiles.Move(addon.file(), previous.resolve(update.id()).resolve(enabledName(addon))), false, false));
                }
            }
            moves.add(new Move(update.id(), new ModFiles.Move(update.file(), target), true, old == null));
            result.add(update.at(target, enabled));
        }
        return new Result(List.copyOf(result), List.copyOf(moves));
    }

    private static String enabledName(ModJar mod) {
        String name = mod.file().getFileName().toString();
        return mod.enabled() ? name : name.substring(0, name.length() - ModScanner.OFF_SUFFIX.length());
    }

    /** Leaves out updates until the rest fits together and with the installed mods. */
    private static List<ModJar> compatible(List<ModJar> updates, List<ModJar> current, Settings settings, Function<String, String> loaderVersion) {
        List<ModJar> chosen = new ArrayList<>(updates);
        while (chosen.removeAll(problems(chosen, current, settings, loaderVersion))) {
            // Leaving one out can take away what another one requires.
        }
        return chosen;
    }

    private static Set<ModJar> problems(List<ModJar> updates, List<ModJar> current, Settings settings, Function<String, String> loaderVersion) {
        Map<String, ModJar> all = new HashMap<>();
        for (ModJar mod : current) {
            ModJar active = active(current, settings, mod.id());
            if (active != null) {
                all.put(mod.id(), active);
            }
        }
        updates.forEach(update -> all.put(update.id(), update));
        Set<ModJar> problems = new HashSet<>();
        for (ModJar mod : all.values()) {
            // For an installed mod, only what it says about an update matters.
            mod.requires().forEach((id, ranges) -> {
                ModJar other = all.get(id);
                ModJar cause = updates.contains(mod) ? mod : updates.contains(other) ? other : null;
                String version = other != null ? other.version() : loaderVersion.apply(id);
                boolean bundled = other == null && all.values().stream().anyMatch(any -> any.provided().contains(id));
                if (cause != null && !bundled && (version == null || !accepts(ranges, version))) {
                    problems.add(cause);
                }
            });
            mod.breaks().forEach((id, ranges) -> {
                ModJar other = all.get(id);
                ModJar cause = updates.contains(mod) ? mod : updates.contains(other) ? other : null;
                String version = other != null ? other.version() : loaderVersion.apply(id);
                if (cause != null && version != null && accepts(ranges, version)) {
                    problems.add(cause);
                }
            });
        }
        return problems;
    }

    private static ModJar active(List<ModJar> mods, Settings settings, String id) {
        return mods.stream().filter(mod -> mod.id().equals(id) && (mod.enabled() || settings.turnedOff.contains(id)))
            .reduce((a, b) -> a.enabled() != b.enabled() ? (a.enabled() ? a : b) : (a.modified() >= b.modified() ? a : b)).orElse(null);
    }

    /** Clears the way for new moves. Only the latest replaced version of a mod is kept. */
    public void prepare(Result result) throws IOException {
        Files.createDirectories(mods);
        for (String id : result.moves().stream().map(Move::id).distinct().toList()) {
            forget(id);
        }
        for (Move move : result.moves()) {
            if (!move.installs()) {
                Files.createDirectories(move.files().to().getParent());
            }
        }
    }

    /** Removes the kept copy of the version before an update. */
    public void forget(String id) throws IOException {
        deleteFiles(previous.resolve(id));
    }

    /** Puts back what an update replaced, or takes out what was new, and makes sure it isn't installed again. */
    public List<ModFiles.Move> undo(Set<String> ids, List<ModJar> current, Settings settings) throws IOException {
        List<ModFiles.Move> moves = new ArrayList<>();
        for (String id : ids) {
            List<ModJar> old = ModScanner.scan(previous.resolve(id));
            ModJar broken = active(current, settings, id);
            String tried = settings.unprovenVersions.remove(id);
            settings.unproven.remove(id);
            if (broken == null || !broken.version().equals(tried)) {
                continue;
            }
            settings.rejected.add(id + " " + tried);
            Files.createDirectories(discarded);
            moves.add(new ModFiles.Move(broken.file(), discarded.resolve(System.nanoTime() + "-" + broken.file().getFileName())));
            for (ModJar mod : old) {
                moves.add(new ModFiles.Move(mod.file(), mods.resolve(mod.file().getFileName()
                    + (broken.enabled() ? "" : ModScanner.OFF_SUFFIX))));
            }
        }
        return moves;
    }

    /** Deletes files that are no longer needed: undone updates, and waiting ones that aren't newer anymore. */
    public void clean(List<ModJar> current, Settings settings) throws IOException {
        deleteFiles(discarded);
        if (Files.isDirectory(waiting)) {
            // Left behind when the game closed during a download.
            try (Stream<Path> files = Files.list(waiting)) {
                for (Path file : files.toList()) {
                    boolean old = Files.getLastModifiedTime(file).toInstant().isBefore(Instant.now().minus(Duration.ofHours(1)));
                    if (old && Files.isDirectory(file)) {
                        deleteFiles(file);
                    }
                    if (old && !file.toString().endsWith(".jar")) {
                        Files.deleteIfExists(file);
                    }
                }
            }
        }
        for (ModJar update : waiting()) {
            ModJar installed = active(current, settings, update.id());
            if (update.id().equals(ADDON) || installed != null && !isNewer(update.version(), installed.version())) {
                Files.deleteIfExists(update.file());
            }
        }
    }

    private static void deleteFiles(Path dir) throws IOException {
        if (Files.isDirectory(dir)) {
            try (Stream<Path> files = Files.list(dir)) {
                for (Path file : files.toList()) {
                    Files.deleteIfExists(file);
                }
            }
        }
    }

    /** Whether a mod's version is the one listed on Modrinth. Some files add "-modrinth.1" to it. */
    public static boolean isVersion(String version, String listed) {
        return version.equals(listed) || version.startsWith(listed + "-modrinth.");
    }

    public static boolean isNewer(String version, String than) {
        try {
            return SemanticVersion.parse(version).compareTo((Version) SemanticVersion.parse(than)) > 0;
        } catch (VersionParsingException unusual) {
            return false;
        }
    }

    private static boolean accepts(List<String> ranges, String version) {
        try {
            Version parsed = Version.parse(version);
            for (String range : ranges) {
                if (VersionPredicate.parse(range).test(parsed)) {
                    return true;
                }
            }
        } catch (VersionParsingException unusual) {
            return false;
        }
        return false;
    }

    public static String sha512(Path file) throws IOException {
        try (InputStream in = Files.newInputStream(file)) {
            return copy(in, null);
        }
    }

    /** Copies to the file, if there is one, and returns the SHA-512 of the content. */
    private static String copy(InputStream content, Path file) throws IOException {
        try {
            DigestInputStream in = new DigestInputStream(content, MessageDigest.getInstance("SHA-512"));
            if (file == null) {
                in.transferTo(java.io.OutputStream.nullOutputStream());
            } else {
                Files.copy(in, file, StandardCopyOption.REPLACE_EXISTING);
            }
            return HexFormat.of().formatHex(in.getMessageDigest().digest());
        } catch (NoSuchAlgorithmException e) {
            throw new IllegalStateException(e);
        }
    }

    private static String safeName(String name, String id, String version) {
        return name.matches("[A-Za-z0-9][A-Za-z0-9._+-]{0,120}\\.jar") ? name : (id + "-" + version).replaceAll("[^A-Za-z0-9._+-]", "_") + ".jar";
    }
}
