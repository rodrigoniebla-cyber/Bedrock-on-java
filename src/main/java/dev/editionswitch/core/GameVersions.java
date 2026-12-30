package dev.editionswitch.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.zip.CRC32;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import java.util.zip.ZipOutputStream;

/**
 * Lets the Bedrock mods for Minecraft 26.4.1 run on 26.4.
 *
 * <p>ViaFabricPlus Bedrock was never released for 26.4, but the 26.4.1 one works there: ViaFabricPlus includes the translation
 * between the two, once it is told which one is running (see NativeVersionMixin).
 */
public final class GameVersions {
    private GameVersions() {
    }

    /** The game version whose Bedrock mods are used on this one. */
    public static String forBedrockMods(String gameVersion) {
        return gameVersion.equals("26.4") ? "26.4.1" : gameVersion;
    }

    /** Adds the game version to the ones that a mod file accepts, if its Bedrock mods are known to work there. */
    static void allow(Path jar, String gameVersion) throws IOException {
        if (forBedrockMods(gameVersion).equals(gameVersion)) {
            return;
        }
        Path changed = jar.resolveSibling(jar.getFileName() + ".changed.part");
        try {
            try (ZipFile in = new ZipFile(jar.toFile()); ZipOutputStream out = new ZipOutputStream(Files.newOutputStream(changed))) {
                for (ZipEntry entry : in.stream().toList()) {
                    byte[] content = in.getInputStream(entry).readAllBytes();
                    if (entry.getName().equals("fabric.mod.json")) {
                        content = allow(content, gameVersion);
                    }
                    ZipEntry copy = new ZipEntry(entry.getName());
                    copy.setTime(entry.getTime());
                    if (entry.getMethod() == ZipEntry.STORED) {
                        CRC32 crc = new CRC32();
                        crc.update(content);
                        copy.setMethod(ZipEntry.STORED);
                        copy.setSize(content.length);
                        copy.setCrc(crc.getValue());
                    }
                    out.putNextEntry(copy);
                    out.write(content);
                }
            }
            Files.move(changed, jar, StandardCopyOption.REPLACE_EXISTING);
        } finally {
            Files.deleteIfExists(changed);
        }
    }

    private static byte[] allow(byte[] metadata, String gameVersion) {
        JsonObject json = JsonParser.parseString(new String(metadata, StandardCharsets.UTF_8)).getAsJsonObject();
        JsonObject depends = json.getAsJsonObject("depends");
        JsonArray versions = new JsonArray();
        if (depends.get("minecraft").isJsonArray()) {
            versions.addAll(depends.getAsJsonArray("minecraft"));
        } else {
            versions.add(depends.get("minecraft"));
        }
        versions.add(gameVersion);
        depends.add("minecraft", versions);
        return json.toString().getBytes(StandardCharsets.UTF_8);
    }
}
