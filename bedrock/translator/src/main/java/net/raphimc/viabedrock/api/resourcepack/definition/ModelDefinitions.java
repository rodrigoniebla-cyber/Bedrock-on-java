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

import com.viaversion.viaversion.libs.gson.JsonArray;
import com.viaversion.viaversion.libs.gson.JsonElement;
import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.util.GsonUtil;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import org.cube.converter.model.impl.bedrock.BedrockGeometryModel;
import org.cube.converter.parser.bedrock.geometry.BedrockGeometryParser;

import java.util.Collections;
import java.util.HashMap;
import java.util.Map;
import java.util.logging.Level;

public class ModelDefinitions {

    private final Map<String, BedrockGeometryModel> entityModels = new HashMap<>();
    private final Map<String, BedrockGeometryModel> blockModels = new HashMap<>();
    private final Map<String, LegacyModel> legacyModels = new HashMap<>();
    private final Map<String, BlockGeometryDefinition> blockGeometries = new HashMap<>();

    public ModelDefinitions(final ResourcePackStorage resourcePackStorage) {
        final var vanilla = BedrockProtocol.MAPPINGS.getBedrockVanillaResourcePacks();
        for (ResourcePack pack : resourcePackStorage.getPackStackBottomToTop()) {
            final boolean serverPack = vanilla == null || !vanilla.contains(pack);
            for (String modelPath : pack.content().getFilesDeep("models/", ".json")) {
                try {
                    final String json = pack.content().getString(modelPath);
                    if (serverPack) {
                        this.readBlockGeometries(json);
                    }
                    for (BedrockGeometryModel bedrockGeometry : BedrockGeometryParser.parse(json)) {
                        if (modelPath.startsWith("models/entity/")) {
                            this.entityModels.put(bedrockGeometry.getIdentifier(), bedrockGeometry);
                        } else if (serverPack && modelPath.equals("models/mobs.json")) {
                            this.legacyModels.put(bedrockGeometry.getIdentifier(), new LegacyModel(bedrockGeometry, pack));
                        } else if (modelPath.startsWith("models/blocks/")) {
                            this.blockModels.put(bedrockGeometry.getIdentifier(), bedrockGeometry);
                        }
                    }
                } catch (final Throwable e) {
                    ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Failed to parse model definition " + modelPath + " in pack " + pack.key(), e);
                }
            }
        }
    }

    /** Blocks can use a geometry from any folder. Keep its source for the details that the parsed model leaves out. */
    private void readBlockGeometries(final String json) {
        final JsonObject file = GsonUtil.getGson().fromJson(json.trim(), JsonObject.class);
        if (!(file.get("minecraft:geometry") instanceof JsonArray geometries)) {
            return;
        }
        for (final JsonElement element : geometries) {
            final JsonObject single = new JsonObject();
            final JsonArray list = new JsonArray();
            list.add(element);
            single.add("minecraft:geometry", list);
            for (final BedrockGeometryModel model : BedrockGeometryParser.parse(single)) {
                this.blockGeometries.put(model.getIdentifier(), new BlockGeometryDefinition(model, element.getAsJsonObject()));
            }
        }
    }

    public BlockGeometryDefinition getBlockGeometry(final String name) {
        return this.blockGeometries.get(name);
    }

    public LegacyModel getLegacyMobModel(final String identifier) {
        return this.legacyModels.get(identifier);
    }

    public BedrockGeometryModel getBlockModel(final String name) {
        return this.blockModels.get(name);
    }

    public BedrockGeometryModel getEntityModel(final String name) {
        return this.entityModels.get(name);
    }

    public Map<String, BedrockGeometryModel> entityModels() {
        return Collections.unmodifiableMap(this.entityModels);
    }

    public record BlockGeometryDefinition(BedrockGeometryModel model, JsonObject source) {
    }

    public record LegacyModel(BedrockGeometryModel geometry, ResourcePack pack) {
    }

}
