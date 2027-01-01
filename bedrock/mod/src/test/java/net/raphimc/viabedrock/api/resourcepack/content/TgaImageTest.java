package net.raphimc.viabedrock.api.resourcepack.content;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class TgaImageTest {

    @Test
    void readsPicturesThatStartAtTheBottom() {
        final byte[] file = new byte[18 + 8];
        file[2] = 2; // true color
        file[12] = 1;
        file[14] = 2;
        file[16] = 32;
        file[17] = 8;
        final int[] bgra = {1, 2, 3, 255, 4, 5, 6, 128};
        for (int i = 0; i < bgra.length; i++) {
            file[18 + i] = (byte) bgra[i];
        }
        final var image = TgaImage.read(file);
        assertEquals(0xFF030201, image.getRGB(0, 1));
        assertEquals(0x80060504, image.getRGB(0, 0));
    }

    @Test
    void ignoresBrokenFiles() {
        assertNull(TgaImage.read(new byte[4]));
        assertNull(TgaImage.read(new byte[18]));
    }
}
