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
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;

import java.util.List;
import java.util.Set;

/** Bedrock: ingredient, three bottles, fuel. Java: three bottles, ingredient, fuel. */
public final class BrewingStandContainer extends Container {

    /** Bedrock always brews for 20 seconds, but Java has to be told to draw the progress. */
    private static final int BREW_TICKS = 400;
    private static final int INGREDIENT = 0;
    private static final int FUEL = 4;
    private static final String FUEL_ITEM = "minecraft:blaze_powder";
    private static final Set<String> BOTTLES = Set.of("minecraft:potion", "minecraft:splash_potion", "minecraft:lingering_potion", "minecraft:glass_bottle");
    private static final Set<String> INGREDIENTS = Set.of(
        "minecraft:nether_wart", "minecraft:redstone", "minecraft:glowstone_dust", "minecraft:gunpowder", "minecraft:dragon_breath",
        "minecraft:sugar", "minecraft:rabbit_foot", "minecraft:glistering_melon_slice", "minecraft:spider_eye", "minecraft:pufferfish",
        "minecraft:magma_cream", "minecraft:golden_carrot", FUEL_ITEM, "minecraft:ghast_tear", "minecraft:turtle_helmet",
        "minecraft:phantom_membrane", "minecraft:fermented_spider_eye", "minecraft:breeze_rod", "minecraft:slime", "minecraft:stone", "minecraft:web"
    );

    public BrewingStandContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.BREWING_STAND, title, position, 5, CustomBlockTags.BREWING_STAND);
    }

    public static int toJavaSlot(final int slot) {
        return slot == INGREDIENT ? 3 : slot < FUEL ? slot - 1 : slot;
    }

    public static int toBedrockSlot(final int slot) {
        return slot == 3 ? INGREDIENT : slot < 3 ? slot + 1 : slot;
    }

    @Override
    public int javaSlot(final int slot) {
        return toJavaSlot(slot);
    }

    @Override
    public int bedrockSlot(final int slot) {
        return toBedrockSlot(slot);
    }

    @Override
    public Item[] getJavaItems() {
        final Item[] items = super.getJavaItems();
        return new Item[]{items[1], items[2], items[3], items[INGREDIENT], items[FUEL]};
    }

    @Override
    public FullContainerName getFullContainerName(final int slot) {
        return new FullContainerName(switch (slot) {
            case INGREDIENT -> ContainerEnumName.BrewingStandInputContainer;
            case FUEL -> ContainerEnumName.BrewingStandFuelContainer;
            default -> ContainerEnumName.BrewingStandResultContainer;
        }, null);
    }

    /** Bedrock: time, fuel, total fuel. Java: time, fuel, total time, total fuel. */
    public void sendJavaData(final int property, final int value) {
        if (property == 0) {
            PacketFactory.sendJavaContainerSetData(this.user, this, 2, BREW_TICKS);
        }
        if (property >= 0 && property <= 2) {
            PacketFactory.sendJavaContainerSetData(this.user, this, property == 2 ? 3 : property, value);
        }
    }

    /** Like on Java, blaze powder goes to the fuel first. */
    public List<Integer> quickMoveSlots() {
        return List.of(FUEL, INGREDIENT, 1, 2, 3);
    }

    @Override
    protected boolean mayPlace(final int slot, final BedrockItem item) {
        return accepts(slot, this.user.get(ItemRewriter.class).getItems().inverse().get(item.identifier()));
    }

    public static boolean accepts(final int slot, final String identifier) {
        if (identifier == null) {
            return false;
        }
        return switch (slot) {
            case INGREDIENT -> INGREDIENTS.contains(identifier);
            case FUEL -> FUEL_ITEM.equals(identifier);
            default -> BOTTLES.contains(identifier);
        };
    }

    @Override
    protected int slotLimit(final int slot) {
        return slot == INGREDIENT || slot == FUEL ? super.slotLimit(slot) : 1;
    }

}
