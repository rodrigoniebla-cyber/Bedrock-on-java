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

import java.util.Set;
import java.io.IOException;
import team.unnamed.mocha.runtime.value.Value;
import team.unnamed.mocha.runtime.value.MutableObjectBinding;
import team.unnamed.mocha.runtime.Scope;
import net.raphimc.viabedrock.protocol.rewriter.item.ItemTags;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.api.util.MoLangEngine;
import com.viaversion.viaversion.util.Key;
import com.viaversion.nbt.tag.StringTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.nbt.tag.ListTag;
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
    private int materialsUsed;

    public AnvilContainer(final UserConnection user, final byte containerId, final TextComponent title,
                          final BlockPosition position) {
        super(user, containerId, ContainerType.ANVIL, title, position, 3, "anvil");
    }

    public void rename(final String name) {
        this.rename = name;
        PacketFactory.sendJavaContainerSetSlot(this.user, this, 2);
    }

    @Override
    protected BedrockItem result() {
        return this.combine().item();
    }

    /** Java works out its own price, which isn't always the one on Bedrock. */
    public void sendJavaCost() {
        PacketFactory.sendJavaContainerSetData(this.user, this, 0, this.combine().cost());
    }

    private AnvilCombine.Result combine() {
        final BedrockItem input = this.getItem(0);
        final BedrockItem material = this.getItem(1);
        final String inputName = this.identifier(input);
        final String materialName = this.identifier(material);
        return AnvilCombine.combine(input, inputName, material, materialName, this.rename, this.repair(inputName, materialName));
    }

    private AnvilCombine.Repair repair(final String input, final String material) {
        if (input == null || material == null) {
            return AnvilCombine.Repair.NONE;
        }
        final ItemRewriter items = this.user.get(ItemRewriter.class);
        final Set<String> tags = ItemTags.of(material, items.components(material));
        if (!items.isCustom(input)) {
            final int durability = BedrockProtocol.MAPPINGS.maxDurability(input);
            final String repairs = AnvilCombine.repairMaterial(input);
            final boolean matches = repairs != null && (repairs.startsWith("#") ? tags.contains(repairs.substring(1)) : repairs.equals(material));
            return new AnvilCombine.Repair(durability, matches ? durability / 4 : 0);
        }
        return customRepair(items.components(input), material, tags);
    }

    static AnvilCombine.Repair customRepair(final CompoundTag components, final String material, final Set<String> materialTags) {
        if (components == null || !(components.get("minecraft:durability") instanceof CompoundTag component)
            || !(component.get("max_durability") instanceof NumberTag max)) {
            return AnvilCombine.Repair.NONE;
        }
        final int durability = max.asInt();
        final ListTag<CompoundTag> entries = components.get("minecraft:repairable") instanceof CompoundTag repairable
            ? repairable.getListTag("repair_items", CompoundTag.class) : null;
        if (entries != null) {
            for (final CompoundTag entry : entries) {
                final ListTag<CompoundTag> accepted = entry.getListTag("items", CompoundTag.class);
                if (accepted == null || accepted.stream().noneMatch(item -> item.get("name") instanceof StringTag name
                    ? Key.namespaced(name.getValue()).equals(material)
                    : item.get("tags") instanceof StringTag tags && ItemTags.matches(tags.getValue(), materialTags))) {
                    continue;
                }
                if (entry.get("repair_amount") instanceof NumberTag amount) {
                    return new AnvilCombine.Repair(durability, Math.max(0, amount.asInt()));
                }
                final String amount = entry.getString("repair_amount", "");
                if (!amount.contains("context.other")) { // that is the same item again
                    return new AnvilCombine.Repair(durability, repairAmount(amount, durability));
                }
            }
        }
        return new AnvilCombine.Repair(durability, 0);
    }

    @SuppressWarnings("UnstableApiUsage")
    private static int repairAmount(final String expression, final int durability) {
        final MutableObjectBinding query = new MutableObjectBinding();
        query.set("max_durability", Value.of((double) durability));
        final Scope scope = Scope.create();
        scope.set("query", query);
        scope.set("q", query);
        try {
            return (int) Math.max(0, MoLangEngine.eval(scope, expression).getAsNumber());
        } catch (final IOException | RuntimeException e) {
            return 0;
        }
    }

    @Override
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        this.materialsUsed = this.combine().used(); // the slots are emptied one after the other
        final String newName = displayName(result);
        // The rename and consume actions already fully describe the craft, so the result item doesn't need to be echoed back
        return List.of(new InventoryStackRequest.CraftRecipeOptional(0, newName.equals(displayName(this.getItem(0))) ? null : newName));
    }

    @Override
    protected int consumed(final int input) {
        return input == 0 ? this.getItem(0).amount() : this.materialsUsed;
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
