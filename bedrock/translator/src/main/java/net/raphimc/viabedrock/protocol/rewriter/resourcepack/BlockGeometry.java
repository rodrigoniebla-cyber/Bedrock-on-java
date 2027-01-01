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
package net.raphimc.viabedrock.protocol.rewriter.resourcepack;

import com.viaversion.viaversion.libs.gson.JsonArray;
import com.viaversion.viaversion.libs.gson.JsonElement;
import com.viaversion.viaversion.libs.gson.JsonObject;
import org.cube.converter.model.element.Cube;
import org.cube.converter.model.element.Parent;
import org.cube.converter.model.impl.bedrock.BedrockGeometryModel;
import org.cube.converter.util.element.Direction;

import java.util.ArrayList;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.function.Predicate;

/**
 * Converts a Bedrock block model with its bones, rotations and a texture for every face.
 */
final class BlockGeometry {

    private static final float MIN = -16F;
    private static final float MAX = 32F;
    private static final double EPSILON = 1.0E-3;

    private BlockGeometry() {
    }

    /**
     * @param scale     how much the model has to be enlarged around its center when it's shown
     * @param fullCube  whether it fills exactly one block
     */
    record Result(JsonObject model, float scale, boolean fullCube) { }

    /** A rotation (and scale) followed by a translation, in Java model space. */
    record Transform(double[] matrix, double[] offset) {

        static final Transform IDENTITY = new Transform(new double[]{1, 0, 0, 0, 1, 0, 0, 0, 1}, new double[3]);

        /** Rotates around X, then Y, then Z like both games do. */
        static Transform rotation(final double x, final double y, final double z, final double... pivot) {
            if (x == 0 && y == 0 && z == 0) {
                return IDENTITY;
            }
            final double cx = cos(x), sx = sin(x), cy = cos(y), sy = sin(y), cz = cos(z), sz = sin(z);
            return new Transform(new double[]{
                cz * cy, cz * sy * sx - sz * cx, cz * sy * cx + sz * sx,
                sz * cy, sz * sy * sx + cz * cx, sz * sy * cx - cz * sx,
                -sy, cy * sx, cy * cx}, new double[3]).around(pivot);
        }

        static Transform scale(final double x, final double y, final double z, final double... pivot) {
            return new Transform(new double[]{x, 0, 0, 0, y, 0, 0, 0, z}, new double[3]).around(pivot);
        }

        static Transform translation(final double x, final double y, final double z) {
            return new Transform(IDENTITY.matrix, new double[]{x, y, z});
        }

        private static double cos(final double degrees) {
            return degrees % 90 == 0 ? Math.round(Math.cos(Math.toRadians(degrees))) : Math.cos(Math.toRadians(degrees));
        }

        private static double sin(final double degrees) {
            return degrees % 90 == 0 ? Math.round(Math.sin(Math.toRadians(degrees))) : Math.sin(Math.toRadians(degrees));
        }

        private Transform around(final double[] pivot) {
            final double[] moved = this.direction(pivot);
            return new Transform(this.matrix, new double[]{pivot[0] - moved[0], pivot[1] - moved[1], pivot[2] - moved[2]});
        }

        double[] direction(final double[] v) {
            final double[] m = this.matrix;
            return new double[]{m[0] * v[0] + m[1] * v[1] + m[2] * v[2], m[3] * v[0] + m[4] * v[1] + m[5] * v[2], m[6] * v[0] + m[7] * v[1] + m[8] * v[2]};
        }

        double[] point(final double[] v) {
            final double[] d = this.direction(v);
            return new double[]{d[0] + this.offset[0], d[1] + this.offset[1], d[2] + this.offset[2]};
        }

        /** @return the transform that applies the other one first */
        Transform after(final Transform first) {
            if (this == IDENTITY) {
                return first;
            }
            final double[] result = new double[9];
            for (int row = 0; row < 3; row++) {
                for (int column = 0; column < 3; column++) {
                    for (int i = 0; i < 3; i++) {
                        result[row * 3 + column] += this.matrix[row * 3 + i] * first.matrix[i * 3 + column];
                    }
                }
            }
            return new Transform(result, this.point(first.offset));
        }

        /** @return the length of each column, which is how much a box grows along its own axes */
        double[] stretch() {
            final double[] stretch = new double[3];
            for (int column = 0; column < 3; column++) {
                stretch[column] = Math.sqrt(this.matrix[column] * this.matrix[column] + this.matrix[3 + column] * this.matrix[3 + column]
                    + this.matrix[6 + column] * this.matrix[6 + column]);
            }
            return stretch;
        }

