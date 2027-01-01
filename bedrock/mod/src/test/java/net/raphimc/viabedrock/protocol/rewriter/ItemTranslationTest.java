package net.raphimc.viabedrock.protocol.rewriter;

import io.netty.buffer.ByteBuf;
import io.netty.buffer.Unpooled;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectMap;
import com.viaversion.viaversion.libs.fastutil.ints.Int2ObjectOpenHashMap;
import com.viaversion.viaversion.libs.fastutil.ints.IntLinkedOpenHashSet;
import com.viaversion.viaversion.libs.fastutil.ints.IntSortedSet;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.protocol.data.BedrockMappingData.JavaItemMapping;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.types.item.BedrockItemType;
import net.raphimc.viabedrock.protocol.types.item.NetworkItemStackDescriptorType;
import org.junit.jupiter.api.Test;

import java.util.HashMap;
import java.util.Map;

import static org.junit.jupiter.api.Assertions.*;

final class ItemTranslationTest {

    private static final int DOOR = -531;
    private static final Int2ObjectMap<IntSortedSet> STATES = new Int2ObjectOpenHashMap<>();

    static {
        final IntSortedSet states = new IntLinkedOpenHashSet();
        states.add(7);
        states.add(9);
        STATES.put(DOOR, states);
    }

    private static BedrockItem item(final int block) {
        return new BedrockItem(DOOR, (short) 0, (byte) 3, null, new String[0], new String[0], 0, block, null);
    }

    @Test
    void doorsAndHangingSignsKeepTheirMissingBlock() {
        final NetworkItemStackDescriptorType stack = new NetworkItemStackDescriptorType(0, STATES, true);
        final BedrockItemType instance = new BedrockItemType(0, STATES);
        final int[][] cases = {{0, 0}, {9, 9}, {5, 7}}; // sent, kept
        for (final int[] test : cases) {
            final ByteBuf buffer = Unpooled.buffer();
            stack.write(buffer, item(test[0]));
            assertEquals(test[1], stack.read(buffer).blockRuntimeId());
            buffer.clear();
            instance.write(buffer, item(test[0]));
            assertEquals(test[1], instance.read(buffer).blockRuntimeId());
            buffer.release();
        }
    }

    @Test
    void unlistedBlockStateUsesTheOnlyPossibleItem() {
        final JavaItemMapping pickle = new JavaItemMapping(1, "minecraft:sea_pickle", null, null);
        final BlockState listed = new BlockState("sea_pickle", Map.of("dead_bit", "0"));
        final BlockState other = new BlockState("sea_pickle", Map.of("dead_bit", "1"));
        final Map<BlockState, JavaItemMapping> mappings = new HashMap<>(Map.of(listed, pickle));
        assertSame(pickle, ItemRewriter.blockItemMapping(mappings, other));
        mappings.put(new BlockState("sea_pickle", Map.of("dead_bit", "2")), new JavaItemMapping(2, "minecraft:kelp", null, null));
        assertSame(pickle, ItemRewriter.blockItemMapping(mappings, listed));
        assertNull(ItemRewriter.blockItemMapping(mappings, other));
    }

    @Test
    void shearedSheepKeepTheirColor() {
        assertEquals(15, EntityMetadataRewriter.sheepWool(15, false));
        assertEquals(16 | 14, EntityMetadataRewriter.sheepWool(14, true));
    }

    @Test
    void tropicalFishPacksSizePatternAndColors() {
        assertEquals(1 | 2 << 8 | 3 << 16 | 7 << 24, EntityMetadataRewriter.tropicalFishVariant(1, 2, 3, 7));
        assertEquals(0, EntityMetadataRewriter.tropicalFishVariant(0, 0, 0, 0));
    }

}
