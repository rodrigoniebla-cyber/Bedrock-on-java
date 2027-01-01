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
package net.raphimc.viabedrock.api.resourcepack.content;

import java.awt.image.BufferedImage;

/** Reads the Targa pictures many Bedrock packs use. Java has no built-in reader for them. */
final class TgaImage {

    private static final int HEADER_SIZE = 18;
    private static final int MAX_SIZE = 8192;

    private TgaImage() {
    }

    /** @return the picture or null if the data isn't a supported Targa file */
    static BufferedImage read(final byte[] data) {
        if (data.length < HEADER_SIZE) {
            return null;
        }
        final int type = data[2] & 0xFF;
        final boolean compressed = type == 9 || type == 10 || type == 11;
        final int kind = type & 7; // 1 = palette, 2 = true color, 3 = gray
        if (type > 11 || kind < 1 || kind > 3 || (data[1] & 0xFF) > 1) {
            return null;
        }
        final int paletteStart = unsignedShort(data, 3);
        final int paletteLength = (data[1] & 0xFF) == 1 ? unsignedShort(data, 5) : 0;
        final int paletteBytes = ((data[7] & 0xFF) + 7) / 8;
        final int width = unsignedShort(data, 12);
        final int height = unsignedShort(data, 14);
        final int depth = data[16] & 0xFF;
        final int descriptor = data[17] & 0xFF;
        final int pixelBytes = (depth + 7) / 8;
        if (width < 1 || height < 1 || width > MAX_SIZE || height > MAX_SIZE) {
            return null;
        }
        if (kind == 1 ? pixelBytes != 1 || paletteLength == 0 || paletteBytes < 2 || paletteBytes > 4
            : kind == 2 ? pixelBytes < 2 || pixelBytes > 4 : pixelBytes > 2 || pixelBytes < 1) {
            return null;
        }

        final int paletteOffset = HEADER_SIZE + (data[0] & 0xFF);
        int position = paletteOffset + paletteLength * paletteBytes;
        final int[] pixels = new int[width * height];
        try {
            int index = 0;
            while (index < pixels.length) {
                int count = pixels.length;
                boolean repeated = false;
                if (compressed) {
                    final int packet = data[position++] & 0xFF;
                    repeated = (packet & 0x80) != 0;
                    count = (packet & 0x7F) + 1;
                }
                int color = 0;
                for (int i = 0; i < count && index < pixels.length; i++) {
                    if (i == 0 || !repeated) {
                        if (kind == 1) {
                            final int entry = (data[position] & 0xFF) - paletteStart;
                            color = entry < 0 || entry >= paletteLength ? 0 : color(data, paletteOffset + entry * paletteBytes, paletteBytes);
                        } else if (kind == 3) {
                            final int gray = data[position] & 0xFF;
                            color = (pixelBytes == 2 ? data[position + 1] & 0xFF : 0xFF) << 24 | gray << 16 | gray << 8 | gray;
                        } else {
                            color = color(data, position, pixelBytes);
                        }
                        position += pixelBytes;
                    }
                    pixels[index++] = color;
                }
            }
        } catch (final ArrayIndexOutOfBoundsException truncated) {
            return null;
        }

        final BufferedImage image = new BufferedImage(width, height, BufferedImage.TYPE_INT_ARGB);
        final boolean fromRight = (descriptor & 0x10) != 0;
        final boolean fromTop = (descriptor & 0x20) != 0;
        for (int y = 0; y < height; y++) {
            for (int x = 0; x < width; x++) {
                image.setRGB(fromRight ? width - 1 - x : x, fromTop ? y : height - 1 - y, pixels[y * width + x]);
            }
        }
        return image;
    }

    private static int color(final byte[] data, final int offset, final int bytes) {
        if (bytes == 2) {
            final int value = unsignedShort(data, offset);
            return 0xFF000000 | scale(value >> 10) << 16 | scale(value >> 5) << 8 | scale(value);
        }
        final int alpha = bytes == 4 ? data[offset + 3] & 0xFF : 0xFF;
        return alpha << 24 | (data[offset + 2] & 0xFF) << 16 | (data[offset + 1] & 0xFF) << 8 | data[offset] & 0xFF;
    }

    private static int scale(final int fiveBits) {
        return (fiveBits & 31) * 255 / 31;
    }

    private static int unsignedShort(final byte[] data, final int offset) {
        return data[offset] & 0xFF | (data[offset + 1] & 0xFF) << 8;
    }

}
