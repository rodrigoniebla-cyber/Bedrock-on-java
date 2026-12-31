/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.protocol.data;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.IntArrayTag;
import net.raphimc.viabedrock.protocol.BedrockProtocol;

import java.util.ArrayList;
import java.util.List;

/** Banner patterns, which Java numbers by registry and Bedrock names by a short code. */
public final class BannerPatterns {

    private static final String REGISTRY = "minecraft:banner_pattern";
    private static final String ITEM_SUFFIX = "_banner_pattern";

    private BannerPatterns() {
    }

    /**
     * @param patternItem the Bedrock pattern item in the loom, or null if there is none
     * @return the Bedrock codes in the order of the buttons Java shows
     */
    public static List<String> selectable(final String patternItem) {
        String tag = "minecraft:no_item_required";
        if (patternItem != null) {
            if (!patternItem.startsWith("minecraft:") || !patternItem.endsWith(ITEM_SUFFIX)) {
                return List.of();
            }
            tag = "minecraft:pattern_item/" + patternItem.substring("minecraft:".length(), patternItem.length() - ITEM_SUFFIX.length());
        }
        if (!(BedrockProtocol.MAPPINGS.getJavaTags().getCompoundTag(REGISTRY).get(tag) instanceof IntArrayTag ids)) {
            return List.of();
        }
        final List<String> names = names();
        final List<String> patterns = new ArrayList<>();
        for (int id : ids.getValue()) {
            patterns.add(BedrockProtocol.MAPPINGS.getBedrockToJavaBannerPatterns().inverse().get(names.get(id)));
        }
        return patterns;
    }

    /** @return the Java network id or -1 */
    public static int javaId(final String bedrockPattern) {
        final String name = BedrockProtocol.MAPPINGS.getBedrockToJavaBannerPatterns().get(bedrockPattern);
        return name == null ? -1 : names().indexOf(name);
    }

    private static List<String> names() {
        return List.copyOf(((CompoundTag) BedrockProtocol.MAPPINGS.getJavaRegistries().get(REGISTRY)).keySet());
    }

}
