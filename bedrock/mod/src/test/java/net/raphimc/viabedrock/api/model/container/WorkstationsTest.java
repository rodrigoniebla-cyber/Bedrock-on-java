package net.raphimc.viabedrock.api.model.container;

import com.viaversion.viafabricplus.ViaFabricPlusImpl;
import com.viaversion.viafabricplus.api.entrypoint.ViaFabricPlusEntrypoint;
import com.viaversion.viaversion.api.Via;
import java.lang.reflect.Field;
import java.util.concurrent.CompletableFuture;
import net.fabricmc.loader.api.FabricLoader;
import net.minecraft.SharedConstants;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import org.junit.jupiter.api.BeforeAll;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import io.netty.buffer.ByteBuf;
import io.netty.buffer.ByteBufUtil;
import io.netty.buffer.Unpooled;
import net.raphimc.viabedrock.protocol.data.BannerPatterns;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Enchant_Type;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.model.InventoryStackRequest;
import net.raphimc.viabedrock.protocol.types.inventory.InventoryStackRequestType;
import org.junit.jupiter.api.Test;

import java.util.HashSet;
import java.util.List;

import static org.junit.jupiter.api.Assertions.*;

final class WorkstationsTest {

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
    void grindstoneTakesEnchantmentsButKeepsCurses() {
        final BedrockItem sword = item(1, 100, Enchant_Type.Sharpness, Enchant_Type.CurseOfVanishing);
        final BedrockItem result = Grindstone.combine(BedrockItem.empty(), sword, "minecraft:diamond_sword");
        assertEquals(1, result.tag().getListTag("ench", CompoundTag.class).size());
        assertEquals(Enchant_Type.CurseOfVanishing.getValue(), result.tag().getListTag("ench", CompoundTag.class).get(0).getShort("id"));
        assertEquals(100, result.tag().getInt("Damage"));
        assertEquals(2, sword.tag().getListTag("ench", CompoundTag.class).size());
        assertTrue(Grindstone.combine(result, BedrockItem.empty(), "minecraft:diamond_sword").isEmpty());
    }

    @Test
    void grindstoneRepairsTwoOfAKind() {
        // 250 uses: 50 + 50 left, plus a bonus of 12
        assertEquals(138, Grindstone.combine(item(1, 200), item(1, 200), "minecraft:iron_pickaxe").tag().getInt("Damage"));
        assertEquals(0, Grindstone.combine(item(1, 10), item(1, 10), "minecraft:iron_pickaxe").tag().getInt("Damage"));
        assertTrue(Grindstone.combine(item(1, 10), item(2, 10), "minecraft:iron_pickaxe").isEmpty());
        assertTrue(Grindstone.combine(item(1, 0), item(1, 0), "minecraft:stone").isEmpty());
    }

    @Test
    void grindstoneRequestUsesAFixedWidthId() {
        final ByteBuf bytes = Unpooled.buffer();
        new InventoryStackRequestType(id -> null).write(bytes, new InventoryStackRequest(-1,
            List.of(new InventoryStackRequest.CraftRepairAndDisenchant(0x01020304, 1, 0))));
        assertTrue(ByteBufUtil.hexDump(bytes).contains("04030201"), ByteBufUtil.hexDump(bytes));
    }

    @Test
    void loomButtonsAllHaveABedrockPattern() {
        final List<String> basic = BannerPatterns.selectable(null);
        assertTrue(basic.size() > 30);
        assertFalse(basic.contains(null));
        assertEquals(basic.size(), new HashSet<>(basic).size());
        assertEquals(1, BannerPatterns.selectable("minecraft:creeper_banner_pattern").size());
        assertTrue(BannerPatterns.selectable("minecraft:stone").isEmpty());
        for (String pattern : basic) {
            assertNotEquals(-1, BannerPatterns.javaId(pattern));
        }
        assertEquals(-1, BannerPatterns.javaId("nope"));
    }

    private static BedrockItem item(final int id, final int damage, final Enchant_Type... enchantments) {
        final CompoundTag tag = new CompoundTag();
        tag.putInt("Damage", damage);
        final ListTag<CompoundTag> list = new ListTag<>(CompoundTag.class);
        for (Enchant_Type enchantment : enchantments) {
            final CompoundTag entry = new CompoundTag();
            entry.putShort("id", (short) enchantment.getValue());
            entry.putShort("lvl", (short) 1);
            list.add(entry);
        }
        if (!list.isEmpty()) {
            tag.put("ench", list);
        }
        return new BedrockItem(id, (short) 0, (byte) 1, tag);
    }
}
