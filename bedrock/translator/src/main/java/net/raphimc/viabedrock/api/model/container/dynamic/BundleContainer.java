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
package net.raphimc.viabedrock.api.model.container.dynamic;

import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.util.Pair;
import net.raphimc.viabedrock.api.model.container.Container;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerID;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.FullContainerName;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.storage.InventoryTracker;

import java.util.ArrayList;
import java.util.List;

public class BundleContainer extends Container {

    private final FullContainerName containerName;

    public BundleContainer(final UserConnection user, final FullContainerName containerName) {
        super(user, (byte) ContainerID.CONTAINER_ID_REGISTRY.getValue(), ContainerType.NONE, null, null, 64);
        this.containerName = containerName;
    }

    @Override
    public boolean setItem(final int slot, final BedrockItem item) {
        return super.setItem(slot, item) && this.findHoldingContainer() != null;
    }

    @Override
    public boolean setItems(BedrockItem[] items) {
        if (items.length != this.size()) {
            final BedrockItem[] newItems = this.getItems();
            System.arraycopy(items, 0, newItems, 0, Math.min(items.length, newItems.length));
            items = newItems;
        }
        return super.setItems(items) && this.findHoldingContainer() != null;
    }

    @Override
    public FullContainerName getFullContainerName(final int slot) {
        return this.containerName;
    }

    /** @return the container which has the bundle in it or null if it is gone */
    public Container holder() {
        final Pair<Container, Integer> holdingContainer = this.findHoldingContainer();
        return holdingContainer != null ? holdingContainer.key() : null;
    }

    public int holderSlot() {
        final Pair<Container, Integer> holdingContainer = this.findHoldingContainer();
        return holdingContainer != null ? holdingContainer.value() : -1;
    }

    /** The slots with items in Java's order: the newest one is the last on Bedrock and the first on Java. */
    public List<Integer> usedSlots() {
        final List<Integer> slots = new ArrayList<>();
        for (int slot = this.size() - 1; slot >= 0; slot--) {
            if (!this.getItem(slot).isEmpty()) {
                slots.add(slot);
            }
        }
        return slots;
    }

    public Item[] getJavaBundleItems() {
        return this.usedSlots().stream().map(this::getJavaItem).toArray(Item[]::new);
    }

    private Pair<Container, Integer> findHoldingContainer() {
        final InventoryTracker inventoryTracker = this.user.get(InventoryTracker.class);

        int slot = this.findBundleInContainer(inventoryTracker.getInventoryContainer());
        if (slot != -1) {
            return new Pair<>(inventoryTracker.getInventoryContainer(), slot);
        }

        slot = this.findBundleInContainer(inventoryTracker.getCurrentContainer());
        if (slot != -1) {
            return new Pair<>(inventoryTracker.getCurrentContainer(), slot);
        }

        slot = this.findBundleInContainer(inventoryTracker.getOffhandContainer());
        if (slot != -1) {
            return new Pair<>(inventoryTracker.getOffhandContainer(), slot);
        }

        slot = this.findBundleInContainer(inventoryTracker.getArmorContainer());
        if (slot != -1) {
            return new Pair<>(inventoryTracker.getArmorContainer(), slot);
        }

        slot = this.findBundleInContainer(inventoryTracker.getHudContainer());
        if (slot != -1) {
            return new Pair<>(inventoryTracker.getHudContainer(), slot);
        }

        return null;
    }

    private int findBundleInContainer(final Container container) {
        if (container == null) {
            return -1;
        }

        final ItemRewriter itemRewriter = this.user.get(ItemRewriter.class);

        final BedrockItem[] items = container.getItems();
        for (int i = 0; i < items.length; i++) {
            final BedrockItem item = items[i];
            final Integer bundleId = itemRewriter.bundleId(item);
            if (bundleId != null && bundleId.equals(this.containerName.dynamicId())) {
                return i;
            }
        }

        return -1;
    }

}