        /** @return the angles around X, Y and Z without the scale */
        double[] angles() {
            final double[] stretch = this.stretch();
            final double[] m = this.matrix.clone();
            for (int i = 0; i < 9; i++) {
                m[i] = stretch[i % 3] == 0 ? IDENTITY.matrix[i] : m[i] / stretch[i % 3];
            }
            final double sinY = Math.max(-1, Math.min(1, -m[6]));
            final double x, z;
            if (Math.abs(sinY) > 1 - 1.0E-7) {
                x = Math.atan2(-m[5], m[4]);
                z = 0;
            } else {
                x = Math.atan2(m[7], m[8]);
                z = Math.atan2(m[3], m[0]);
            }
            return new double[]{clean(Math.toDegrees(x)), clean(Math.toDegrees(Math.asin(sinY))), clean(Math.toDegrees(z))};
        }

        private static double clean(final double angle) {
            final double rounded = Math.round(angle * 1000) / 1000D;
            return rounded == 0 ? 0 : rounded;
        }

    }

    private record Box(double[] center, double[] half, double[] angles, JsonObject faces) { }

    /**
     * @param source   the definition that the geometry was parsed from
     * @param visible  whether a bone is shown
     * @param textures the texture for a material instance
     * @param block    the transform of the whole block
     */
    static Result convert(final BedrockGeometryModel geometry, final JsonObject source, final Predicate<String> visible,
                          final Function<String, String> textures, final Transform block) {
        final Map<String, Parent> bones = new HashMap<>();
        for (final Parent bone : geometry.getParents()) {
            bones.putIfAbsent(bone.getName(), bone);
        }
        final float width = geometry.getTextureSize().getX();
        final float height = geometry.getTextureSize().getY();
        final JsonArray sourceBones = source != null && source.has("bones") ? source.getAsJsonArray("bones") : new JsonArray();
        final Map<String, String> slots = new HashMap<>();
        final JsonObject textureSlots = new JsonObject();
        final List<Box> boxes = new ArrayList<>();
        for (int i = 0; i < geometry.getParents().size(); i++) {
            final Parent bone = geometry.getParents().get(i);
            final Transform boneTransform = boneTransform(bone, bones, visible, block);
            if (boneTransform == null) {
                continue;
            }
            final JsonArray sourceCubes = i < sourceBones.size() && sourceBones.get(i).getAsJsonObject().has("cubes")
                ? sourceBones.get(i).getAsJsonObject().getAsJsonArray("cubes") : new JsonArray();
            for (final Map.Entry<Integer, Cube> entry : bone.getCubes().entrySet()) {
                final Cube cube = entry.getValue();
                final JsonObject faces = new JsonObject();
                cube.getUvMap().getUvMap().forEach((face, uv) -> {
                    if (uv == null) {
                        return;
                    }
                    final String texture = textures.apply(instance(sourceCubes, entry.getKey(), face));
                    if (texture == null) {
                        return;
                    }
                    final String slot = slots.computeIfAbsent(texture, key -> "t" + slots.size());
                    textureSlots.addProperty(slot, texture);
                    final JsonObject json = new JsonObject();
                    final JsonArray area = new JsonArray();
                    for (int part = 0; part < 4; part++) {
                        area.add(Math.max(0F, Math.min(16F, uv[part] * 16F / (part % 2 == 0 ? width : height))));
                    }
                    json.add("uv", area);
                    json.addProperty("texture", "#" + slot);
                    final Float rotation = cube.getUvMap().getUvRotation().get(face);
                    if (rotation != null && rotation % 90 == 0) {
                        json.addProperty("rotation", Math.floorMod(rotation.intValue(), 360));
                    }
                    faces.add(face.name().toLowerCase(Locale.ROOT), json);
                });
                if (faces.isEmpty()) {
                    continue;
                }
                final float inflate = cube.getInflate();
                final double[] size = {cube.getSize().getX(), cube.getSize().getY(), cube.getSize().getZ()};
                final double[] center = {8 - cube.getPosition().getX() - size[0] / 2, cube.getPosition().getY() + size[1] / 2,
                    8 + cube.getPosition().getZ() + size[2] / 2};
                final Transform transform = boneTransform.after(rotation(cube.getRotation().getX(), cube.getRotation().getY(), cube.getRotation().getZ(),
                    cube.getPivot().getX(), cube.getPivot().getY(), cube.getPivot().getZ()));
                final double[] stretch = transform.stretch();
                final double[] half = new double[3];
                for (int axis = 0; axis < 3; axis++) {
                    half[axis] = Math.abs(size[axis] / 2 + inflate) * stretch[axis];
                }
                boxes.add(new Box(transform.point(center), half, transform.angles(), faces));
            }
        }
        if (boxes.isEmpty()) {
            return null;
        }

        double reach = 0;
        for (final Box box : boxes) {
            for (int axis = 0; axis < 3; axis++) {
                reach = Math.max(reach, Math.abs(box.center[axis] - 8) + box.half[axis]);
            }
        }
        final double shrink = reach > MAX - 8 ? (MAX - 8) / reach : 1;

        final boolean fullCube = boxes.size() == 1 && shrink == 1 && isFullCube(boxes.get(0));
        final JsonArray elements = new JsonArray();
        for (final Box box : boxes) {
            final double[] from = new double[3];
            final double[] to = new double[3];
            final double[] origin = new double[3];
            for (int axis = 0; axis < 3; axis++) {
                origin[axis] = 8 + (box.center[axis] - 8) * shrink;
                from[axis] = Math.max(MIN, origin[axis] - box.half[axis] * shrink);
                to[axis] = Math.min(MAX, origin[axis] + box.half[axis] * shrink);
            }
            final JsonObject element = new JsonObject();
            element.add("from", array(from));
            element.add("to", array(to));
            if (box.angles[0] != 0 || box.angles[1] != 0 || box.angles[2] != 0) {
                final JsonObject rotation = new JsonObject();
                rotation.add("origin", array(origin));
                rotation.addProperty("x", box.angles[0]);
                rotation.addProperty("y", box.angles[1]);
                rotation.addProperty("z", box.angles[2]);
                element.add("rotation", rotation);
            }
            element.add("faces", box.faces);
            elements.add(element);
        }
        final JsonObject model = new JsonObject();
        // Gives the item in the inventory the usual angle
        model.addProperty("parent", "minecraft:block/block");
        final String particle = textures.apply("down");
        textureSlots.addProperty("particle", particle != null ? particle : textureSlots.entrySet().iterator().next().getValue().getAsString());
        model.add("textures", textureSlots);
        model.add("elements", elements);
        return new Result(model, (float) (1 / shrink), fullCube);
    }

