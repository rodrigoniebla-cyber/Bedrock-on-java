package net.raphimc.viabedrock.api.model.container;

import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.ContainerType;
import net.raphimc.viabedrock.protocol.packet.InventoryPackets;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class StorageScreensTest {

    @Test
    void brewingStandSlotsMatchInBothDirections() {
        final int[] java = {3, 0, 1, 2, 4};
        for (int slot = 0; slot < java.length; slot++) {
            assertEquals(java[slot], BrewingStandContainer.toJavaSlot(slot));
            assertEquals(slot, BrewingStandContainer.toBedrockSlot(java[slot]));
        }
    }

    @Test
    void brewingStandOnlyTakesWhatFits() {
        assertTrue(BrewingStandContainer.accepts(4, "minecraft:blaze_powder"));
        assertFalse(BrewingStandContainer.accepts(4, "minecraft:nether_wart"));
        assertTrue(BrewingStandContainer.accepts(0, "minecraft:nether_wart"));
        assertTrue(BrewingStandContainer.accepts(1, "minecraft:potion"));
        assertFalse(BrewingStandContainer.accepts(0, "minecraft:potion"));
        assertFalse(BrewingStandContainer.accepts(1, null));
    }

    @Test
    void titlesAreOnesJavaKnows() {
        assertEquals("container.chestDouble", InventoryPackets.containerTitle(ContainerType.CONTAINER, "chest", true));
        assertEquals("container.chest", InventoryPackets.containerTitle(ContainerType.CONTAINER, "trapped_chest", false));
        assertEquals("container.chest", InventoryPackets.containerTitle(ContainerType.CONTAINER, null, false));
        assertEquals("container.enderchest", InventoryPackets.containerTitle(ContainerType.CONTAINER, "ender_chest", false));
        assertEquals("container.shulkerBox", InventoryPackets.containerTitle(ContainerType.CONTAINER, "shulker_box", false));
        assertEquals("container.brewing", InventoryPackets.containerTitle(ContainerType.BREWING_STAND, "brewing_stand", false));
    }

    @Test
    void sizesMatchTheJavaScreens() {
        assertEquals(5, StorageContainer.size(ContainerType.HOPPER));
        assertEquals(9, StorageContainer.size(ContainerType.DROPPER));
        assertEquals(27, StorageContainer.size(ContainerType.CHEST_BOAT));
    }
}
