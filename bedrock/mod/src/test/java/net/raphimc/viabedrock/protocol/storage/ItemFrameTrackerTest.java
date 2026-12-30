/* SPDX-License-Identifier: GPL-3.0-or-later */
package net.raphimc.viabedrock.protocol.storage;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.entrypoint.ViaFabricPlusEntrypoint;
import com.viaversion.viaversion.api.Via;
import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.generated.bedrock.CustomBlockTags;
import net.raphimc.viabedrock.protocol.rewriter.BlockEntityRewriter;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

final class ItemFrameTrackerTest {

    @BeforeAll
    static void loadMappings() throws ReflectiveOperationException {
        final Field loading = ViaFabricPlusImpl.class.getDeclaredField("loadingFuture");
        loading.setAccessible(true);
        if (ViaFabricPlusImpl.impl() == null || loading.get(ViaFabricPlusImpl.impl()) == null) {
            SharedConstants.tryDetectVersion();
            FabricLoader.getInstance().invokeEntrypoints("viafabricplus", ViaFabricPlusEntrypoint.class, ViaFabricPlusEntrypoint::onPreLoading);
        }
        ((CompletableFuture<?>) loading.get(ViaFabricPlusImpl.impl())).join();
        // ViaVersion loads the data of each protocol on another thread.
        Via.getManager().getProtocolManager().completeMappingDataLoading(BedrockProtocol.class);
    }

    @Test
    void frameSpawnsMustNotBeConsumedByTheJavaBlockEntityPath() {
        assertFalse(BlockEntityRewriter.isBlockEntity(CustomBlockTags.ITEM_FRAME));
        assertTrue(BlockEntityRewriter.isBlockEntity(CustomBlockTags.CHEST));
    }

    @Test
    void bedrockDegreesWrapAtEightJavaItemRotations() {
        for (int step = 0; step < 8; step++) {
            assertEquals(step, ItemFrameTracker.rotation(step * 45F));
        }
        assertEquals(0, ItemFrameTracker.rotation(360F));
        assertEquals(7, ItemFrameTracker.rotation(-45F));
    }
}
