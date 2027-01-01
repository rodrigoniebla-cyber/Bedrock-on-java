/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package net.raphimc.viabedrock.protocol.rewriter.resourcepack;

import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage.BlockShape;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viaversion.api.minecraft.item.data.ItemModel;
import com.viaversion.viaversion.libs.gson.JsonArray;
import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.resourcepack.definition.ModelDefinitions;
import net.raphimc.viabedrock.api.resourcepack.definition.VanillaTextures;
import net.raphimc.viabedrock.api.model.BedrockBlockState;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.api.resourcepack.ResourcePack;
import net.raphimc.viabedrock.api.resourcepack.content.Content;
import net.raphimc.viabedrock.api.resourcepack.content.InMemoryContent;
import net.raphimc.viabedrock.api.resourcepack.definition.BlockDefinitions.BlockDefinition;
import net.raphimc.viabedrock.api.resourcepack.definition.TextureDefinitions;
import net.raphimc.viabedrock.api.util.MoLangEngine;
import net.raphimc.viabedrock.api.util.StringUtil;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.model.BlockProperties;
import net.raphimc.viabedrock.protocol.rewriter.BlockStateRewriter;
import net.raphimc.viabedrock.protocol.rewriter.ResourcePackRewriter;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage.CustomBlockModel;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import org.cube.converter.converter.enums.RotationType;
import org.cube.converter.util.element.Direction;
import team.unnamed.mocha.parser.ast.Expression;
import team.unnamed.mocha.runtime.Scope;
import team.unnamed.mocha.runtime.value.Function;
import team.unnamed.mocha.runtime.value.MutableObjectBinding;
import team.unnamed.mocha.runtime.value.Value;

import java.awt.image.BufferedImage;
import java.io.IOException;
import java.nio.ByteBuffer;
import java.util.ArrayList;
import java.util.EnumMap;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Consumer;
import java.util.function.Supplier;

import java.util.logging.Level;

public final class CustomBlockResourceRewriter extends ItemModelResourceRewriter {

    private static final int MAX_NETWORK_MODELS = 16_384;
    private static final String FOLDER = "custom_blocks";
    private static final Map<String, Integer> TINTS = Map.of("grass", 0x91BD59, "default_foliage", 0x77AB2F, "birch_foliage", 0x80A755,
        "evergreen_foliage", 0x619961, "dry_foliage", 0xA17448, "water", 0x44AFF5);
    private static final Map<String, String> BEDROCK_FACES = Map.of(
        "down", "down", "up", "up", "north", "north", "south", "south", "west", "west", "east", "east");

    public CustomBlockResourceRewriter() {
        super(FOLDER);
    }

    public static ItemModel getItemModel(final String identifier) {
        return new ItemModel(Key.of("viabedrock", FOLDER + '/' + StringUtil.makeIdentifierValueSafe(identifier)));
    }

    public static ItemModel getNetworkItemModel(final String identifier) {
        return getItemModel("network/" + identifier);
    }

    public static void registerNetworkBlockLighting(final BlockProperties[] definitions, final BlockStateRewriter rewriter) {
        final Set<String> seen = new HashSet<>();
        for (final BlockProperties definition : definitions) {
            final String identifier = definition.name().toLowerCase(Locale.ROOT);
            if (!seen.add(identifier) || identifier.startsWith("minecraft:")) {
                continue;
            }
            final var states = rewriter.validBlockStates(identifier);
            if (states == null) {
                continue;
            }

            final CompoundTag base = definition.properties().getCompoundTag("components");
            final var permutationTags = definition.properties().getListTag("permutations", CompoundTag.class);
            if (!hasLighting(base) && (permutationTags == null
                || permutationTags.getValue().stream().noneMatch(tag -> hasLighting(tag.getCompoundTag("components"))))) {
                continue;
            }

            final List<Permutation> permutations = permutations(definition.properties());
            for (final int stateId : states) {
                final CompoundTag components = effectiveComponents(base, permutations, rewriter.blockState(stateId));
                final int emission = lightComponent(components, "minecraft:light_emission", "emission");
                final int opacity = lightComponent(components, "minecraft:light_dampening", "lightLevel");
                if (emission >= 0 || opacity >= 0) {
                    rewriter.setLightOverride(stateId, emission, opacity);
                }
            }
        }
    }

