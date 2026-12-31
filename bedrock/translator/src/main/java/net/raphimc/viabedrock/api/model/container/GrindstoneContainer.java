/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.api.model.container;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import java.util.List;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

public final class GrindstoneContainer extends StationContainer {

    public GrindstoneContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.GRINDSTONE, title, position, "grindstone", new int[]{16, 17},
            ContainerEnumName.GrindstoneInputContainer, ContainerEnumName.GrindstoneAdditionalContainer,
            ContainerEnumName.GrindstoneResultPreviewContainer);
    }

    @Override
    protected BedrockItem result() {
        final BedrockItem first = this.getItem(0);
        final BedrockItem result = Grindstone.combine(first, this.getItem(1), this.identifier(first.isEmpty() ? this.getItem(1) : first));
        if ("minecraft:enchanted_book".equals(this.identifier(result)) && (result.tag() == null || !result.tag().contains("ench"))) {
            final BedrockItem book = new BedrockItem(this.user.get(ItemRewriter.class).getItems().get("minecraft:book"));
            book.setAmount(result.amount());
            book.setTag(result.tag());
            return book;
        }
        return result;
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        final BedrockItem input = this.getItem(this.getItem(0).isEmpty() ? 1 : 0);
        // There is no recipe, so the server wants to know the item instead.
        return List.of(new InventoryStackRequest.CraftRepairAndDisenchant(input.netId() != null ? input.netId() : 0, crafts, 0),
            new InventoryStackRequest.CraftResultsDeprecated(List.of(result.copy()), crafts));
    }

    @Override
    protected int consumed(final int input) {
        return this.getItem(input).amount();
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        return Grindstone.durability(this.identifier(item)) > 0 || Grindstone.isEnchanted(item);
    }

}
