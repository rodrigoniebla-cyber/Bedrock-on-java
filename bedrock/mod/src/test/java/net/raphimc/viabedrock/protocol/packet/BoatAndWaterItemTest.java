package net.raphimc.viabedrock.protocol.packet;

import com.viaversion.viaversion.api.minecraft.entities.EntityTypes26_4;
import com.viaversion.viaversion.api.minecraft.entitydata.EntityData;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.ActorDataIds;
import net.raphimc.viabedrock.protocol.types.entitydata.EntityDataTypesBedrock;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class BoatAndWaterItemTest {

    private static EntityData[] wood(final int variant) {
        return new EntityData[]{new EntityData(ActorDataIds.VARIANT.getValue(), EntityDataTypesBedrock.INT, variant)};
    }

    @Test
    void boatsKeepTheirWood() {
        assertEquals(EntityTypes26_4.OAK_BOAT, EntityPackets.spawnType(EntityTypes26_4.OAK_BOAT, wood(0)));
        assertEquals(EntityTypes26_4.BAMBOO_RAFT, EntityPackets.spawnType(EntityTypes26_4.OAK_BOAT, wood(7)));
        assertEquals(EntityTypes26_4.POPLAR_CHEST_BOAT, EntityPackets.spawnType(EntityTypes26_4.OAK_CHEST_BOAT, wood(10)));
        assertEquals(EntityTypes26_4.OAK_BOAT, EntityPackets.spawnType(EntityTypes26_4.OAK_BOAT, wood(99)));
        assertEquals(EntityTypes26_4.COW, EntityPackets.spawnType(EntityTypes26_4.COW, wood(3)));
    }

    @Test
    void onlySomeItemsTargetTheWaterItself() {
        assertTrue(InteractionPackets.usedOnWater("minecraft:waterlily"));
        assertTrue(InteractionPackets.usedOnWater("minecraft:frog_spawn"));
        assertTrue(InteractionPackets.usedOnWater("minecraft:glass_bottle"));
        assertFalse(InteractionPackets.usedOnWater("minecraft:stone"));
        assertFalse(InteractionPackets.usedOnWater(null));
    }

}