    private static boolean hasLighting(final CompoundTag components) {
        return components != null && (components.contains("minecraft:light_emission") || components.contains("minecraft:light_dampening"));
    }

    private static int lightComponent(final CompoundTag components, final String name, final String valueName) {
        final var component = components.get(name);
        final var number = component instanceof CompoundTag compound ? compound.get(valueName) : component;
        if (number instanceof NumberTag tag && tag.asInt() >= 0 && tag.asInt() <= 15) {
            return tag.asInt();
        }
        return -1;
    }

    public static void bakeTerrain(final ResourcePackStorage packs, final Content output) {
        // The standalone converter can run without loaded Java mappings.
        if (BedrockProtocol.MAPPINGS.getJavaBlockStates() == null) {
            return;
        }
        final var terrain = new ChunkBlockModels(BedrockProtocol.MAPPINGS.getJavaBlockStates(),
                BedrockProtocol.MAPPINGS.getBedrockToJavaBlockStates().values());
        for (final String id : packs.getBlocks().blocks().keySet().stream().sorted().toList()) {
            if (!packs.getConverterData().containsKey("cb_" + id + "_world")) {
                continue;
            }
            final String path = "assets/viabedrock/models/" + FOLDER + "/" + StringUtil.makeIdentifierValueSafe(id) + "/world.json";
            final JsonObject cube = output.getJson(path);
            if (cube != null) {
                final int state = terrain.add(output, cube, 0);
                if (state >= 0) {
                    packs.getConverterData().put("cb_terrain_" + id, state);
                }
            }
        }
        final int baked = terrain.write(output);
        if (baked > 0) {
            packs.getConverterData().put("terrain_palette", terrain);
            ViaBedrock.getPlatform().getLogger().info("Baked " + baked + " resource pack block models into terrain");
        }
    }

    public static Content convertNetworkBlocks(final ResourcePackStorage packs, final BlockProperties[] definitions,
                                               final BlockStateRewriter rewriter) {
        final var converter = new CustomBlockResourceRewriter();
        final Content merged = new InMemoryContent();
        // Both packs share the same state space. Keep the base palette in the overlay.
        final ChunkBlockModels terrain = new ChunkBlockModels(BedrockProtocol.MAPPINGS.getJavaBlockStates(),
                BedrockProtocol.MAPPINGS.getBedrockToJavaBlockStates().values());
        if (packs.getConverterData().get("terrain_palette") instanceof ChunkBlockModels basePalette) {
            terrain.include(basePalette);
        }
        final Set<String> seen = new HashSet<>();
        int models = 0;
        for (final BlockProperties definition : definitions) {
            final String identifier = definition.name().toLowerCase(Locale.ROOT);
            if (identifier.startsWith("minecraft:") || !seen.add(identifier)) {
                continue;
            }
            final var states = rewriter.validBlockStates(identifier);
            if (states == null) {
                continue;
            }
            final CompoundTag base = definition.properties().getCompoundTag("components");
            final List<Permutation> permutations = permutations(definition.properties());
            if (base == null && permutations.isEmpty()) {
                continue;
            }

            final ItemModelContent output = converter.new ItemModelContent("network/" + identifier);
            final Map<CompoundTag, CustomBlockModel> variants = new HashMap<>();
            final Map<String, List<Expression>> expressions = new HashMap<>();
            for (final int stateId : states) {
                final CompoundTag components = effectiveComponents(base, permutations, rewriter.blockState(stateId));
                final CompoundTag renderComponents = renderComponents(components, rewriter.blockState(stateId), expressions);
                CustomBlockModel model = variants.get(renderComponents);
                if (model == null && !variants.containsKey(renderComponents)) {
                    if (models >= MAX_NETWORK_MODELS) {
                        break;
                    }
                    try {
                        model = converter.addNetworkModel(packs, output, terrain, identifier, renderComponents, "state_" + variants.size());
                    } catch (final RuntimeException e) {
                        // A malformed optional model falls back to the first resource pack.
                        ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Could not convert the model of block " + identifier, e);
                    }
                    variants.put(renderComponents, model);
                    if (model != null) {
                        models++;
                    }
                }
                if (model != null) {
                    packs.addCustomBlockModel(stateId, model);
                }
            }
            if (variants.values().stream().anyMatch(java.util.Objects::nonNull)) {
                output.generateItemDefinition();
                merged.putAll(output);
            }
            if (models >= MAX_NETWORK_MODELS) {
                break;
            }
        }
        if (models == 0) {
            return null;
        }
        final int baked = terrain.write(merged);
        merged.putJson("pack.mcmeta", ResourcePackRewriter.createPackManifest());
        ViaBedrock.getPlatform().getLogger().info("Converted " + models + " Bedrock block geometry and material variants, " + baked + " terrain models");
        return merged;
    }

