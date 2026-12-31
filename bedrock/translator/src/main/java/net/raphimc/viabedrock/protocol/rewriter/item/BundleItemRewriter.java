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
package net.raphimc.viabedrock.protocol.rewriter.item;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import net.raphimc.viabedrock.api.model.container.dynamic.BundleContainer;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;


public class BundleItemRewriter implements ItemRewriter.NbtRewriter {

    @Override
    public void toJava(final UserConnection user, final BedrockItem bedrockItem, final Item javaItem) {
        final Integer bundleId = user.get(ItemRewriter.class).bundleId(bedrockItem);
        if (bundleId == null) {
            return;
        }

        final FullContainerName containerName = new FullContainerName(ContainerEnumName.DynamicContainer, bundleId);
        final BundleContainer bundleContainer = user.get(InventoryTracker.class).getDynamicContainer(containerName);
        if (bundleContainer == null) {
            return;
        }

        javaItem.dataContainer().set(VersionedTypes.V26_4.structuredDataKeys().bundleContents, bundleContainer.getJavaBundleItems());
    }

}
