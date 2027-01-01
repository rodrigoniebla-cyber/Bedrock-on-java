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

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.viaversion.api.minecraft.Holder;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.minecraft.SoundEvent;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.data.AttributeModifiers1_21;
import com.viaversion.viaversion.api.minecraft.item.data.Equippable;
import com.viaversion.viaversion.api.minecraft.item.data.FoodProperties1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.ToolProperties;
import com.viaversion.viaversion.api.minecraft.item.data.ToolRule;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.Consumable1_21_2;
import com.viaversion.viaversion.api.minecraft.item.data.consumable.ConsumeEffect;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.generated.java.Attributes;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/**
 * Java only lets players eat, wear or draw an item if it knows that the item can do that.
 */
public final class CustomItemComponents {

    private static final int BOW_ANIMATION = 4;
    // Java slot ids by Bedrock slot
    private static final Map<String, Integer> SLOTS = Map.of("slot.armor.feet", 1, "slot.armor.legs", 2, "slot.armor.chest", 3, "slot.armor.head", 4,
        "slot.weapon.offhand", 5);
    private static final Map<String, String> TOOL_TAGS = new LinkedHashMap<>();

    static {
        for (final String tag : List.of("stone", "metal", "rock", "minecraft:is_pickaxe_item_destructible")) {
            TOOL_TAGS.put(tag, "minecraft:mineable/pickaxe");
        }
        for (final String tag : List.of("wood", "log", "pumpkin", "minecraft:is_axe_item_destructible")) {
            TOOL_TAGS.put(tag, "minecraft:mineable/axe");
        }
        for (final String tag : List.of("dirt", "sand", "gravel", "grass", "snow", "minecraft:is_shovel_item_destructible")) {
            TOOL_TAGS.put(tag, "minecraft:mineable/shovel");
        }
        TOOL_TAGS.put("minecraft:is_hoe_item_destructible", "minecraft:mineable/hoe");
    }

    private CustomItemComponents() {
    }

    /**
     * @param components the components from the item registry or null
     * @param armorModel the Java equipment model that shows the item on a player or null
     */
    public static void apply(final StructuredDataContainer data, final CompoundTag components, final int maxStackSize, final String armorModel) {
        final CompoundTag durability = components != null ? components.getCompoundTag("minecraft:durability") : null;
        final int maxDamage = durability != null ? (int) number(durability, "max_durability", 0) : 0;
        if (maxDamage > 0) {
            // Java doesn't allow stacks of items that can break
            data.set(StructuredDataKey.MAX_STACK_SIZE, 1);
            data.set(StructuredDataKey.MAX_DAMAGE, maxDamage);
            data.set(StructuredDataKey.DAMAGE, 0);
        } else {
            data.set(StructuredDataKey.MAX_STACK_SIZE, Math.max(1, Math.min(99, maxStackSize)));
        }
        if (components == null) {
            return;
        }

        final CompoundTag properties = components.getCompoundTag("item_properties");
        if (properties != null && properties.getByte("foil", (byte) 0) != 0) {
            data.set(StructuredDataKey.ENCHANTMENT_GLINT_OVERRIDE, true);
        }
        use(data, components, properties);
        wear(data, components.getCompoundTag("minecraft:wearable"), armorModel);
        dig(data, components.getCompoundTag("minecraft:digger"));
    }

    private static void use(final StructuredDataContainer data, final CompoundTag components, final CompoundTag properties) {
        final CompoundTag food = components.getCompoundTag("minecraft:food");
        final int ticks = properties != null ? (int) number(properties, "use_duration", 0) : 0;
        if (food != null) {
            final int nutrition = (int) number(food, "nutrition", 0);
            final float saturation = (float) (nutrition * number(food, "saturation_modifier", 0.6) * 2);
            data.set(StructuredDataKey.FOOD1_21_2, new FoodProperties1_21_2(nutrition, saturation, number(food, "can_always_eat", 0) != 0));
        } else if (ticks <= 0) {
            return;
        }
        int animation = properties != null ? (int) number(properties, "use_animation", 0) : 0;
        if (animation < 0 || animation > BOW_ANIMATION) {
            animation = 0;
        }
        if (animation == 0) {
            animation = food != null ? 1 : components.contains("minecraft:shooter") ? BOW_ANIMATION : 0;
        }
        final String sound = animation == 2 ? "minecraft:entity.generic.drink" : "minecraft:entity.generic.eat";
        data.set(StructuredDataKey.CONSUMABLE26_4, new Consumable1_21_2((ticks > 0 ? ticks : 32) / 20F, animation, sound(sound), food != null && animation == 1, new ConsumeEffect[0]));
    }

    private static void wear(final StructuredDataContainer data, final CompoundTag wearable, final String armorModel) {
        final Integer slot = wearable != null ? SLOTS.get(wearable.getString("slot", "")) : null;
        if (slot != null) {
            data.set(StructuredDataKey.EQUIPPABLE26_4, new Equippable(slot, sound("minecraft:item.armor.equip_generic"), slot == 5 ? null : armorModel, null, null,
                true, true, true, false, false, sound("minecraft:item.shears.snip")));
            final double protection = number(wearable, "protection", 0);
            if (protection > 0 && slot < 5) {
                // The Java slot groups have the same order but start at 4 for the feet
                data.set(StructuredDataKey.ATTRIBUTE_MODIFIERS1_21_6, new AttributeModifiers1_21(new AttributeModifiers1_21.AttributeModifier[]{
                    new AttributeModifiers1_21.AttributeModifier(BedrockProtocol.MAPPINGS.getJavaEntityAttributes().get(Attributes.ARMOR), new AttributeModifiers1_21.ModifierData("viabedrock:armor_" + slot, protection, 0), slot + 3)
                }));
            }
        }
    }

    private static void dig(final StructuredDataContainer data, final CompoundTag digger) {
        final ListTag<CompoundTag> speeds = digger != null ? digger.getListTag("destroy_speeds", CompoundTag.class) : null;
        if (speeds == null) {
            return;
        }
        final List<ToolRule> rules = new ArrayList<>();
        for (final CompoundTag entry : speeds) {
            final CompoundTag block = entry.getCompoundTag("block");
            final float speed = (float) number(entry, "speed", 1);
            if (block == null || speed <= 0) {
                continue;
            }
            final Integer id = BedrockProtocol.MAPPINGS.getJavaBlocks().get(block.getString("name", "").replace("minecraft:web", "minecraft:cobweb"));
            if (id != null) {
                rules.add(new ToolRule(HolderSet.of(new int[]{id}), speed, true));
            }
            for (final String tag : javaTags(block.getString("tags", ""))) {
                rules.add(new ToolRule(HolderSet.of(tag), speed, true));
            }
        }
        if (!rules.isEmpty()) {
            data.set(StructuredDataKey.TOOL1_21_5, new ToolProperties(rules.toArray(new ToolRule[0]), 1F, 1, true));
        }
    }

    /** Bedrock asks for blocks with an expression like q.any_tag('stone', 'metal'). */
    static List<String> javaTags(final String expression) {
        return TOOL_TAGS.entrySet().stream().filter(entry -> expression.contains('\'' + entry.getKey() + '\'')).map(Map.Entry::getValue).distinct().toList();
    }

    private static Holder<SoundEvent> sound(final String name) {
        final Integer id = BedrockProtocol.MAPPINGS.getJavaSounds().get(name);
        return id != null ? Holder.of(id.intValue()) : Holder.of(new SoundEvent(name, null));
    }

    private static double number(final CompoundTag tag, final String name, final double fallback) {
        return tag.get(name) instanceof NumberTag number ? number.asDouble() : fallback;
    }

}
