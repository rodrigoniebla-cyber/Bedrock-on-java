package net.raphimc.viabedrock.protocol.rewriter.item;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class CustomItemComponentsTest {

    @Test
    void readsTheBlocksOfATool() {
        assertEquals(List.of("minecraft:mineable/pickaxe"), CustomItemComponents.javaTags("q.any_tag('stone', 'metal')"));
        assertEquals(List.of("minecraft:mineable/axe", "minecraft:mineable/shovel"), CustomItemComponents.javaTags("query.any_tag('wood', 'dirt')"));
        assertEquals(List.of(), CustomItemComponents.javaTags(""));
    }
}
