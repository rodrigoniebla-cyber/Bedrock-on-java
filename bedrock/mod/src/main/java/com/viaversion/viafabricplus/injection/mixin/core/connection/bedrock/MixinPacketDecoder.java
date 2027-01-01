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

package com.viaversion.viafabricplus.injection.mixin.core.connection.bedrock;

import com.llamalad7.mixinextras.injector.wrapmethod.WrapMethod;
import com.llamalad7.mixinextras.injector.wrapoperation.Operation;
import com.viaversion.viafabricplus.protocoltranslator.netty.BedrockPacketErrors;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;
import net.minecraft.network.PacketDecoder;
import net.minecraft.network.SkipPacketException;
import org.spongepowered.asm.mixin.Mixin;

@Mixin(PacketDecoder.class)
public abstract class MixinPacketDecoder {

    @WrapMethod(method = "decode")
    private void leaveOutUnreadablePackets(final ChannelHandlerContext ctx, final ByteBuf input, final List<Object> out, final Operation<Void> original) {
        try {
            original.call(ctx, input, out);
        } catch (final Exception e) {
            if (e instanceof SkipPacketException || !BedrockPacketErrors.skip(ctx.channel(), "Java read it", e)) {
                throw e;
            }
            input.skipBytes(input.readableBytes());
        }
    }

}
