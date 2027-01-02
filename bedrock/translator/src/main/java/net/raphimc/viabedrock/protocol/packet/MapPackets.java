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
package net.raphimc.viabedrock.protocol.packet;

import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ClientboundBedrockPackets;
import net.raphimc.viabedrock.protocol.rewriter.MapColors;
import net.raphimc.viabedrock.protocol.storage.MapTracker;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.ArrayList;
import java.util.List;

public final class MapPackets {

    private static final int SIZE = 128;
    // Java's marker for each Bedrock one. Bedrock shows other players as markers in several colors.
    private static final int[] MARKERS = {0, 1, 2, 3, 4, 5, 6, 0, 0, 0, 0, 0, 0, 7, 8, 9, -1, 27, 28, 29, 30, 31, 32, 33, 34, 35, 36, 38, 37, 39};

    private MapPackets() {
    }

    public static void register(final BedrockProtocol protocol) {
        protocol.registerClientbound(ClientboundBedrockPackets.MAP_ITEM_DATA, ClientboundPackets26_4.MAP_ITEM_DATA, wrapper -> {
            final long id = wrapper.read(BedrockTypes.VAR_LONG); // map id
            wrapper.read(Types.UNSIGNED_BYTE); // dimension
            final boolean locked = wrapper.read(Types.BOOLEAN); // locked
            wrapper.read(BedrockTypes.BLOCK_POSITION); // origin
            if (wrapper.read(Types.BOOLEAN)) { // has new maps
                final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
                for (int i = 0; i < count; i++) {
                    wrapper.read(BedrockTypes.VAR_LONG); // map id
                }
            }
            final byte scale = wrapper.read(Types.BOOLEAN) ? wrapper.read(Types.BYTE) : 0;
            if (wrapper.read(Types.BOOLEAN)) { // has tracked actors
                final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
                for (int i = 0; i < count; i++) {
                    wrapper.read(BedrockTypes.INT_LE); // type
                    if (wrapper.read(Types.BOOLEAN)) {
                        wrapper.read(BedrockTypes.VAR_LONG); // entity unique id
                    }
                    if (wrapper.read(Types.BOOLEAN)) {
                        wrapper.read(BedrockTypes.BLOCK_POSITION); // block position
                    }
                }
            }
            final List<Marker> markers = wrapper.read(Types.BOOLEAN) ? readMarkers(wrapper) : null;
            final int width = readOptionalInt(wrapper);
            final int height = readOptionalInt(wrapper);
            final int startX = readOptionalInt(wrapper);
            final int startY = readOptionalInt(wrapper);
            byte[] colors = null;
            if (wrapper.read(Types.BOOLEAN)) { // has pixels
                colors = new byte[wrapper.read(BedrockTypes.UNSIGNED_VAR_INT)];
                for (int i = 0; i < colors.length; i++) {
                    colors[i] = MapColors.nearest(wrapper.read(BedrockTypes.INT_LE));
                }
            }

            final MapTracker mapTracker = wrapper.user().get(MapTracker.class);
            wrapper.write(Types.VAR_INT, mapTracker.getJavaId(id)); // map id
            wrapper.write(Types.BYTE, scale); // scale
            wrapper.write(Types.BOOLEAN, locked); // locked
            wrapper.write(Types.BOOLEAN, markers != null); // has markers
            if (markers != null) {
                wrapper.write(Types.VAR_INT, markers.size());
                for (final Marker marker : markers) {
                    wrapper.write(Types.VAR_INT, marker.type()); // type
                    wrapper.write(Types.BYTE, marker.x()); // x
                    wrapper.write(Types.BYTE, marker.y()); // y
                    wrapper.write(Types.BYTE, marker.rotation()); // rotation
                    wrapper.write(Types.OPTIONAL_TAG, null); // name
                }
            }
            final boolean pixels = colors != null && colors.length > 0 && colors.length == width * height
                && startX >= 0 && startY >= 0 && startX + width <= SIZE && startY + height <= SIZE;
            wrapper.write(Types.UNSIGNED_BYTE, (short) (pixels ? width : 0)); // width
            if (pixels) {
                wrapper.write(Types.UNSIGNED_BYTE, (short) height); // height
                wrapper.write(Types.UNSIGNED_BYTE, (short) startX); // start x
                wrapper.write(Types.UNSIGNED_BYTE, (short) startY); // start y
                wrapper.write(Types.BYTE_ARRAY_PRIMITIVE, colors); // colors
                mapTracker.markReceived(id);
            }
        });
    }

    private static int readOptionalInt(final PacketWrapper wrapper) {
        return wrapper.read(Types.BOOLEAN) ? wrapper.read(BedrockTypes.VAR_INT) : 0;
    }

    private static List<Marker> readMarkers(final PacketWrapper wrapper) {
        final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        final List<Marker> markers = new ArrayList<>();
        for (int i = 0; i < count; i++) {
            final byte type = wrapper.read(Types.BYTE); // type
            final byte rotation = wrapper.read(Types.BYTE); // rotation
            final byte x = wrapper.read(Types.BYTE); // x
            final byte y = wrapper.read(Types.BYTE); // y
            wrapper.read(BedrockTypes.STRING); // label
            wrapper.read(BedrockTypes.INT_LE); // color
            final int javaType = type >= 0 && type < MARKERS.length ? MARKERS[type] : 0;
            if (javaType != -1) {
                markers.add(new Marker(javaType, x, y, (byte) (rotation & 15)));
            }
        }
        return markers;
    }

    private record Marker(int type, byte x, byte y, byte rotation) {
    }

}
