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

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import java.util.List;
import net.raphimc.viabedrock.protocol.data.BannerPatterns;
import net.raphimc.viabedrock.protocol.data.enums.DyeColor;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;

public final class LoomContainer extends StationContainer {

    private static final int MAX_PATTERNS = 6;

    private int selected = -1;

    public LoomContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.LOOM, title, position, "loom", new int[]{9, 10, 11},
            ContainerEnumName.LoomInputContainer, ContainerEnumName.LoomDyeContainer, ContainerEnumName.LoomMaterialContainer,
            ContainerEnumName.LoomResultPreviewContainer);
    }

    public void select(final int index) {
        this.selected = index;
    }

    private String pattern() {
        final BedrockItem material = this.getItem(2);
        if (this.getItem(0).isEmpty() || this.getItem(1).isEmpty()) {
            this.selected = -1; // Java forgets the choice too
            return null;
        }
        final List<String> patterns = BannerPatterns.selectable(material.isEmpty() ? null : this.identifier(material));
        if (patterns.size() == 1) {
            return patterns.get(0);
        }
        return this.selected >= 0 && this.selected < patterns.size() ? patterns.get(this.selected) : null;
    }

    @Override
    protected BedrockItem result() {
        final String pattern = this.pattern();
        final DyeColor color = dye(this.identifier(this.getItem(1)));
        if (pattern == null || color == null) {
            return BedrockItem.empty();
        }
        final BedrockItem result = this.getItem(0).copy();
        final CompoundTag tag = result.tag() != null ? result.tag().copy() : new CompoundTag();
        final ListTag<CompoundTag> patterns = tag.getListTag("Patterns", CompoundTag.class) != null
            ? tag.getListTag("Patterns", CompoundTag.class) : new ListTag<>(CompoundTag.class);
        if (patterns.size() >= MAX_PATTERNS) {
            return BedrockItem.empty();
        }
        final CompoundTag layer = new CompoundTag();
        layer.putString("Pattern", pattern);
        layer.putInt("Color", color.bedrockId());
        patterns.add(layer);
        tag.put("Patterns", patterns);
        result.setTag(tag);
        result.setAmount(1);
        return result;
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        return List.of(new InventoryStackRequest.CraftLoom(this.pattern(), crafts));
    }

    @Override
    protected int consumed(final int input) {
        return input == 2 ? 0 : 1; // the pattern can be used again
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        final String identifier = this.identifier(item);
        return switch (slot) {
            case 0 -> "minecraft:banner".equals(identifier);
            case 1 -> dye(identifier) != null;
            default -> identifier != null && identifier.endsWith("_banner_pattern");
        };
    }

    private static DyeColor dye(final String identifier) {
        for (DyeColor color : DyeColor.values()) {
            if (("minecraft:" + color.name().toLowerCase(java.util.Locale.ROOT) + "_dye").equals(identifier)) {
                return color;
            }
        }
        return null;
    }

}
