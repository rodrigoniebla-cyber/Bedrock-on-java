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
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import net.raphimc.viabedrock.api.chunk.BedrockBlockEntity;
import net.raphimc.viabedrock.api.model.BlockState;
import net.raphimc.viabedrock.api.util.PacketFactory;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.storage.ChunkTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryRequestTracker;

public final class BeaconContainer extends StationContainer {

    private static final int MAX_LEVELS = 4;
    private static final Set<String> BASE = Set.of("iron_block", "gold_block", "diamond_block", "emerald_block", "netherite_block");
    private static final Set<String> PAYMENT = Set.of("minecraft:iron_ingot", "minecraft:gold_ingot", "minecraft:diamond",
        "minecraft:emerald", "minecraft:netherite_ingot");

    public BeaconContainer(final UserConnection user, final byte containerId, final TextComponent title, final BlockPosition position) {
        super(user, containerId, ContainerType.BEACON, title, position, "beacon", new int[]{27}, ContainerEnumName.BeaconPaymentContainer);
    }

    /** Bedrock's client counts the layers itself, but Java waits to be told. */
    public void sendJavaData() {
        PacketFactory.sendJavaContainerSetData(this.user, this, 0, this.levels());
        final BedrockBlockEntity beacon = this.user.get(ChunkTracker.class).getBlockEntity(this.position());
        PacketFactory.sendJavaContainerSetData(this.user, this, 1, javaEffect(beacon, "primary"));
        PacketFactory.sendJavaContainerSetData(this.user, this, 2, javaEffect(beacon, "secondary"));
    }

    private int levels() {
        final ChunkTracker chunks = this.user.get(ChunkTracker.class);
        for (int level = 1; level <= MAX_LEVELS; level++) {
            for (int x = -level; x <= level; x++) {
                for (int z = -level; z <= level; z++) {
                    final int state = chunks.getJavaBlockState(new BlockPosition(this.position().x() + x, this.position().y() - level, this.position().z() + z));
                    final BlockState block = BedrockProtocol.MAPPINGS.getJavaBlockStates().inverse().get(state);
                    if (block == null || !BASE.contains(block.identifier())) {
                        return level - 1;
                    }
                }
            }
        }
        return MAX_LEVELS;
    }

    private static int javaEffect(final BedrockBlockEntity beacon, final String name) {
        if (beacon == null || !(beacon.tag().get(name) instanceof NumberTag effect) || effect.asInt() == 0) {
            return 0;
        }
        final String identifier = BedrockProtocol.MAPPINGS.getBedrockEffects().inverse().get(effect.asInt());
        final Integer javaId = identifier == null ? null
            : BedrockProtocol.MAPPINGS.getJavaEffects().get(BedrockProtocol.MAPPINGS.getBedrockToJavaEffects().get(identifier));
        return javaId == null ? 0 : javaId + 1;
    }

    private static int bedrockEffect(final Integer javaId) {
        final String identifier = javaId == null ? null : BedrockProtocol.MAPPINGS.getJavaEffects().inverse().get(javaId);
        if (identifier != null) {
            for (Map.Entry<String, String> effect : BedrockProtocol.MAPPINGS.getBedrockToJavaEffects().entrySet()) {
                if (effect.getValue().equals(identifier)) {
                    return BedrockProtocol.MAPPINGS.getBedrockEffects().get(effect.getKey());
                }
            }
        }
        return 0;
    }

    /** @param primary the Java id of the effect or null, like the secondary effect */
    public boolean activate(final Integer primary, final Integer secondary) {
        final BedrockItem payment = this.getItem(0);
        if (payment.isEmpty() || bedrockEffect(primary) == 0) {
            return false;
        }
        final Map<Container, BedrockItem[]> snapshots = new IdentityHashMap<>();
        return this.user.get(InventoryRequestTracker.class).send(requestId -> {
            snapshots.put(this, this.getItems());
            this.setPredictedItem(0, BedrockItem.empty());
            return List.of(new InventoryStackRequest.BeaconPayment(bedrockEffect(primary), bedrockEffect(secondary)),
                new InventoryStackRequest.Destroy(1, this.requestSlot(this, 0, payment)));
        }, snapshots);
    }

    @Override
    protected boolean accepts(final int slot, final BedrockItem item) {
        return PAYMENT.contains(this.identifier(item));
    }

    @Override
    protected int slotLimit(final int slot) {
        return 1;
    }

}
