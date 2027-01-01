/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.protocol.rewriter;

import com.viaversion.nbt.tag.ByteArrayTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataContainer;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantable;
import com.viaversion.viaversion.api.minecraft.item.data.FireworkExplosion;
import com.viaversion.viaversion.api.minecraft.item.data.SuspiciousStewEffect;
import net.raphimc.viabedrock.protocol.data.BedrockMappingData;

import java.util.Arrays;

public final class ItemVariants {

    // The Bedrock creative catalog orders dyes from ink sac to bone meal.
    // Java's firework colors, which it knows by name, in the order of Bedrock's dyes
    private static final int[] DYES = {
        0x1E1B1B, 0xB3312C, 0x3B511A, 0x51301A, 0x253192, 0x7B2FBE, 0x287697, 0xABABAB,
        0x434343, 0xD88198, 0x41CD34, 0xDECF2A, 0x6689D3, 0xC354CD, 0xEB8844, 0xF0F0F0
    };

    // Bedrock flower metadata and effect durations in ticks.
    private static final Stew[] STEWS = {
        new Stew("night_vision", 100), new Stew("jump_boost", 100), new Stew("weakness", 140),
        new Stew("blindness", 140), new Stew("poison", 220), new Stew("saturation", 6),
        new Stew("saturation", 6), new Stew("fire_resistance", 60), new Stew("regeneration", 140),
        new Stew("wither", 140), new Stew("night_vision", 100), new Stew("blindness", 140),
        new Stew("nausea", 140)
    };

    private ItemVariants() {
    }

    public static boolean supports(final String identifier, final int meta) {
        return meta >= 0 && switch (identifier) {
            case "minecraft:firework_star" -> meta < DYES.length;
            case "minecraft:suspicious_stew" -> meta < STEWS.length;
            case "minecraft:ominous_bottle" -> meta <= 4;
            default -> false;
        };
    }

    static void apply(final StructuredDataContainer data, final String identifier, final int meta,
                      final CompoundTag tag, final BedrockMappingData mappings) {
        if (identifier.equals("minecraft:carrot_on_a_stick") || identifier.equals("minecraft:warped_fungus_on_a_stick")) {
            data.set(StructuredDataKey.ENCHANTABLE, new Enchantable(1)); // Java clears the offers of an enchanting table otherwise
        }
        if (!supports(identifier, meta)) {
            return;
        }
        switch (identifier) {
            case "minecraft:ominous_bottle" -> data.set(StructuredDataKey.OMINOUS_BOTTLE_AMPLIFIER, meta);
            case "minecraft:suspicious_stew" -> {
                final Stew stew = STEWS[meta];
                final int id = mappings.getJavaEffects().get("minecraft:" + stew.effect());
                data.set(StructuredDataKey.SUSPICIOUS_STEW_EFFECTS, new SuspiciousStewEffect[]{new SuspiciousStewEffect(id, stew.ticks())});
            }
            case "minecraft:firework_star" -> data.set(StructuredDataKey.FIREWORK_EXPLOSION, explosion(meta, tag));
        }
    }

    public static FireworkExplosion explosion(final int meta, final CompoundTag tag) {
        final CompoundTag star = tag != null ? tag.getCompoundTag("FireworksItem") : null;
        if (star == null) {
            return new FireworkExplosion(0, new int[]{DYES[meta]}, new int[0], false, false);
        }
        return explosion(star, meta);
    }

    static FireworkExplosion explosion(final CompoundTag star, final int meta) {
        final int[] colors = colors(star.getByteArrayTag("FireworkColor"));
        final int shape = star.getByte("FireworkType");
        return new FireworkExplosion(shape >= 0 && shape <= 4 ? shape : 0,
            colors.length == 0 ? new int[]{DYES[meta]} : colors, colors(star.getByteArrayTag("FireworkFade")),
            star.getBoolean("FireworkTrail"), star.getBoolean("FireworkFlicker"));
    }

    private static int[] colors(final ByteArrayTag dyes) {
        if (dyes == null) {
            return new int[0];
        }
        final byte[] values = dyes.getValue();
        final int[] colors = new int[Math.min(values.length, 256)];
        int size = 0;
        for (int i = 0; i < colors.length; i++) {
            if (values[i] >= 0 && values[i] < DYES.length) {
                colors[size++] = DYES[values[i]];
            }
        }
        return Arrays.copyOf(colors, size);
    }

    private record Stew(String effect, int ticks) {
    }

}
