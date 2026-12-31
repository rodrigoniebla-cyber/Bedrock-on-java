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

import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import java.util.List;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeStorage;

public final class CartographyContainer extends StationContainer {

    private static final int MAX_SCALE = 4;

    public CartographyContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.CARTOGRAPHY, title, position, "cartography_table", new int[]{12, 13},
            ContainerEnumName.CartographyInputContainer, ContainerEnumName.CartographyAdditionalContainer,
            ContainerEnumName.CartographyResultPreviewContainer);
    }

    /** Bedrock has one built-in recipe for each thing the table can do. */
    private String recipe() {
        final BedrockItem map = this.getItem(0);
        if (map.isEmpty() || this.getItem(1).isEmpty()) {
            return null;
        }
        return switch (this.identifier(this.getItem(1))) {
            case "minecraft:paper" -> map.tag() != null && map.tag().get("map_scale") instanceof NumberTag scale && scale.asInt() >= MAX_SCALE
                ? null : CraftingRecipeStorage.EXTEND_MAP;
            case "minecraft:empty_map" -> CraftingRecipeStorage.CLONE_MAP;
            case "minecraft:glass_pane" -> CraftingRecipeStorage.LOCK_MAP;
            default -> null;
        };
    }

    private int recipeId() {
        final String recipe = this.recipe();
        return recipe == null ? 0 : this.user.get(CraftingRecipeStorage.class).multiRecipe(recipe);
    }

    @Override
    protected BedrockItem result() {
        if (this.recipeId() == 0) {
            return BedrockItem.empty();
        }
        // An enlarged or locked map gets a new id, which only the server knows.
        final BedrockItem result = this.getItem(0).copy();
        result.setAmount(CraftingRecipeStorage.CLONE_MAP.equals(this.recipe()) ? 2 : 1);
        return result;
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        return List.of(new InventoryStackRequest.CraftRecipeOptional(this.recipeId(), null));
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        final String identifier = this.identifier(item);
        return slot == 0 ? "minecraft:filled_map".equals(identifier)
            : "minecraft:paper".equals(identifier) || "minecraft:empty_map".equals(identifier) || "minecraft:glass_pane".equals(identifier);
    }

}
