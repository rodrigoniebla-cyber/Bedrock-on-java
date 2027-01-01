/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 *
 * This program is distributed in the hope that it will be useful,
 * but WITHOUT ANY WARRANTY; without even the implied warranty of
 * MERCHANTABILITY or FITNESS FOR A PARTICULAR PURPOSE.  See the
 * GNU General Public License for more details.
 *
 * You should have received a copy of the GNU General Public License
 * along with this program.  If not, see <http://www.gnu.org/licenses/>.
 */
package net.raphimc.viabedrock.api.resourcepack.definition;

import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.util.GsonUtil;

import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;

/**
 * Packs can use the pictures of the Bedrock game without shipping them. This finds the matching picture in the Java game.
 * Only the names are bundled, the pictures are read from the player's own game.
 */
public final class VanillaTextures {

    private static final String NAMES = "assets/viabedrock/data/custom/vanilla_textures.json";
    private static final JsonObject DATA = read();

    private VanillaTextures() {
    }

    private static JsonObject read() {
        try (InputStream stream = open(NAMES)) {
            return stream == null ? new JsonObject() : GsonUtil.getGson().fromJson(new InputStreamReader(stream, StandardCharsets.UTF_8), JsonObject.class);
        } catch (final IOException e) {
            return new JsonObject();
        }
    }

    private static InputStream open(final String path) {
        final InputStream stream = VanillaTextures.class.getClassLoader().getResourceAsStream(path);
        final ClassLoader context = Thread.currentThread().getContextClassLoader();
        return stream != null || context == null ? stream : context.getResourceAsStream(path);
    }

    private static String name(final String group, final String key) {
        return DATA.has(group) && DATA.getAsJsonObject(group).has(key) ? DATA.getAsJsonObject(group).get(key).getAsString() : null;
    }

    /** @return the Bedrock path of a picture in the game's own block atlas or null */
    public static String terrainPath(final String alias) {
        final String path = name("terrain", alias);
        return path == null ? null : "textures/" + path;
    }

    /** @return the Bedrock path of a picture in the game's own item atlas or null */
    public static String itemPath(final String alias) {
        final String path = name("items", alias);
        return path == null ? null : "textures/" + path;
    }

    /** @return the Java texture, for example block/oak_planks, or null */
    public static String javaTexture(final String bedrockPath) {
        if (bedrockPath == null || !bedrockPath.startsWith("textures/")) {
            return null;
        }
        final int dot = bedrockPath.lastIndexOf('.');
        return name("paths", bedrockPath.substring("textures/".length(), dot > bedrockPath.lastIndexOf('/') ? dot : bedrockPath.length()));
    }

    /** @return the PNG of a Java texture or null if the game's files can't be read, for example on a proxy */
    public static byte[] png(final String javaTexture) {
        return gameFile("assets/minecraft/textures/" + javaTexture + ".png");
    }

    public static byte[] animation(final String javaTexture) {
        return gameFile("assets/minecraft/textures/" + javaTexture + ".png.mcmeta");
    }

    private static byte[] gameFile(final String path) {
        try (InputStream stream = open(path)) {
            return stream == null ? null : stream.readAllBytes();
        } catch (final IOException e) {
            return null;
        }
    }

}
