package net.raphimc.viabedrock.protocol.rewriter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

final class PlayerUseFlagsTest {

    @Test
    void otherPlayersUseTheRightHand() {
        assertEquals(0, EntityMetadataRewriter.useFlags(false, false, true));
        assertEquals(1, EntityMetadataRewriter.useFlags(true, false, false));
        assertEquals(1, EntityMetadataRewriter.useFlags(false, true, true));
        assertEquals(3, EntityMetadataRewriter.useFlags(false, true, false));
    }
}
