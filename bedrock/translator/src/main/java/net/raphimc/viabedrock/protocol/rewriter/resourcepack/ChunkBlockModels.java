/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.rewriter.resourcepack;

import com.viaversion.viaversion.libs.gson.JsonObject;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.api.resourcepack.content.Content;

import java.util.*;
import java.util.function.Predicate;

/**
 * Bakes full cubes into the terrain mesh. Bedrock note blocks use only the default Java state and Bedrock leaves only the largest distance.
 * Cubes with see-through pixels take the place of leaves, since Java skips the faces behind a note block.
 */
final class ChunkBlockModels {

    private static final List<String> LEAVES = List.of("oak", "spruce", "birch", "jungle", "acacia", "dark_oak", "mangrove");

    private final Pool opaque;
    private final Pool transparent;

    ChunkBlockModels(final Map<BlockState, Integer> states, final Collection<BlockState> mapped) {
        final Set<BlockState> reserved = new HashSet<>(mapped);
        this.opaque = new Pool(states, state -> state.namespacedIdentifier().equals("minecraft:note_block"),
            state -> !reserved.contains(state) && !("harp".equals(state.properties().get("instrument")) && "0".equals(state.properties().get("note"))));
        this.transparent = new Pool(states, state -> LEAVES.stream().anyMatch(wood -> state.namespacedIdentifier().equals("minecraft:" + wood + "_leaves")),
            state -> !reserved.contains(state) && !"7".equals(state.properties().get("distance")) && "false".equals(state.properties().get("waterlogged")));
    }

    void include(final ChunkBlockModels base) {
        this.opaque.include(base.opaque);
        this.transparent.include(base.transparent);
    }

    int add(final Content output, final JsonObject cube, final int rotation) {
        if (!cube.has("parent") || !"minecraft:block/cube".equals(cube.get("parent").getAsString())) {
            return -1;
        }
        return this.add(output, cube, rotation, false);
    }

    /** @param cube a model that fills the whole block */
    int add(final Content output, final JsonObject cube, final int rotation, final boolean seeThrough) {
        return rotation % 90 != 0 ? -1 : (seeThrough ? this.transparent : this.opaque).add(output, cube, Math.floorMod(rotation, 360));
    }

    int write(final Content output) {
        return this.opaque.write(output) + this.transparent.write(output);
    }

    private static String key(final BlockState state) {
        return String.join(",", new TreeMap<>(state.properties()).entrySet().stream().map(Object::toString).toList());
    }

    private static JsonObject model(final String path, final int rotation) {
        final JsonObject model = new JsonObject();
        model.addProperty("model", path);
        if (rotation != 0) {
            model.addProperty("y", rotation);
        }
        return model;
    }

    private static final class Pool {

        private final Iterator<Map.Entry<BlockState, Integer>> available;
        private final Map<Variant, Integer> assigned = new HashMap<>();
        private final Map<String, JsonObject> variants = new HashMap<>();
        private final Set<String> changed = new HashSet<>();

        private Pool(final Map<BlockState, Integer> states, final Predicate<BlockState> blocks, final Predicate<BlockState> free) {
            final var slots = states.entrySet().stream().filter(entry -> blocks.test(entry.getKey())).sorted(Map.Entry.comparingByValue()).toList();
            for (final var slot : slots) {
                final String block = slot.getKey().namespacedIdentifier().substring("minecraft:".length());
                this.variants.computeIfAbsent(block, name -> new JsonObject()).add(key(slot.getKey()), model("minecraft:block/" + block, 0));
            }
            this.available = slots.stream().filter(slot -> free.test(slot.getKey())).iterator();
        }

        private void include(final Pool base) {
            for (int i = 0; i < base.assigned.size(); i++) {
                this.available.next();
            }
            this.assigned.putAll(base.assigned);
            this.changed.addAll(base.changed);
            base.variants.forEach((block, states) -> states.entrySet().forEach(entry -> this.variants.get(block).add(entry.getKey(), entry.getValue())));
        }

        private int add(final Content output, final JsonObject cube, final int rotation) {
            final JsonObject textures = cube.getAsJsonObject("textures");
            final Variant variant = new Variant(cube, rotation);
            final Integer existing = this.assigned.get(variant);
            if (existing != null) {
                return existing;
            }
            if (!this.available.hasNext()) {
                return -1;
            }
            // Java stitches the block and item atlases separately. Keep inventory models on the item atlas.
            final JsonObject terrain = cube.deepCopy();
            for (final var face : textures.entrySet()) {
                final String texture = face.getValue().getAsString();
                if (!texture.startsWith("viabedrock:item/")) {
                    return -1;
                }
                final String path = texture.substring("viabedrock:item/".length());
                final byte[] image = output.get("assets/viabedrock/textures/item/" + path + ".png");
                if (image == null) {
                    return -1;
                }
                final String blockPath = "assets/viabedrock/textures/block/" + path + ".png";
                output.put(blockPath, image);
                final byte[] metadata = output.get("assets/viabedrock/textures/item/" + path + ".png.mcmeta");
                if (metadata != null) {
                    output.put(blockPath + ".mcmeta", metadata);
                }
                terrain.getAsJsonObject("textures").addProperty(face.getKey(), "viabedrock:block/" + path);
            }
            final var slot = this.available.next();
            final String path = "block/bedrock_cube_" + slot.getValue();
            output.putJson("assets/viabedrock/models/" + path + ".json", terrain);
            final String block = slot.getKey().namespacedIdentifier().substring("minecraft:".length());
            this.variants.get(block).add(key(slot.getKey()), model("viabedrock:" + path, variant.rotation()));
            this.changed.add(block);
            this.assigned.put(variant, slot.getValue());
            return slot.getValue();
        }

        private int write(final Content output) {
            for (final String block : this.changed) {
                final JsonObject definition = new JsonObject();
                definition.add("variants", this.variants.get(block));
                output.putJson("assets/minecraft/blockstates/" + block + ".json", definition);
            }
            return this.assigned.size();
        }

    }

    private record Variant(JsonObject model, int rotation) { }

}
