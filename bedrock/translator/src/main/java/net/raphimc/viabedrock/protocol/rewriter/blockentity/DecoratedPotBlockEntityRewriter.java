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
package net.raphimc.viabedrock.protocol.rewriter.blockentity;

import com.viaversion.nbt.tag.CompoundTag;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import com.viaversion.viaversion.util.Key;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.blockentity.BlockEntity;
import com.viaversion.viaversion.api.minecraft.blockentity.BlockEntityImpl;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.protocol.rewriter.BlockEntityRewriter;

public class DecoratedPotBlockEntityRewriter implements BlockEntityRewriter.Rewriter {

    private static final String[] SIDES = {"back", "left", "right", "front"};

    /** @return the Java item for one entry of a Bedrock pot's sherds, which have the same names on both editions */
    public static String javaSherd(final Object sherd) {
        final String identifier = sherd instanceof StringTag name ? Key.namespaced(name.getValue()) : "";
        return BedrockProtocol.MAPPINGS.getJavaItems().containsKey(identifier) ? identifier : "minecraft:brick";
    }

    @Override
    public BlockEntity toJava(final UserConnection user, final BedrockBlockEntity bedrockBlockEntity) {
        final CompoundTag bedrockTag = bedrockBlockEntity.tag();
        final CompoundTag javaTag = new CompoundTag();

        if (bedrockTag.get("sherds") instanceof ListTag<?> sherds) {
            final CompoundTag javaSherds = new CompoundTag();
            for (int i = 0; i < SIDES.length && i < sherds.size(); i++) {
                final CompoundTag item = new CompoundTag();
                item.putString("id", javaSherd(sherds.get(i)));
                javaSherds.put(SIDES[i], item);
            }
            javaTag.put("sherds", javaSherds);
        }
        this.copyItem(user, bedrockTag, javaTag, "item");

        return new BlockEntityImpl(bedrockBlockEntity.packedXZ(), bedrockBlockEntity.y(), -1, javaTag);
    }

}