    private static CompoundTag renderComponents(final CompoundTag components, final BlockState state, final Map<String, List<Expression>> expressions) {
        final CompoundTag render = new CompoundTag();
        for (final String key : List.of("minecraft:geometry", "minecraft:material_instances", "minecraft:transformation", "minecraft:collision_box", "minecraft:selection_box")) {
            final var component = components.get(key);
            if (component != null) {
                render.put(key, component);
            }
        }
        if (render.get("minecraft:geometry") instanceof CompoundTag geometry && geometry.get("bone_visibility") instanceof CompoundTag visibility
            && !visibility.isEmpty()) {
            final CompoundTag resolved = new CompoundTag();
            Scope scope = null;
            for (final var bone : visibility.entrySet()) {
                boolean visible = true;
                if (bone.getValue() instanceof NumberTag number) {
                    visible = number.asInt() != 0;
                } else if (bone.getValue() instanceof StringTag condition) {
                    scope = scope == null ? scope(state) : scope;
                    final List<Expression> expression = expressions.computeIfAbsent(condition.getValue(), CustomBlockResourceRewriter::parse);
                    try {
                        visible = expression.isEmpty() || MoLangEngine.eval(scope, expression).getAsBoolean();
                    } catch (final RuntimeException ignored) {
                        // Show parts with a condition that can't be checked
                    }
                }
                resolved.putByte(bone.getKey(), (byte) (visible ? 1 : 0));
            }
            final CompoundTag copy = geometry.copy();
            copy.put("bone_visibility", resolved);
            render.put("minecraft:geometry", copy);
        }
        return render;
    }

    private static List<Expression> parse(final String condition) {
        try {
            return condition.isEmpty() || condition.length() > 4096 ? List.of() : MoLangEngine.parse(condition);
        } catch (final IOException | RuntimeException e) {
            return List.of();
        }
    }

    private static List<Permutation> permutations(final CompoundTag properties) {
        final var list = properties.getListTag("permutations", CompoundTag.class);
        if (list == null) {
            return List.of();
        }
        final List<Permutation> permutations = new ArrayList<>();
        for (final CompoundTag entry : list) {
            final String condition = entry.getString("condition", "");
            final CompoundTag components = entry.getCompoundTag("components");
            if (condition.isEmpty() || condition.length() > 4096 || components == null) {
                continue;
            }
            try {
                permutations.add(new Permutation(MoLangEngine.parse(condition), components));
            } catch (final IOException | RuntimeException ignored) {
                // Optional expressions using unsupported syntax leave the base model available.
            }
        }
        return permutations;
    }

