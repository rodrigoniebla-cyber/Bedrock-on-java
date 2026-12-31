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
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;

/** A block whose slots Bedrock addresses by a name and by their position in its player UI. */
abstract class StationContainer extends WorkstationContainer {

    private static final int CREATED_OUTPUT_SLOT = 50;

    private final ContainerEnumName[] names;
    private final int[] requestSlots;

    StationContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title, final BlockPosition position,
                     final String blockTag, final int[] requestSlots, final ContainerEnumName... names) {
        super(user, containerId, type, title, position, names.length, blockTag);
        this.requestSlots = requestSlots;
        this.names = names;
    }

    @Override
    protected final int inputs() {
        return this.requestSlots.length;
    }

    @Override
    protected final boolean mayPlace(final int slot, final BedrockItem item) {
        return slot < this.inputs() && !item.isEmpty() && this.accepts(slot, item);
    }

    protected abstract boolean accepts(int slot, BedrockItem item);

    @Override
    public final FullContainerName getFullContainerName(final int slot) {
        return new FullContainerName(this.names[slot], null);
    }

    @Override
    public final int stackRequestSlot(final int slot) {
        return slot < this.requestSlots.length ? this.requestSlots[slot] : CREATED_OUTPUT_SLOT;
    }

    @Override
    public final int stackResponseSlot(final int slot) {
        for (int i = 0; i < this.requestSlots.length; i++) {
            if (this.requestSlots[i] == slot) {
                return i;
            }
        }
        return -1;
    }

}
