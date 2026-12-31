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

import java.util.List;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.model.FullContainerName;

public final class AnvilContainer extends WorkstationContainer {

    private String rename;

    public AnvilContainer(final UserConnection user, final byte containerId, final TextComponent title,
                          final BlockPosition position) {
        super(user, containerId, ContainerType.ANVIL, title, position, 3, "anvil");
    }

    public void rename(final String name) {
        this.rename = name;
    }

    @Override
    protected BedrockItem result() {
        final BedrockItem input = this.getItem(0);
        final BedrockItem material = this.getItem(1);
        return AnvilCombine.combine(input, this.identifier(input), material, this.identifier(material), this.rename);
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        final String newName = displayName(result);
        // The rename and consume actions already fully describe the craft, so the result item doesn't need to be echoed back
        return List.of(new InventoryStackRequest.CraftRecipeOptional(0, newName.equals(displayName(this.getItem(0))) ? null : newName));
    }

    @Override
    protected int consumed(final int input) {
        return input == 0 ? this.getItem(0).amount() : 1;
    }

    private static String displayName(final BedrockItem item) {
        return item.tag() != null && item.tag().get("display") instanceof CompoundTag display ? display.getString("Name", "") : "";
    }

    @Override
    public FullContainerName getFullContainerName(final int slot) {
        final ContainerEnumName name = switch (slot) {
            case 0 -> ContainerEnumName.AnvilInputContainer;
            case 1 -> ContainerEnumName.AnvilMaterialContainer;
            case 2 -> ContainerEnumName.AnvilResultPreviewContainer;
            default -> ContainerEnumName.LevelEntityContainer;
        };
        return new FullContainerName(name, null);
    }

    @Override
    public int stackRequestSlot(final int slot) {
        return switch (slot) {
            case 0 -> 1;
            case 1 -> 2;
            case 2 -> 50;
            default -> slot;
        };
    }

    @Override
    public int stackResponseSlot(final int slot) {
        return switch (slot) {
            case 1 -> 0;
            case 2 -> 1;
            case 50 -> 2;
            default -> slot;
        };
    }

}