    private static CompoundTag effectiveComponents(final CompoundTag base, final List<Permutation> permutations, final BlockState state) {
        if (permutations.isEmpty() && base != null) {
            return base;
        }
        final CompoundTag result = new CompoundTag();
        if (base != null) {
            base.entrySet().forEach(entry -> result.put(entry.getKey(), entry.getValue()));
        }
        if (permutations.isEmpty()) {
            return result;
        }
        final Scope scope = scope(state);
        for (final Permutation permutation : permutations) {
            try {
                if (MoLangEngine.eval(scope, permutation.condition()).getAsBoolean()) {
                    permutation.components().entrySet().forEach(entry -> result.put(entry.getKey(), entry.getValue()));
                }
            } catch (final RuntimeException ignored) {
                // Unsupported queries must not interrupt connection setup.
            }
        }
        return result;
    }

    @SuppressWarnings("UnstableApiUsage")
    private static Scope scope(final BlockState state) {
        final Scope scope = Scope.create();
        final MutableObjectBinding queries = new MutableObjectBinding();
        final Function<Void> blockState = (context, arguments) -> {
            if (arguments.length() != 1) {
                return Value.nil();
            }
            final String property = arguments.next().eval().getAsString();
            if (state instanceof BedrockBlockState bedrockState) {
                final var states = bedrockState.blockStateTag().getCompoundTag("states");
                final var value = states != null ? states.get(property) : null;
                if (value instanceof NumberTag number) {
                    return Value.of(number.asDouble());
                }
                if (value instanceof StringTag string) {
                    return Value.of(string.getValue());
                }
            }
            final String value = state.properties().get(property);
            if (value == null) {
                return Value.nil();
            }
            if (value.equals("true") || value.equals("false")) {
                return Value.of(Boolean.parseBoolean(value));
            }
            try {
                return Value.of(Integer.parseInt(value));
            } catch (final NumberFormatException ignored) {
                return Value.of(value);
            }
        };
        queries.set("block_state", blockState);
        queries.set("block_property", blockState);
        queries.block();
        scope.set("q", queries);
        scope.set("query", queries);
        return scope;
    }

    private CustomBlockModel addNetworkModel(final ResourcePackStorage packs, final ItemModelContent output,
                                           final ChunkBlockModels terrain, final String id, final CompoundTag components, final String variant) {
        final CompoundTag instances = components.getCompoundTag("minecraft:material_instances");
        final CompoundTag materials = instances != null ? instances.getCompoundTag("materials") : null;
        if (materials == null) {
            return null;
        }
        final CompoundTag mappings = instances.getCompoundTag("mappings");
        final Map<String, String> textures = new HashMap<>();
        final java.util.function.Function<String, String> texture = instance -> {
            if (!textures.containsKey(instance)) {
                final CompoundTag material = material(materials, mappings, instance);
                textures.put(instance, material == null ? null
                    : this.putTexture(packs, output, material.getString("texture", ""), material.getString("tint_method", "none")));
            }
            return textures.get(instance);
        };

        final CompoundTag geometry = components.getCompoundTag("minecraft:geometry");
        final String geometryId = geometry != null ? geometry.getString("identifier", "") : "minecraft:geometry.full_block";
        final BlockGeometry.Transform transform = transform(components.getCompoundTag("minecraft:transformation"));
        JsonObject json;
        float scale = 1F;
        boolean fullCube = false;
        int rotationY = 0;
        if (geometryId.startsWith("minecraft:geometry.full_block") || geometryId.equals("geometry.full_block")) {
            final Map<Direction, String> sides = new EnumMap<>(Direction.class);
            for (final Direction side : Direction.values()) {
                final String path = texture.apply(side.name().toLowerCase(Locale.ROOT));
                if (path != null) {
                    sides.put(side, path);
                }
            }
            if (sides.isEmpty()) {
                return null;
            }
            final String fallback = sides.values().iterator().next();
            for (final Direction side : Direction.values()) {
                sides.putIfAbsent(side, fallback);
            }
            json = cubeModel(sides);
            fullCube = true;
            final double[] angles = transform.angles();
            if (angles[0] == 0 && angles[2] == 0 && angles[1] % 90 == 0) {
                rotationY = Math.floorMod((int) -angles[1], 360);
            } else {
                json = rotatedCube(json, angles);
            }
        } else if (geometryId.equals("minecraft:geometry.cross")) {
            final String path = texture.apply("north");
            if (path == null) {
                return null;
            }
            final JsonObject cross = new JsonObject();
            cross.addProperty("cross", path);
            cross.addProperty("particle", path);
            json = new JsonObject();
            json.addProperty("parent", "minecraft:block/cross");
            json.add("textures", cross);
        } else {
            final ModelDefinitions.BlockGeometryDefinition definition = packs.getModels().getBlockGeometry(geometryId);
            if (definition == null) {
                return null;
            }
            final CompoundTag visibility = geometry.getCompoundTag("bone_visibility");
            final BlockGeometry.Result converted = BlockGeometry.convert(definition.model(), definition.source(),
                bone -> visibility == null || visibility.getByte(bone, (byte) 1) != 0, texture, transform);
            if (converted == null) {
                return null;
            }
            json = converted.model();
            scale = converted.scale();
            fullCube = converted.fullCube();
        }
        output.putModel(variant, json);

        final String carrier = carrier(components);
        if (fullCube && carrier.equals("minecraft:barrier[waterlogged=false]")) {
            final int state = terrain.add(output, json, rotationY, seeThrough(materials));
            if (state >= 0) {
                return new CustomBlockModel(id, variant, scale, state, rotationY, false, true, shape(components));
            }
        }
        final int carrierId = BedrockProtocol.MAPPINGS.getJavaBlockStates().getOrDefault(BlockState.fromString(carrier), 0);
        return new CustomBlockModel(id, variant, scale, carrierId, rotationY, carrier.startsWith("minecraft:petrified_oak_slab["), false, shape(components));
    }

