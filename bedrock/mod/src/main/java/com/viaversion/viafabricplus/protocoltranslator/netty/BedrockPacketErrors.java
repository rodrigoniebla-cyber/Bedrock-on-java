/*
 * This file is part of ViaFabricPlus - https://github.com/ViaVersion/ViaFabricPlus
 * Copyright (C) 2021-2027 the original authors
 *                         - Florian Reuth <git@florianreuth.de>
 *                         - RK_01/RaphiMC
 * Copyright (C) 2023-2027 ViaVersion and contributors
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

package com.viaversion.viafabricplus.protocoltranslator.netty;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.injection.access.core.IConnection;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslationImpl;
import com.viaversion.viafabricplus.protocoltranslator.ProtocolTranslator;
import io.netty.channel.Channel;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import net.minecraft.client.Minecraft;
import net.minecraft.network.Connection;

/**
 * Bedrock worlds, above all those with add-ons, send things Java can't represent. The Bedrock client shrugs such a packet
 * off, so once the player is in the world a packet that fails is logged and left out instead of ending the session.
 */
public final class BedrockPacketErrors {

    private static final int MAX_KINDS = 256;
    private static final Map<String, Integer> SEEN = new ConcurrentHashMap<>();

    /** @return whether the session goes on without the packet */
    public static boolean skip(final Channel channel, final String where, final Throwable error) {
        return channel != null && skip(channel.attr(ProtocolTranslationImpl.MINECRAFT_CONNECTION_ATTRIBUTE_KEY).get(), where, error);
    }

    public static boolean skip(final Connection connection, final String where, final Throwable error) {
        // Joining needs every packet, so a failure there still has to be shown.
        if (connection == null || Minecraft.getInstance().level == null
            || !ProtocolTranslator.isBedrock(((IConnection) connection).viaFabricPlus$getTargetVersion())) {
            return false;
        }

        final int count = count(where, error);
        if (count == 1) {
            ViaFabricPlusImpl.impl().logger().error("Left out a Bedrock packet that failed while {}", where, error);
        } else if (Integer.bitCount(count) == 1) { // 2, 4, 8, ...
            ViaFabricPlusImpl.impl().logger().error("Left out {} Bedrock packets that failed the same way while {}: {}", count, where, rootCause(error).toString());
        }
        return true;
    }

    static int count(final String where, final Throwable error) {
        if (SEEN.size() >= MAX_KINDS) {
            SEEN.clear();
        }
        final Throwable cause = rootCause(error);
        final StackTraceElement[] trace = cause.getStackTrace();
        return SEEN.merge(where + cause.getClass().getName() + (trace.length == 0 ? "" : trace[0]), 1, Integer::sum);
    }

    private static Throwable rootCause(final Throwable error) {
        Throwable cause = error;
        for (int i = 0; i < 16 && cause.getCause() != null; i++) {
            cause = cause.getCause();
        }
        return cause;
    }

    private BedrockPacketErrors() {
    }

}
