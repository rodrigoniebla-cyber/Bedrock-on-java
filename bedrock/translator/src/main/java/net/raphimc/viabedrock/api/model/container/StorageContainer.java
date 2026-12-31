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
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;

/** Hoppers, dispensers, droppers, chest boats and hopper minecarts. They only store items and have the same slots on both editions. */
public final class StorageContainer extends Container {

    /** @param position null for a vehicle, which can move */
    public StorageContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position) {
        super(user, containerId, type, title, position, size(type), CustomBlockTags.HOPPER, CustomBlockTags.DISPENSER, CustomBlockTags.DROPPER);
    }

    public static int size(final ContainerType type) {
        return switch (type) {
            case HOPPER, MINECART_HOPPER -> 5;
            case DISPENSER, DROPPER -> 9;
            case CHEST_BOAT -> 27;
            default -> throw new IllegalArgumentException("Not a storage container: " + type);
        };
    }

}
