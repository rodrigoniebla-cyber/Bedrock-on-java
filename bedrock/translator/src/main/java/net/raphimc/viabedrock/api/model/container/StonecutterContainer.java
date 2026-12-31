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
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeStorage;

public final class StonecutterContainer extends StationContainer {

    private int selected = -1;
    private int selectedFor;

    public StonecutterContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.STONECUTTER, title, position, "stonecutter", new int[]{3},
            ContainerEnumName.StonecutterInputContainer, ContainerEnumName.StonecutterResultPreviewContainer);
    }

    public void select(final int index) {
        this.selected = index;
        this.selectedFor = this.getItem(0).identifier();
    }

    private CraftingRecipeStorage.Cut cut() {
        final BedrockItem input = this.getItem(0);
        // Java also forgets the choice as soon as the item changes.
        if (input.isEmpty() || input.identifier() != this.selectedFor) {
            this.selected = -1;
        }
        if (this.selected < 0) {
            return null;
        }
        final List<CraftingRecipeStorage.Cut> cuts = this.cuts(input);
        return this.selected < cuts.size() ? cuts.get(this.selected) : null;
    }

    /** In the order of the buttons Java shows. */
    private List<CraftingRecipeStorage.Cut> cuts(final BedrockItem input) {
        return this.user.get(CraftingRecipeStorage.class).stonecutting(this.user.get(ItemRewriter.class).javaItem(input).identifier());
    }

    @Override
    protected BedrockItem result() {
        final CraftingRecipeStorage.Cut cut = this.cut();
        return cut == null ? BedrockItem.empty() : cut.output().copy();
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        return List.of(new InventoryStackRequest.CraftRecipe(this.cut().networkId(), crafts));
    }

    @Override
    protected int maxCrafts() {
        return this.getItem(0).amount();
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        return !this.cuts(item).isEmpty();
    }

}
