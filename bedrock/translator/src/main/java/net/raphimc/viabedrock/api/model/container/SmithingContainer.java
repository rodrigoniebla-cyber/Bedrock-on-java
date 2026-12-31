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
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeStorage;

public final class SmithingContainer extends StationContainer {

    public SmithingContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.SMITHING_TABLE, title, position, "smithing_table", new int[]{53, 51, 52},
            ContainerEnumName.SmithingTableTemplateContainer, ContainerEnumName.SmithingTableInputContainer,
            ContainerEnumName.SmithingTableMaterialContainer, ContainerEnumName.SmithingTableResultPreviewContainer);
    }

    private CraftingRecipeStorage.SmithingMatch match() {
        return this.user.get(CraftingRecipeStorage.class).findSmithing(this.getItem(0), this.getItem(1), this.getItem(2));
    }

    @Override
    protected BedrockItem result() {
        final CraftingRecipeStorage.SmithingMatch match = this.match();
        return match == null ? BedrockItem.empty() : match.result();
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        return List.of(new InventoryStackRequest.CraftRecipe(this.match().networkId(), crafts));
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        return this.user.get(CraftingRecipeStorage.class).acceptsSmithing(slot, item);
    }

}
