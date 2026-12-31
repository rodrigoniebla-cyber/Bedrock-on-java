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
import com.viaversion.nbt.tag.NumberTag;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Enchant_Type;
import net.raphimc.viabedrock.protocol.model.BedrockItem;

/** Works out what a grindstone gives, which Bedrock only says after the item was taken. */
public final class Grindstone {

    private Grindstone() {
    }

    public static BedrockItem combine(final BedrockItem first, final BedrockItem second, final String identifier) {
        if (first.isEmpty() && second.isEmpty()) {
            return BedrockItem.empty();
        }
        if (first.isEmpty() || second.isEmpty()) {
            final BedrockItem item = first.isEmpty() ? second : first;
            return isEnchanted(item) ? withoutEnchantments(item) : BedrockItem.empty();
        }
        final int durability = durability(identifier);
        if (first.identifier() != second.identifier() || first.amount() != 1 || second.amount() != 1 || durability == 0) {
            return BedrockItem.empty();
        }
        final BedrockItem result = withoutEnchantments(first);
        final CompoundTag tag = result.tag() != null ? result.tag() : new CompoundTag();
        final int left = durability - damage(first) + durability - damage(second) + durability * 5 / 100;
        tag.putInt("Damage", Math.max(0, durability - left));
        result.setTag(tag);
        return result;
    }

    /** Curses stay, as on both editions. */
    private static BedrockItem withoutEnchantments(final BedrockItem item) {
        final BedrockItem result = item.copy();
        if (item.tag() == null) {
            return result;
        }
        final CompoundTag tag = item.tag().copy();
        tag.remove("RepairCost");
        if (tag.get("ench") instanceof ListTag<?> enchantments) {
            final ListTag<CompoundTag> curses = new ListTag<>(CompoundTag.class);
            for (Object entry : enchantments) {
                if (isCurse((CompoundTag) entry)) {
                    curses.add(((CompoundTag) entry).copy());
                }
            }
            if (curses.isEmpty()) {
                tag.remove("ench");
            } else {
                tag.put("ench", curses);
            }
        }
        result.setTag(tag.isEmpty() ? null : tag);
        return result;
    }

    public static boolean isEnchanted(final BedrockItem item) {
        if (item.tag() == null || !(item.tag().get("ench") instanceof ListTag<?> enchantments)) {
            return false;
        }
        for (Object entry : enchantments) {
            if (!isCurse((CompoundTag) entry)) {
                return true;
            }
        }
        return false;
    }

    private static boolean isCurse(final CompoundTag enchantment) {
        final Enchant_Type type = enchantment.get("id") instanceof NumberTag id ? Enchant_Type.getByValue(id.asInt()) : null;
        return type == Enchant_Type.CurseOfBinding || type == Enchant_Type.CurseOfVanishing;
    }

    private static int damage(final BedrockItem item) {
        return item.tag() != null && item.tag().get("Damage") instanceof NumberTag damage ? damage.asInt() : 0;
    }

    /** @return how much Bedrock lets the item wear, or 0 if it never breaks */
    public static int durability(final String identifier) {
        if (identifier == null) {
            return 0;
        }
        final String item = identifier.substring(identifier.indexOf(':') + 1);
        final int split = item.indexOf('_');
        final String material = split == -1 ? "" : item.substring(0, split);
        final int slot = switch (split == -1 ? "" : item.substring(split + 1)) {
            case "helmet" -> 11;
            case "chestplate" -> 16;
            case "leggings" -> 15;
            case "boots" -> 13;
            default -> 0;
        };
        if (slot != 0) {
            return slot * switch (material) {
                case "leather" -> 5;
                case "golden" -> 7;
                case "copper" -> 11;
                case "chainmail", "iron" -> 15;
                case "turtle" -> 25;
                case "diamond" -> 33;
                case "netherite" -> 37;
                default -> 0;
            };
        }
        return switch (item) {
            case "bow", "fishing_rod" -> 384;
            case "crossbow" -> 464;
            case "trident" -> 250;
            case "shears" -> 238;
            case "elytra" -> 432;
            case "shield" -> 336;
            case "mace" -> 500;
            case "brush", "flint_and_steel" -> 64;
            case "carrot_on_a_stick" -> 25;
            case "warped_fungus_on_a_stick" -> 100;
            default -> item.endsWith("_sword") || item.endsWith("_axe") || item.endsWith("_pickaxe") || item.endsWith("_shovel")
                || item.endsWith("_hoe") || item.endsWith("_spear") ? switch (material) {
                    case "wooden" -> 59;
                    case "stone" -> 131;
                    case "copper" -> 190;
                    case "iron" -> 250;
                    case "golden" -> 32;
                    case "diamond" -> 1561;
                    case "netherite" -> 2031;
                    default -> 0;
                } : 0;
        };
    }

}
