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
package net.raphimc.viabedrock.protocol.task;

import com.viaversion.viaversion.api.connection.UserConnection;
import io.netty.channel.Channel;
import io.netty.handler.timeout.ReadTimeoutHandler;

import java.util.concurrent.TimeUnit;
import java.util.function.BooleanSupplier;

/**
 * Java gives up on a server that stays silent for 30 seconds. While the player reads the pack question, or a big pack
 * is converted and loaded, the Bedrock server is waiting for us and has nothing to say. A connection that is really
 * gone is still noticed by the Bedrock transport itself.
 */
public final class PackWaitKeepAlive {

    private static final long INTERVAL_SECONDS = 5;
    private static final long MAX_SECONDS = TimeUnit.MINUTES.toSeconds(15);

    private PackWaitKeepAlive() {
    }

    public static void start(final UserConnection user, final BooleanSupplier waiting) {
        schedule(user.getChannel(), waiting, MAX_SECONDS);
    }

    private static void schedule(final Channel channel, final BooleanSupplier waiting, final long remainingSeconds) {
        if (remainingSeconds <= 0) {
            return;
        }
        channel.eventLoop().schedule(() -> {
            if (!channel.isActive() || !waiting.getAsBoolean()) {
                return;
            }
            final ReadTimeoutHandler timeout = channel.pipeline().get(ReadTimeoutHandler.class);
            if (timeout != null) {
                timeout.resetReadTimeout();
            }
            schedule(channel, waiting, remainingSeconds - INTERVAL_SECONDS);
        }, INTERVAL_SECONDS, TimeUnit.SECONDS);
    }

}
