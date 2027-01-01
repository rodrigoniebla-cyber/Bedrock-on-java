package net.raphimc.viabedrock.api.resourcepack.definition;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class VanillaTexturesTest {

    @Test
    void findsThePicturesOfTheBaseGame() {
        final String planks = VanillaTextures.javaTexture("textures/blocks/planks_oak");
        assertEquals("block/oak_planks", planks);
        assertNotNull(VanillaTextures.png(planks));
        assertNull(VanillaTextures.javaTexture("textures/blocks/not_a_block"));
    }
}