    private static CompoundTag material(final CompoundTag materials, final CompoundTag mappings, final String instance) {
        CompoundTag material = materials.getCompoundTag(instance);
        if (material == null && mappings != null) {
            final var mapping = mappings.get(instance);
            final String name = mapping instanceof CompoundTag compound ? compound.getString("value", "") : mapping instanceof StringTag string ? string.getValue() : "";
            material = materials.getCompoundTag(name);
        }
        return material != null ? material : materials.getCompoundTag("*");
    }

    private static boolean seeThrough(final CompoundTag materials) {
        for (final var material : materials.values()) {
            if (material instanceof CompoundTag compound && !compound.getString("render_method", "opaque").equals("opaque")) {
                return true;
            }
        }
        return false;
    }

    private static JsonObject cubeModel(final Map<Direction, String> textures) {
        final JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/cube");
        final JsonObject faces = new JsonObject();
        textures.forEach((face, texture) -> faces.addProperty(face.name().toLowerCase(Locale.ROOT), texture));
        faces.addProperty("particle", textures.get(Direction.NORTH));
        model.add("textures", faces);
        return model;
    }

    /** Logs and other blocks that lie on their side. */
    private static JsonObject rotatedCube(final JsonObject cube, final double[] angles) {
        final JsonArray from = new JsonArray();
        final JsonArray to = new JsonArray();
        final JsonArray origin = new JsonArray();
        for (int axis = 0; axis < 3; axis++) {
            from.add(0);
            to.add(16);
            origin.add(8);
        }
        final JsonObject rotation = new JsonObject();
        rotation.add("origin", origin);
        rotation.addProperty("x", angles[0]);
        rotation.addProperty("y", angles[1]);
        rotation.addProperty("z", angles[2]);
        final JsonObject faces = new JsonObject();
        for (final Direction side : Direction.values()) {
            final String name = side.name().toLowerCase(Locale.ROOT);
            final JsonObject face = new JsonObject();
            face.addProperty("texture", "#" + name);
            faces.add(name, face);
        }
        final JsonObject element = new JsonObject();
        element.add("from", from);
        element.add("to", to);
        element.add("rotation", rotation);
        element.add("faces", faces);
        final JsonArray elements = new JsonArray();
        elements.add(element);
        final JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/block");
        model.add("textures", cube.get("textures"));
        model.add("elements", elements);
        return model;
    }

