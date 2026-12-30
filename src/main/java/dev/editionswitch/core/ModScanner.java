package dev.editionswitch.core;

import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Comparator;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipInputStream;

/** Reads the Fabric mods in a folder, both the active ones and those ending in {@value #OFF_SUFFIX}. */
public final class ModScanner {
    /** The ending that Prism, Modrinth App and CurseForge use for a mod that is turned off. */
    public static final String OFF_SUFFIX = ".disabled";

    private static final String METADATA = "fabric.mod.json";
    private static final Contents NOT_A_MOD = new Contents(null, null, null, Set.of(), Map.of(), Map.of());
    /** What was read from each file, so that looking again is instant. Turning a mod on or off doesn't change it. */
    private static final Map<FileKey, Contents> CACHE = new ConcurrentHashMap<>();

    private record FileKey(Path jar, long size, long modified) {
    }

    private record Contents(String id, String name, String version, Set<String> provided, Map<String, List<String>> requires,
                            Map<String, List<String>> breaks) {
    }

    private ModScanner() {
    }

    public static List<ModJar> scan(Path modsDir) throws IOException {
        if (!Files.isDirectory(modsDir)) {
            return List.of();
        }
        List<Path> files;
        try (Stream<Path> list = Files.list(modsDir)) {
            files = list.toList();
        }
        return files.parallelStream()
            .map(ModScanner::tryRead)
            .filter(Objects::nonNull)
            .sorted(Comparator.comparing(ModJar::name, String.CASE_INSENSITIVE_ORDER).thenComparing(ModJar::file))
            .toList();
    }

    /** Returns null for anything that isn't a mod we can understand, so that it is left alone. */
    private static ModJar tryRead(Path file) {
        String name = file.getFileName().toString();
        boolean enabled = name.endsWith(".jar");
        if (!Files.isRegularFile(file) || !enabled && !name.endsWith(".jar" + OFF_SUFFIX)) {
            return null;
        }
        try {
            return read(file, enabled);
        } catch (IOException | RuntimeException unreadable) {
            return null;
        }
    }

    private static ModJar read(Path file, boolean enabled) throws IOException {
        long modified = Files.getLastModifiedTime(file).toMillis();
        String name = file.getFileName().toString();
        String jarName = enabled ? name : name.substring(0, name.length() - OFF_SUFFIX.length());
        FileKey key = new FileKey(file.resolveSibling(jarName), Files.size(file), modified);
        Contents contents = CACHE.get(key);
        if (contents == null) {
            contents = open(file);
            CACHE.put(key, contents);
        }
        return contents.id() == null ? null
            : new ModJar(file, enabled, modified, contents.id(), contents.name(), contents.version(),
                contents.provided(), contents.requires(), contents.breaks());
    }

    private static Contents open(Path file) throws IOException {
        Set<String> provided = new HashSet<>();
        try (ZipFile zip = new ZipFile(file.toFile())) {
            ZipEntry metadata = zip.getEntry(METADATA);
            if (metadata == null) {
                return NOT_A_MOD;
            }
            JsonObject json = parse(zip.getInputStream(metadata), provided);
            for (String nested : nestedJars(json)) {
                ZipEntry entry = zip.getEntry(nested);
                if (entry != null) {
                    collect(zip.getInputStream(entry).readAllBytes(), provided);
                }
            }
            String id = json.get("id").getAsString();
            String name = json.has("name") ? json.get("name").getAsString() : id;
            String version = json.has("version") ? json.get("version").getAsString() : "";
            return new Contents(id, name, version, Set.copyOf(provided), ranges(json, "depends"), ranges(json, "breaks"));
        }
    }

    /** Adds the ids found in a bundled jar, and in any jars bundled in that one. */
    private static void collect(byte[] jar, Set<String> provided) throws IOException {
        Set<String> nested = Set.of();
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (entry.getName().equals(METADATA)) {
                    nested = nestedJars(parse(zip, provided));
                    break;
                }
            }
        }
        if (nested.isEmpty()) {
            return;
        }
        try (ZipInputStream zip = new ZipInputStream(new ByteArrayInputStream(jar))) {
            for (ZipEntry entry; (entry = zip.getNextEntry()) != null; ) {
                if (nested.contains(entry.getName())) {
                    collect(zip.readAllBytes(), provided);
                }
            }
        }
    }

    private static JsonObject parse(InputStream metadata, Set<String> provided) throws IOException {
        JsonObject json = JsonParser.parseString(new String(metadata.readAllBytes(), StandardCharsets.UTF_8)).getAsJsonObject();
        provided.add(json.get("id").getAsString());
        if (json.has("provides")) {
            for (JsonElement alias : json.getAsJsonArray("provides")) {
                provided.add(alias.getAsString());
            }
        }
        return json;
    }

    private static Map<String, List<String>> ranges(JsonObject json, String key) {
        Map<String, List<String>> ranges = new HashMap<>();
        if (json.has(key)) {
            json.getAsJsonObject(key).asMap().forEach((id, versions) -> ranges.put(id, versions.isJsonArray()
                ? versions.getAsJsonArray().asList().stream().map(JsonElement::getAsString).toList()
                : List.of(versions.getAsString())));
        }
        return Map.copyOf(ranges);
    }

    private static Set<String> nestedJars(JsonObject json) {
        Set<String> files = new HashSet<>();
        if (json.has("jars")) {
            for (JsonElement nested : json.getAsJsonArray("jars")) {
                files.add(nested.getAsJsonObject().get("file").getAsString());
            }
        }
        return files;
    }
}
