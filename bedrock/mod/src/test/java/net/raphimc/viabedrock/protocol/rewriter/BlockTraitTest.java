package net.raphimc.viabedrock.protocol.rewriter;

import com.viaversion.nbt.tag.ByteTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.libs.gson.JsonParser;
import net.raphimc.viabedrock.api.util.BlockStateHasher;
import net.raphimc.viabedrock.protocol.data.BedrockMappingData;
import org.junit.jupiter.api.Test;

import java.io.IOException;
import java.io.InputStreamReader;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class BlockTraitTest {

    @Test
    void readsListsAndFlagsOfEnabledStates() {
        final ListTag<StringTag> list = new ListTag<>(StringTag.class);
        list.add(new StringTag("block_face"));
        assertEquals(List.of("minecraft:block_face"), BlockStateRewriter.enabledTraitStates("minecraft:placement_position", list));
        final CompoundTag flags = new CompoundTag();
        flags.put("minecraft:block_face", new ByteTag((byte) 0));
        flags.put("minecraft:vertical_half", new ByteTag((byte) 1));
        assertEquals(List.of("minecraft:vertical_half"), BlockStateRewriter.enabledTraitStates("minecraft:placement_position", flags));
        assertEquals(List.of("minecraft:cardinal_connections"), BlockStateRewriter.enabledTraitStates("minecraft:connection", null));
        assertNull(BlockStateRewriter.enabledTraitStates("minecraft:placement_position", null));
    }

    @Test
    void connectionsMatchTheServersRuntimeIds() throws IOException {
        final var traits = BedrockMappingData.parseBlockTraits(readTraits());
        final var connections = traits.get("minecraft:connection").get("minecraft:cardinal_connections");
        final CompoundTag states = new CompoundTag();
        connections.forEach((name, values) -> states.put(name, List.copyOf(values).get(0)));
        final CompoundTag block = new CompoundTag();
        block.putString("name", "wiki:custom_fence");
        block.put("states", states);
        // Sent in UPDATE_BLOCK by Bedrock Dedicated Server 1.26.71
        assertEquals(1462905564, BlockStateHasher.hash(block));
        states.put("minecraft:connection_west", List.copyOf(connections.get("minecraft:connection_west")).get(1));
        assertEquals(-1776755161, BlockStateHasher.hash(block));
    }

    private static JsonObject readTraits() throws IOException {
        try (var reader = new InputStreamReader(BlockTraitTest.class.getResourceAsStream("/assets/viabedrock/data/bedrock/block_traits.json"))) {
            return JsonParser.parseReader(reader).getAsJsonObject();
        }
    }
}