    /** The server sends quarter turns, and sizes and distances in blocks. */
    static BlockGeometry.Transform transform(final CompoundTag tag) {
        if (tag == null) {
            return BlockGeometry.Transform.IDENTITY;
        }
        if (tag.getCompoundTag("rotation") != null) {
            final CompoundTag rotation = tag.getCompoundTag("rotation");
            return BlockGeometry.Transform.rotation(rotation.getFloat("x"), rotation.getFloat("y"), rotation.getFloat("z"), 8, 8, 8);
        }
        final var rotation = BlockGeometry.Transform.rotation(number(tag, "RX", 0) * 90, number(tag, "RY", 0) * 90, number(tag, "RZ", 0) * 90,
            8 + number(tag, "RXP", 0) * 16, 8 + number(tag, "RYP", 0) * 16, 8 + number(tag, "RZP", 0) * 16);
        final double x = number(tag, "SX", 1), y = number(tag, "SY", 1), z = number(tag, "SZ", 1);
        final var scaled = x == 1 && y == 1 && z == 1 ? rotation : rotation.after(BlockGeometry.Transform.scale(x, y, z,
            8 + number(tag, "SXP", 0) * 16, 8 + number(tag, "SYP", 0) * 16, 8 + number(tag, "SZP", 0) * 16));
        final double moveX = number(tag, "TX", 0), moveY = number(tag, "TY", 0), moveZ = number(tag, "TZ", 0);
        return moveX == 0 && moveY == 0 && moveZ == 0 ? scaled
            : BlockGeometry.Transform.translation(moveX * 16, moveY * 16, moveZ * 16).after(scaled);
    }

    private static double number(final CompoundTag tag, final String name, final double fallback) {
        return tag.get(name) instanceof NumberTag number ? number.asDouble() : fallback;
    }

    /** @return the boxes of the block or null if it's a full cube */
    static BlockShape shape(final CompoundTag components) {
        final List<Double> full = List.of(0D, 0D, 0D, 1D, 1D, 1D);
        List<List<Double>> collision = List.of(full);
        final CompoundTag box = components.getCompoundTag("minecraft:collision_box");
        if (box != null) {
            final var boxes = box.getListTag("boxes", CompoundTag.class);
            if (number(box, "enabled", 1) == 0) {
                collision = List.of();
            } else if (boxes != null && !boxes.isEmpty()) {
                collision = boxes.stream().map(tag -> List.of(number(tag, "minX", 0) / 16, number(tag, "minY", 0) / 16, number(tag, "minZ", 0) / 16,
                    number(tag, "maxX", 16) / 16, number(tag, "maxY", 16) / 16, number(tag, "maxZ", 16) / 16)).filter(CustomBlockResourceRewriter::isBox).toList();
            }
        }
        List<Double> outline = full;
        final CompoundTag selection = components.getCompoundTag("minecraft:selection_box");
        if (selection != null && number(selection, "enabled", 1) != 0
            && selection.get("origin") instanceof ListTag<?> origin && selection.get("size") instanceof ListTag<?> size && origin.size() == 3 && size.size() == 3) {
            final double[] from = new double[3];
            final double[] length = new double[3];
            for (int axis = 0; axis < 3; axis++) {
                from[axis] = origin.get(axis) instanceof NumberTag number ? number.asDouble() : 0;
                length[axis] = size.get(axis) instanceof NumberTag number ? number.asDouble() : 16;
            }
            // Like in models the X axis goes the other way
            final List<Double> area = List.of((8 - from[0] - length[0]) / 16, from[1] / 16, (8 + from[2]) / 16,
                (8 - from[0]) / 16, (from[1] + length[1]) / 16, (8 + from[2] + length[2]) / 16);
            outline = isBox(area) ? area : full;
        }
        return collision.equals(List.of(full)) && outline.equals(full) ? null : new BlockShape(collision, outline);
    }

