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

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.exception.CancelCodecException;
import com.viaversion.viaversion.exception.CancelEncoderException;
import com.viaversion.viaversion.platform.ViaEncodeHandler;
import io.netty.buffer.ByteBuf;
import io.netty.channel.ChannelHandlerContext;
import java.util.List;

public final class ViaFabricPlusEncoder extends ViaEncodeHandler {

    public ViaFabricPlusEncoder(final UserConnection connection) {
        super(connection);
    }

    @Override
    protected void encode(final ChannelHandlerContext ctx, final ByteBuf buf, final List<Object> out) throws Exception {
        try {
            super.encode(ctx, buf, out);
        } catch (final Exception e) {
            if (!(e instanceof CancelCodecException) && BedrockPacketErrors.skip(ctx.channel(), "sending it", e)) {
                throw CancelEncoderException.generate(e);
            }
            throw e;
        }
    }

}
