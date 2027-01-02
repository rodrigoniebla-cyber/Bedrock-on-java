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
package net.raphimc.viabedrock.protocol.rewriter;

import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/** Bedrock sends any color for a pixel of a map, Java only has a fixed list. */
public final class MapColors {

    private static final int[] BASE = {
        0x000000, 0x7FB238, 0xF7E9A3, 0xC7C7C7, 0xFF0000, 0xA0A0FF, 0xA7A7A7, 0x007C00,
        0xFFFFFF, 0xA4A8B8, 0x976D4D, 0x707070, 0x4040FF, 0x8F7748, 0xFFFCF5, 0xD87F33,
        0xB24CD8, 0x6699D8, 0xE5E533, 0x7FCC19, 0xF27FA5, 0x4C4C4C, 0x999999, 0x4C7F99,
        0x7F3FB2, 0x334CB2, 0x664C33, 0x667F33, 0x993333, 0x191919, 0xFAEE4D, 0x5CDBD5,
        0x4A80FF, 0x00D93A, 0x815631, 0x700200, 0xD1B1A1, 0x9F5224, 0x95576C, 0x706C8A,
        0xBA8524, 0x677535, 0xA04D4E, 0x392923, 0x876B62, 0x575C5C, 0x7A4958, 0x4C3E5C,
        0x4C3223, 0x4C522A, 0x8E3C2E, 0x251610, 0xBD3031, 0x943F61, 0x5C191D, 0x167E86,
        0x3A8E8C, 0x562C3E, 0x14B485, 0x646464, 0xD8AF93, 0x7FA796
    };
    private static final int[] BRIGHTNESS = {180, 220, 255, 135};
    private static final int MAX_CACHED = 65536;
    private static final Map<Integer, Byte> CACHE = new ConcurrentHashMap<>();

    private MapColors() {
    }

    /** @param abgr the color with red in the lowest byte */
    public static byte nearest(final int abgr) {
        if (abgr >>> 24 == 0) {
            return 0;
        }
        final Byte cached = CACHE.get(abgr);
        if (cached != null) {
            return cached;
        }
        final int red = abgr & 0xFF;
        final int green = abgr >> 8 & 0xFF;
        final int blue = abgr >> 16 & 0xFF;
        int best = 0;
        int bestDistance = Integer.MAX_VALUE;
        for (int i = 4; i < BASE.length * 4; i++) {
            final int brightness = BRIGHTNESS[i & 3];
            final int color = BASE[i >> 2];
            final int dr = red - (color >> 16) * brightness / 255;
            final int dg = green - (color >> 8 & 0xFF) * brightness / 255;
            final int db = blue - (color & 0xFF) * brightness / 255;
            final int distance = dr * dr + dg * dg + db * db;
            if (distance < bestDistance) {
                bestDistance = distance;
                best = i;
            }
        }
        if (CACHE.size() < MAX_CACHED) {
            CACHE.put(abgr, (byte) best);
        }
        return (byte) best;
    }

}
