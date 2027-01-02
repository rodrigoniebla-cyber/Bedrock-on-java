package net.raphimc.viabedrock.protocol.rewriter;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class MapColorsTest {

    @Test
    public void findsJavaColors() {
        assertEquals(0, MapColors.nearest(0x00FFFFFF)); // unexplored
        assertEquals(4 + 2, MapColors.nearest(0xFF38B27F)); // grass, red in the lowest byte
        assertEquals(12 * 4 + 2, MapColors.nearest(0xFFFF4040)); // water
        assertEquals(4 * 4 + 2, MapColors.nearest(0xFF0000FF)); // lava
    }

}
