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
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import org.cube.converter.data.bedrock.BedrockEntityData;
import org.cube.converter.parser.bedrock.data.impl.BedrockEntityParser;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

// https://wiki.bedrock.dev/entities/entity-intro-rp.html
public class EntityDefinitions {

    private final Map<String, EntityDefinition> entities = new HashMap<>();
    private final Map<String, SpawnEgg> spawnEggs = new HashMap<>();

    public EntityDefinitions(final ResourcePackStorage resourcePackStorage) {
        for (ResourcePack pack : resourcePackStorage.getPackStackBottomToTop()) {
            for (String entityPath : pack.content().getFilesDeep("entity/", ".json")) {
                try {
                    final BedrockEntityData entityData = BedrockEntityParser.parse(pack.content().getString(entityPath));
                    final String identifier = Key.namespaced(entityData.getIdentifier());
                    this.entities.put(identifier, new EntityDefinition(identifier, entityData));
                    this.readSpawnEgg(identifier, pack.content().getJson(entityPath));
                } catch (final Throwable e) {
                    ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Failed to parse entity definition " + entityPath + " in pack " + pack.key(), e);
                }
            }
        }
    }

    private void readSpawnEgg(final String identifier, final JsonObject file) {
        if (file.get("minecraft:client_entity") instanceof JsonObject entity && entity.get("description") instanceof JsonObject description
            && description.get("spawn_egg") instanceof JsonObject egg) {
            this.spawnEggs.put(identifier + "_spawn_egg", new SpawnEgg(
                egg.has("texture") ? egg.get("texture").getAsString() : null, egg.has("texture_index") ? egg.get("texture_index").getAsInt() : 0,
                color(egg, "base_color"), color(egg, "overlay_color")));
        }
    }

    private static int color(final JsonObject egg, final String name) {
        try {
            return egg.has(name) ? Integer.parseInt(egg.get(name).getAsString().replace("#", ""), 16) & 0xFFFFFF : 0xFFFFFF;
        } catch (final NumberFormatException e) {
            return 0xFFFFFF;
        }
    }

    /** @return the spawn eggs by their item identifier */
    public Map<String, SpawnEgg> spawnEggs() {
        return Collections.unmodifiableMap(this.spawnEggs);
    }

    public EntityDefinition get(final String identifier) {
        return this.entities.get(identifier);
    }

    public Map<String, EntityDefinition> entities() {
        return Collections.unmodifiableMap(this.entities);
    }

    /** @param texture the item texture or null if the egg is only colored */
    public record SpawnEgg(String texture, int textureIndex, int baseColor, int overlayColor) {
    }

    public record EntityDefinition(String identifier, BedrockEntityData entityData) {
    }

}