    private static boolean isFullCube(final Box box) {
        if (box.faces.size() != 6) {
            return false;
        }
        for (int axis = 0; axis < 3; axis++) {
            if (Math.abs(box.center[axis] - 8) > EPSILON || Math.abs(box.half[axis] - 8) > EPSILON || box.angles[axis] % 90 != 0) {
                return false;
            }
        }
        return true;
    }

    /** Bedrock stores angles and pivots with the X axis the other way around. */
    private static Transform rotation(final float x, final float y, final float z, final float pivotX, final float pivotY, final float pivotZ) {
        return Transform.rotation(-x, -y, z, 8 - pivotX, pivotY, 8 + pivotZ);
    }

    /** @return the combined transform of a bone and its parents or null if one of them is hidden */
    private static Transform boneTransform(final Parent bone, final Map<String, Parent> bones, final Predicate<String> visible, final Transform block) {
        final Set<String> seen = new HashSet<>();
        Transform transform = Transform.IDENTITY;
        for (Parent next = bone; next != null && seen.add(next.getName()); next = bones.get(next.getParent())) {
            if (!visible.test(next.getName())) {
                return null;
            }
            transform = rotation(next.getRotation().getX(), next.getRotation().getY(), next.getRotation().getZ(),
                next.getPivot().getX(), next.getPivot().getY(), next.getPivot().getZ()).after(transform);
        }
        return block.after(transform);
    }

    private static String instance(final JsonArray cubes, final int index, final Direction face) {
        final String name = face.name().toLowerCase(Locale.ROOT);
        if (index < cubes.size() && cubes.get(index).getAsJsonObject().get("uv") instanceof JsonObject uv && uv.get(name) instanceof JsonObject json) {
            final JsonElement instance = json.get("material_instance");
            if (instance != null && instance.isJsonPrimitive()) {
                return instance.getAsString();
            }
        }
        return name;
    }

    private static JsonArray array(final double[] values) {
        final JsonArray array = new JsonArray();
        for (final double value : values) {
            array.add(Math.round(value * 10000) / 10000D);
        }
        return array;
    }

}