    private static boolean isBox(final List<Double> box) {
        return box.get(0) < box.get(3) && box.get(1) < box.get(4) && box.get(2) < box.get(5);
    }

    private static String carrier(final CompoundTag components) {
        final CompoundTag collision = components.getCompoundTag("minecraft:collision_box");
        String carrier = "minecraft:barrier[waterlogged=false]";
        if (collision != null) {
            if (collision.get("enabled") instanceof NumberTag enabled && enabled.asInt() == 0) {
                return "minecraft:structure_void";
            }
            final var boxes = collision.getListTag("boxes", CompoundTag.class);
            if (boxes != null && boxes.size() == 1) {
                final CompoundTag box = boxes.get(0);
                if (box.getFloat("minX") == 0 && box.getFloat("minZ") == 0 && box.getFloat("maxX") == 16 && box.getFloat("maxZ") == 16) {
                    if (box.getFloat("minY") == 0 && box.getFloat("maxY") == 8) {
                        carrier = "minecraft:petrified_oak_slab[type=bottom,waterlogged=false]";
                    } else if (box.getFloat("minY") == 8 && box.getFloat("maxY") == 16) {
                        carrier = "minecraft:petrified_oak_slab[type=top,waterlogged=false]";
                    }
                }
            }
        }
        return carrier;
    }

    public static boolean hasModel(final ResourcePackStorage storage, final String identifier, final String variant) {
        return storage.isLoadedOnJavaClient() && storage.getConverterData().containsKey("cb_" + identifier + '_' + variant);
    }

    @Override
    public void submitTasks(final ResourcePackStorage storage, final Consumer<Supplier<Content>> submitter) {
        for (final BlockDefinition block : storage.getBlocks().blocks().values()) {
            if (!block.identifier().startsWith("minecraft:") && !block.textures().isEmpty()) {
                submitter.accept(() -> this.convert(storage, block));
            }
        }
    }

    private Content convert(final ResourcePackStorage storage, final BlockDefinition block) {
        final ItemModelContent output = new ItemModelContent(block.identifier());
        final boolean world = this.addModel(storage, output, block, "world", block.textures());
        final boolean carried = this.addModel(storage, output, block, "carried",
            block.carriedTextures().isEmpty() ? block.textures() : block.carriedTextures());
        if (world || carried) {
            output.generateItemDefinition();
        }
        return output;
    }

    private boolean addModel(final ResourcePackStorage storage, final ItemModelContent output, final BlockDefinition block,
                             final String variant, final Map<String, String> aliases) {
        final JsonObject textures = new JsonObject();
        for (final String face : BEDROCK_FACES.keySet()) {
            final String alias = aliases.getOrDefault(face, aliases.getOrDefault(
                face.equals("down") || face.equals("up") ? "*" : "side", aliases.get("*")));
            final String texture = this.putTexture(storage, output, alias, "none");
            if (texture == null) {
                return false;
            }
            textures.addProperty(face, texture);
        }
        final JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:block/cube");
        textures.addProperty("particle", textures.get("north").getAsString());
        model.add("textures", textures);
        output.putModel(variant, model);
        storage.getConverterData().put("cb_" + block.identifier() + '_' + variant, true);
        return true;
    }

