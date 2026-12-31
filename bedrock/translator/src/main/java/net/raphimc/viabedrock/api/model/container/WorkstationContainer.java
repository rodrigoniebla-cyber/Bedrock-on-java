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

import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.data.enums.java.generated.ContainerInput;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerEnumName;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.BlockPosition;
import com.viaversion.viaversion.libs.mcstructs.text.TextComponent;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryRequestTracker;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.ArrayList;
import java.util.IdentityHashMap;
import java.util.List;
import java.util.Map;

/** A block with two input slots whose items belong to the player and are handed back when it closes. */
public abstract class WorkstationContainer extends Container {

    protected WorkstationContainer(final UserConnection user, final byte containerId, final ContainerType type, final TextComponent title,
                                   final BlockPosition position, final int size, final String... validBlockTags) {
        super(user, containerId, type, title, position, size, validBlockTags);
    }

    /** How many slots, counted from the first, the player can put items in. The result slot follows them. */
    protected int inputs() {
        return 2;
    }

    /** The result is never stored: Bedrock only creates it when the request is sent. */
    protected BedrockItem result() {
        return BedrockItem.empty();
    }

    /** What the server has to be told to make the result. */
    protected List<InventoryStackRequest.Action> craftActions(final BedrockItem result, final int crafts) {
        return List.of();
    }

    /** How many items of the input one craft uses up. */
    protected int consumed(final int input) {
        return 1;
    }

    /** How often a shift click may repeat the craft. */
    protected int maxCrafts() {
        return 1;
    }

    protected final String identifier(final BedrockItem item) {
        return item.isEmpty() ? null : this.user.get(ItemRewriter.class).getItems().inverse().get(item.identifier());
    }

    public final boolean usesName(final ContainerEnumName name) {
        for (int slot = 0; slot < this.size(); slot++) {
            if (this.getFullContainerName(slot).name() == name) {
                return true;
            }
        }
        return false;
    }

    @Override
    protected boolean mayPlace(final int slot, final BedrockItem item) {
        return slot < this.inputs();
    }

    @Override
    public Item getJavaItem(final int slot) {
        return slot == this.inputs() ? this.user.get(ItemRewriter.class).javaItem(this.result()) : super.getJavaItem(slot);
    }

    @Override
    public Item[] getJavaItems() {
        final Item[] items = super.getJavaItems();
        if (this.inputs() < items.length) {
            items[this.inputs()] = this.getJavaItem(this.inputs());
        }
        return items;
    }

    @Override
    public boolean handleClick(final int revision, final short slot, final byte button, final ContainerInput action) {
        if (slot != this.inputs() || slot >= this.size() || action == ContainerInput.QUICK_CRAFT) {
            return super.handleClick(revision, slot, button, action);
        }
        if (action != ContainerInput.PICKUP && action != ContainerInput.QUICK_MOVE) {
            return false;
        }
        final BedrockItem result = this.result();
        if (result.isEmpty()) {
            return false;
        }

        final InventoryTracker tracker = this.user.get(InventoryTracker.class);
        final Container destination = action == ContainerInput.QUICK_MOVE ? tracker.getInventoryContainer() : tracker.getHudContainer();
        final int stackSize = Math.min(64, this.user.get(ItemRewriter.class).maxStackSize(result));
        final int target = destinationSlot(destination, action == ContainerInput.QUICK_MOVE ? destination.size() : 1, result, stackSize);
        if (target == -1) {
            return false;
        }
        final BedrockItem existing = destination.getItem(target);
        final int existingAmount = existing.isEmpty() ? 0 : existing.amount();
        final int crafts = action == ContainerInput.QUICK_MOVE
            ? Math.max(1, Math.min(this.maxCrafts(), (stackSize - existingAmount) / result.amount())) : 1;
        final int amount = result.amount() * crafts;

        final Map<Container, BedrockItem[]> snapshots = new IdentityHashMap<>();
        return this.user.get(InventoryRequestTracker.class).send(requestId -> {
            snapshots.put(this, this.getItems());
            snapshots.put(destination, destination.getItems());

            final List<InventoryStackRequest.Action> actions = new ArrayList<>(this.craftActions(result, crafts));
            for (int input = 0; input < this.inputs(); input++) {
                final BedrockItem item = this.getItem(input);
                final int used = this.consumed(input) * crafts;
                if (item.isEmpty() || used == 0) {
                    continue;
                }
                actions.add(new InventoryStackRequest.Consume(used, this.requestSlot(this, input, item)));
                BedrockItem remaining = BedrockItem.empty();
                if (item.amount() > used) {
                    remaining = item.copy();
                    remaining.setAmount(item.amount() - used);
                    remaining.setNetId(requestId);
                }
                this.setPredictedItem(input, remaining);
            }
            actions.add(new InventoryStackRequest.Take(amount,
                new InventoryStackRequest.Slot(new FullContainerName(ContainerEnumName.CreatedOutputContainer, null), 50, requestId),
                this.requestSlot(destination, target, existing)));

            final BedrockItem moved = existing.isEmpty() ? result.copy() : existing.copy();
            moved.setAmount(existingAmount + amount);
            moved.setNetId(requestId);
            destination.setPredictedItem(target, moved);
            return actions;
        }, snapshots);
    }

    private static int destinationSlot(final Container destination, final int size, final BedrockItem result, final int stackSize) {
        int empty = -1;
        for (int slot = 0; slot < size; slot++) {
            final BedrockItem item = destination.getItem(slot);
            if (item.isEmpty()) {
                empty = empty == -1 ? slot : empty;
            } else if (!item.isDifferent(result) && item.amount() + result.amount() <= stackSize) {
                return slot;
            }
        }
        return empty;
    }

    /** Bedrock keeps the inputs until the client moves them back, so do that before closing. */
    public void returnInputs() {
        boolean empty = true;
        for (int input = 0; input < this.inputs(); input++) {
            empty &= this.getItem(input).isEmpty();
        }
        if (empty) {
            return;
        }
        final Container inventory = this.user.get(InventoryTracker.class).getInventoryContainer();
        final ItemRewriter items = this.user.get(ItemRewriter.class);
        final Map<Container, BedrockItem[]> snapshots = new IdentityHashMap<>();
        this.user.get(InventoryRequestTracker.class).send(requestId -> {
            snapshots.put(this, this.getItems());
            snapshots.put(inventory, inventory.getItems());
            final List<InventoryStackRequest.Action> actions = new ArrayList<>();
            for (int source = 0; source < this.inputs(); source++) {
                BedrockItem item = this.getItem(source);
                // Fill matching stacks first, then empty slots. A full inventory leaves the rest in the block.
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
                        actions.add(new InventoryStackRequest.Place(count,
                            this.requestSlot(this, source, item), this.requestSlot(inventory, slot, target)));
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
                        this.setPredictedItem(source, item);
                    }
                }
            }
            return actions;
        }, snapshots);
    }

    protected final InventoryStackRequest.Slot requestSlot(final Container container, final int slot, final BedrockItem item) {
        return new InventoryStackRequest.Slot(
            container.getFullContainerName(slot), container.stackRequestSlot(slot), item.netId() != null ? item.netId() : 0
        );
    }

}
