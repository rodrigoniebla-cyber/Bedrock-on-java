package com.viaversion.viafabricplus.util.network;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.*;

final class WorldIdTest {

    @Test
    void aWorldKeepsItsIdAndTheIdIsAValidFolderName() {
        assertEquals(ConnectionUtil.worldId("Sam's world: 1/2"), ConnectionUtil.worldId("Sam's world: 1/2"));
        assertNotEquals(ConnectionUtil.worldId("a"), ConnectionUtil.worldId("b"));
        assertTrue(ConnectionUtil.worldId("Sam's world: 1/2").matches("[a-z0-9.-]+"));
    }
}