    private String putTexture(final ResourcePackStorage storage, final ItemModelContent output, final String alias, final String tintMethod) {
        if (alias == null || alias.isEmpty()) {
            return null;
        }
        final Integer tint = TINTS.get(tintMethod);
        final var entries = storage.getTextures().terrainTextures().get(alias);
        final String path = entries != null && !entries.isEmpty() ? entries.get(0).texturePath() : VanillaTextures.terrainPath(alias);
        if (path == null) {
            return null;
        }
        final String suffix = tint == null ? "" : "/" + tintMethod;
        for (final ResourcePack pack : storage.getPackStackTopToBottom()) {
            final Content.LazyImage image = pack.content().getShortnameImage(path);
            if (image == null) {
                continue;
            }
            final byte[] png = image.getPngBytes();
            final JsonObject metadata = animation(storage.getTextures(), alias, path, png);
            final String javaPath = this.getJavaTexturePath(path + (metadata == null ? "" : "/" + alias) + suffix);
            final String file = "assets/viabedrock/textures/" + javaPath + ".png";
            if (!output.contains(file)) {
                final JsonArray frames = metadata == null ? null : metadata.getAsJsonObject("animation").getAsJsonArray("frames");
                if (frames != null && frames.size() == 1) {
                    // Java treats one-frame animations as static and uploads the entire PNG
                    // into a single frame slot. A strip here fails the whole atlas reload.
                    final var strip = image.getImage();
                    final int size = strip.getWidth();
                    output.putPngImage(file, strip.getSubimage(0, frames.get(0).getAsInt() * size, size, size));
                    tint(output, file, tint);
                } else {
                    output.put(file, png);
                    tint(output, file, tint);
                    if (metadata != null) {
                        output.putJson(file + ".mcmeta", metadata);
                    }
                }
            }
            return "viabedrock:" + javaPath;
        }

        // A picture of the base game that the pack only refers to
        final String vanilla = VanillaTextures.javaTexture(path);
        final byte[] png = vanilla == null ? null : VanillaTextures.png(vanilla);
        if (png == null) {
            return null;
        }
        final String javaPath = this.getJavaTexturePath("textures/vanilla/" + vanilla + suffix);
        final String file = "assets/viabedrock/textures/" + javaPath + ".png";
        if (!output.contains(file)) {
            output.put(file, png);
            tint(output, file, tint);
            final byte[] animation = VanillaTextures.animation(vanilla);
            if (animation != null) {
                output.put(file + ".mcmeta", animation);
            }
        }
        return "viabedrock:" + javaPath;
    }

    /** Java can't color the blocks that stand in for custom ones, so the picture gets the color of plains. */
    private static void tint(final Content output, final String file, final Integer tint) {
        if (tint == null) {
            return;
        }
        final BufferedImage source = output.getImage(file).getImage();
        final BufferedImage image = new BufferedImage(source.getWidth(), source.getHeight(), BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < image.getHeight(); y++) {
            for (int x = 0; x < image.getWidth(); x++) {
                final int pixel = source.getRGB(x, y);
                int result = pixel & 0xFF000000;
                for (int shift = 0; shift <= 16; shift += 8) {
                    result |= (pixel >> shift & 0xFF) * (tint >> shift & 0xFF) / 255 << shift;
                }
                image.setRGB(x, y, result);
            }
        }
        output.putPngImage(file, image);
    }

    private static JsonObject animation(final TextureDefinitions textures, final String alias, final String path, final byte[] png) {
        final var flipbook = textures.flipbook(alias);
        // A static texture can share the strip layout of its animated variant.
        final boolean firstFrame = flipbook == null && textures.isAnimatedTexture(path + "_animated");
        if (!firstFrame && (flipbook == null || !path.equals(flipbook.texture()))) {
            return null;
        }

        // Read IHDR without inflating an image for every face of every permutation.
        if (png.length < 24) {
            return null;
        }
        final ByteBuffer header = ByteBuffer.wrap(png);
        final int width = header.getInt(16);
        final int height = header.getInt(20);
        if (width <= 0 || height <= width || height % width != 0) {
            return null;
        }
        final JsonObject animation = new JsonObject();
        if (!firstFrame) {
            animation.addProperty("frametime", flipbook.ticks());
            animation.addProperty("interpolate", flipbook.blend());
        }
        final List<Integer> frames = firstFrame ? List.of(0) : flipbook.frames();
        if (!frames.isEmpty()) {
            final JsonArray indices = new JsonArray();
            for (final int frame : frames) {
                if (frame < 0 || frame >= height / width) {
                    return null;
                }
                indices.add(frame);
            }
            animation.add("frames", indices);
        }
        final JsonObject metadata = new JsonObject();
        metadata.add("animation", animation);
        return metadata;
    }

    private record Permutation(List<Expression> condition, CompoundTag components) { }

}
