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
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryRequestTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;
import java.util.stream.IntStream;

/** Java servers put loose items back when a screen closes. On Bedrock that is up to the client. */
public final class ItemReturns {

    /** The cursor, and the crafting grids of the inventory and the crafting table. */
    private static final int[] LOOSE_HUD_SLOTS = IntStream.concat(IntStream.of(0), IntStream.rangeClosed(28, 40)).toArray();

    private ItemReturns() {
    }

    public static boolean hasLooseItems(final UserConnection user) {
        final Container hud = user.get(InventoryTracker.class).getHudContainer();
        return Arrays.stream(LOOSE_HUD_SLOTS).anyMatch(slot -> !hud.getItem(slot).isEmpty());
    }

    public static void returnLooseItems(final UserConnection user) {
        send(user, user.get(InventoryTracker.class).getHudContainer(), LOOSE_HUD_SLOTS);
    }

    static void send(final UserConnection user, final Container from, final int[] sources) {
        if (Arrays.stream(sources).allMatch(slot -> from.getItem(slot).isEmpty())) {
            return;
        }
        final Container inventory = user.get(InventoryTracker.class).getInventoryContainer();
        final ItemRewriter items = user.get(ItemRewriter.class);
        final Map<Container, BedrockItem[]> snapshots = new IdentityHashMap<>();
        user.get(InventoryRequestTracker.class).send(requestId -> {
            snapshots.put(from, from.getItems());
            snapshots.put(inventory, inventory.getItems());
            final List<InventoryStackRequest.Action> actions = new ArrayList<>();
            for (int source : sources) {
                BedrockItem item = from.getItem(source);
                // Fill matching stacks first, then empty slots.
                for (int pass = 0; pass < 2; pass++) {
                    for (int slot = 0; slot < inventory.size() && !item.isEmpty(); slot++) {
                        final BedrockItem target = inventory.getItem(slot);
                        if (pass == 0 ? target.isEmpty() || target.isDifferent(item) : !target.isEmpty()) {
                            continue;
                        }
                        final int count = Math.min(item.amount(), items.maxStackSize(item) - (target.isEmpty() ? 0 : target.amount()));
                        if (count <= 0) {
                            continue;
                        }
                        actions.add(new InventoryStackRequest.Place(count, requestSlot(from, source, item), requestSlot(inventory, slot, target)));
                        final BedrockItem moved = target.isEmpty() ? item.copy() : target.copy();
                        moved.setAmount(count + (target.isEmpty() ? 0 : target.amount()));
                        moved.setNetId(requestId);
                        inventory.setPredictedItem(slot, moved);
                        BedrockItem remaining = BedrockItem.empty();
                        if (item.amount() > count) {
                            remaining = item.copy();
                            remaining.setAmount(item.amount() - count);
                            remaining.setNetId(requestId);
                        }
                        item = remaining;
                        from.setPredictedItem(source, item);
                    }
                }
                if (!item.isEmpty()) { // the inventory is full
                    actions.add(new InventoryStackRequest.Drop(item.amount(), requestSlot(from, source, item), false));
                    from.setPredictedItem(source, BedrockItem.empty());
                }
            }
            return actions;
        }, snapshots);
    }

    static InventoryStackRequest.Slot requestSlot(final Container container, final int slot, final BedrockItem item) {
        return new InventoryStackRequest.Slot(
            container.getFullContainerName(slot), container.stackRequestSlot(slot), item.netId() != null ? item.netId() : 0
        );
    }

}
