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

import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Types;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.ServerboundBedrockPackets;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeStorage;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

public final class CrafterContainer extends Container {

    private static final int SLOTS = 9;
    private static final int[] GRID = {0, 1, 2, 3, 4, 5, 6, 7, 8};
    /** Java puts the preview behind the player's inventory. */
    private static final int JAVA_RESULT_SLOT = SLOTS + 36;

    private int disabledSlots;

    public CrafterContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.CRAFTER, title, position, SLOTS, "crafter");
    }

    public void sendJavaData() {
        final BedrockBlockEntity crafter = this.user.get(ChunkTracker.class).getBlockEntity(this.position());
        if (crafter != null && crafter.tag().get("disabled_slots") instanceof NumberTag disabled) {
            this.disabledSlots = disabled.asInt();
        }
        for (int slot = 0; slot < SLOTS; slot++) {
            PacketFactory.sendJavaContainerSetData(this.user, this, slot, this.isDisabled(slot) ? 1 : 0);
        }
    }

    public void sendJavaPreview() {
        final CraftingRecipeStorage.Match match = this.user.get(CraftingRecipeStorage.class).find(this.getItems(), GRID, 3, this.craftingStations());
        final PacketWrapper setSlot = PacketWrapper.create(ClientboundPackets26_4.CONTAINER_SET_SLOT, this.user);
        setSlot.write(Types.VAR_INT, (int) this.javaContainerId()); // container id
        setSlot.write(Types.VAR_INT, 0); // revision
        setSlot.write(Types.SHORT, (short) JAVA_RESULT_SLOT); // slot
        setSlot.write(com.viaversion.viaversion.api.type.types.version.VersionedTypes.V26_4.item,
            this.user.get(ItemRewriter.class).javaItem(match == null ? BedrockItem.empty() : match.output())); // item
        setSlot.send(BedrockProtocol.class);
    }

    public void toggle(final int slot, final boolean enabled) {
        if (slot < 0 || slot >= SLOTS || !this.getItem(slot).isEmpty()) {
            return;
        }
        this.disabledSlots = enabled ? this.disabledSlots & ~(1 << slot) : this.disabledSlots | 1 << slot;
        final PacketWrapper toggle = PacketWrapper.create(ServerboundBedrockPackets.TOGGLE_CRAFTER_SLOT_REQUEST, this.user);
        toggle.write(BedrockTypes.INT_LE, this.position().x()); // x
        toggle.write(BedrockTypes.INT_LE, this.position().y()); // y
        toggle.write(BedrockTypes.INT_LE, this.position().z()); // z
        toggle.write(Types.BYTE, (byte) slot); // slot
        toggle.write(Types.BOOLEAN, !enabled); // disabled
        toggle.sendToServer(BedrockProtocol.class);
    }

    private boolean isDisabled(final int slot) {
        return (this.disabledSlots & 1 << slot) != 0;
    }

    @Override
    protected boolean mayPlace(final int slot, final BedrockItem item) {
        return !this.isDisabled(slot);
    }

    @Override
    public FullContainerName getFullContainerName(final int slot) {
        return new FullContainerName(ContainerEnumName.LevelEntityContainer, null);
    }

}
