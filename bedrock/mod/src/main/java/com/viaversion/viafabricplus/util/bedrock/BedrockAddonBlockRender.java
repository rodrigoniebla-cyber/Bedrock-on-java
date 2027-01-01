/*
 * This file is part of ViaFabricPlusPeaks.
 * SPDX-License-Identifier: GPL-3.0-or-later
 */
package com.viaversion.viafabricplus.util.bedrock;

import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import io.netty.util.AttributeKey;
import java.util.Collections;
import java.util.Map;
import java.util.Set;
import java.util.WeakHashMap;
import net.minecraft.core.BlockPos;
import net.minecraft.world.level.BlockGetter;
import net.minecraft.world.level.EmptyBlockGetter;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.NoteBlock;
import net.minecraft.world.level.block.RenderShape;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.shapes.Shapes;
import net.minecraft.world.phys.shapes.VoxelShape;

public final class BedrockAddonBlockRender {

    private static final AttributeKey<Set<Long>> SLAB_CARRIERS = AttributeKey.valueOf("viafabricplus:bedrock_addon_slab_carriers");

    private static final AttributeKey<Map<Long, double[]>> BLOCK_SHAPES = AttributeKey.valueOf("viafabricplus:bedrock_addon_block_shapes");
    private static final Map<double[], VoxelShape> COLLISIONS = Collections.synchronizedMap(new WeakHashMap<>());
    private static final Map<double[], VoxelShape> OUTLINES = Collections.synchronizedMap(new WeakHashMap<>());

    // ChunkBlockModels reserves harp/0 (both powered states) for actual Bedrock note blocks.
    public static boolean isTerrainCarrier(final BlockState state) {
        return state.is(Blocks.NOTE_BLOCK) && (state.getValue(NoteBlock.NOTE) != 0
            || state.getValue(NoteBlock.INSTRUMENT) != NoteBlock.DEFAULT_INSTRUMENT);
    }

    public static RenderShape renderShape(final BlockState state, final BlockPos position, final RenderShape original) {
        if (state.is(Blocks.PETRIFIED_OAK_SLAB)) {
            final var user = ProtocolTranslator.getPlayNetworkUserConnection();
            final var carriers = user == null ? null : user.getChannel().attr(SLAB_CARRIERS).get();
            if (carriers != null && carriers.contains(position.asLong())) return RenderShape.INVISIBLE;
        }
        return original;
    }

    private static boolean hasShape(final BlockState state) {
        return state.is(Blocks.BARRIER) || state.is(Blocks.STRUCTURE_VOID);
    }

    private static Map<Long, double[]> shapes() {
        final var user = ProtocolTranslator.getPlayNetworkUserConnection();
        return user == null ? null : user.getChannel().attr(BLOCK_SHAPES).get();
    }

    /** @return the shape of a custom block or null if the state isn't one or is a full cube */
    public static VoxelShape shape(final BlockState state, final BlockGetter level, final BlockPos position, final boolean collision) {
        // Java registers its blocks with an empty level
        if (level == EmptyBlockGetter.INSTANCE || !hasShape(state)) return null;
        final var shapes = shapes();
        final double[] boxes = shapes == null ? null : shapes.get(position.asLong());
        if (boxes == null) return null;
        // The translator reuses the array for blocks of the same shape.
        return (collision ? COLLISIONS : OUTLINES).computeIfAbsent(boxes, key -> {
            VoxelShape shape = Shapes.empty();
            for (int i = collision ? 6 : 0; i < (collision ? key.length : 6); i += 6) {
                shape = Shapes.or(shape, Shapes.box(key[i], key[i + 1], key[i + 2], key[i + 3], key[i + 4], key[i + 5]));
            }
            return shape;
        });
    }

    /** Custom fences are taller than their block. */
    public static boolean canBeTall(final BlockState state) {
        if (!state.is(Blocks.BARRIER)) return false;
        final var shapes = shapes();
        return shapes != null && !shapes.isEmpty();
    }

    private BedrockAddonBlockRender() { }
}
