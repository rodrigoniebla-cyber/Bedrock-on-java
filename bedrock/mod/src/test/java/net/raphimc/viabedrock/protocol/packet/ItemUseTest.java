package net.raphimc.viabedrock.protocol.packet;

import net.raphimc.viabedrock.protocol.model.PlayerFluidInput;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class ItemUseTest {

    @Test
    void cooldownsUseJavaNames() {
        assertEquals("minecraft:chorus_fruit", InteractionPackets.javaCooldownGroup("chorusfruit"));
        assertEquals("minecraft:ender_pearl", InteractionPackets.javaCooldownGroup("ender_pearl"));
        assertEquals("addon:wand", InteractionPackets.javaCooldownGroup("addon:wand"));
    }

    @Test
    void shieldIsPartOfTheMovementSnapshot() {
        assertTrue(PlayerFluidInput.decode(new float[]{0, 0, 0, 0, 0, 0, 0, 1, 1}).raisingShield());
        assertFalse(PlayerFluidInput.decode(new float[8]).raisingShield());
    }
}
