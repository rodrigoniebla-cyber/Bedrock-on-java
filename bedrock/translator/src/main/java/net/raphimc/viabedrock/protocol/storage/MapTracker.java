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
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viaversion.api.connection.StoredObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.HashMap;
import java.util.HashSet;
import java.util.Map;
import java.util.Set;
import java.util.concurrent.TimeUnit;

public class MapTracker extends StoredObject {

    private static final long RETRY_NANOS = TimeUnit.SECONDS.toNanos(2);

    private final Map<Long, Integer> javaIds = new HashMap<>();
    private final Map<Long, Long> requests = new HashMap<>();
    private final Set<Long> received = new HashSet<>();
    private int nextMapId;

    public MapTracker(final UserConnection user) {
        super(user);
    }

    public int getJavaId(final long bedrockUuid) {
        return this.javaIds.computeIfAbsent(bedrockUuid, ignored -> this.nextMapId++);
    }

    /** The server only sends the picture of a map that the player doesn't hold, such as one in an item frame, when asked. */
    public void requestPicture(final long bedrockUuid) {
        final long now = System.nanoTime();
        final Long last = this.requests.get(bedrockUuid);
        if (this.received.contains(bedrockUuid) || last != null && now - last < RETRY_NANOS) {
            return;
        }
        this.requests.put(bedrockUuid, now);
        final PacketWrapper request = PacketWrapper.create(ServerboundBedrockPackets.MAP_INFO_REQUEST, this.user());
        request.write(BedrockTypes.VAR_LONG, bedrockUuid); // map id
        request.write(BedrockTypes.UNSIGNED_INT_LE, 0L); // pixels the client knows
        request.sendToServer(BedrockProtocol.class);
    }

    public void markReceived(final long bedrockUuid) {
        this.received.add(bedrockUuid);
    }

}
