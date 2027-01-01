package net.raphimc.viabedrock.api.model.container;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.item.ItemTags;
import org.junit.jupiter.api.Test;

import java.util.Set;

import static org.junit.jupiter.api.Assertions.*;

final class AnvilRepairTest {

    private static final AnvilCombine.Repair DIAMOND = new AnvilCombine.Repair(1561, 390);

    @Test
    void repairsWithMaterial() {
        final var result = repair(worn(1, 1560), new BedrockItem(2, (short) 0, (byte) 64), DIAMOND);
        assertEquals(0, result.item().tag().getInt("Damage"));
        assertEquals(4, result.used());
        assertEquals(4, result.cost());

        final var one = repair(worn(1, 1000), new BedrockItem(2, (short) 0, (byte) 1), DIAMOND);
        assertEquals(610, one.item().tag().getInt("Damage"));
        assertEquals(1, one.used());
        assertEquals(1, one.item().tag().getInt("RepairCost"));

        assertEquals(1, repair(worn(1, 5), new BedrockItem(2, (short) 0, (byte) 9), DIAMOND).used());
        assertTrue(repair(worn(1, 0), new BedrockItem(2, (short) 0, (byte) 1), DIAMOND).item().isEmpty());
        assertTrue(repair(worn(1, 1000), new BedrockItem(3, (short) 0, (byte) 1), new AnvilCombine.Repair(1561, 0)).item().isEmpty());
    }

    @Test
    void combinesTwoWornItems() {
        final var result = repair(worn(1, 1500), worn(1, 1400), new AnvilCombine.Repair(1561, 0));
        assertEquals(1500 - 161 - 187, result.item().tag().getInt("Damage"));
        assertEquals(1, result.used());
        assertEquals(2, result.cost());
    }

    @Test
    void knowsTheMaterials() {
        assertEquals("minecraft:diamond", AnvilCombine.repairMaterial("minecraft:diamond_pickaxe"));
        assertEquals("minecraft:gold_ingot", AnvilCombine.repairMaterial("minecraft:golden_boots"));
        assertEquals("#minecraft:stone_tool_materials", AnvilCombine.repairMaterial("minecraft:stone_axe"));
        assertEquals("minecraft:turtle_scute", AnvilCombine.repairMaterial("minecraft:turtle_helmet"));
        assertNull(AnvilCombine.repairMaterial("minecraft:trident"));
        assertNull(AnvilCombine.repairMaterial("minecraft:fishing_rod"));
    }

    @Test
    void readsAddOnRepairs() {
        final CompoundTag components = new CompoundTag();
        final CompoundTag durability = new CompoundTag();
        durability.putInt("max_durability", 200);
        components.put("minecraft:durability", durability);
        final CompoundTag stick = new CompoundTag();
        stick.putString("name", "stick");
        final CompoundTag planks = new CompoundTag();
        planks.putString("tags", "q.any_tag('minecraft:planks')");
        final ListTag<CompoundTag> items = new ListTag<>(CompoundTag.class);
        items.add(stick);
        items.add(planks);
        final CompoundTag entry = new CompoundTag();
        entry.put("items", items);
        entry.putString("repair_amount", "query.max_durability * 0.25");
        final ListTag<CompoundTag> entries = new ListTag<>(CompoundTag.class);
        entries.add(entry);
        final CompoundTag repairable = new CompoundTag();
        repairable.put("repair_items", entries);
        components.put("minecraft:repairable", repairable);

        assertEquals(new AnvilCombine.Repair(200, 50), AnvilContainer.customRepair(components, "minecraft:stick", Set.of()));
        assertEquals(new AnvilCombine.Repair(200, 50), AnvilContainer.customRepair(components, "a:b", Set.of("minecraft:planks")));
        assertEquals(new AnvilCombine.Repair(200, 0), AnvilContainer.customRepair(components, "minecraft:stone", Set.of()));
        assertFalse(ItemTags.matches("!q.any_tag('x', 'y')", Set.of("y")));
        assertTrue(ItemTags.matches("q.all_tags('x', 'y') || q.any_tag('z')", Set.of("x", "y")));
    }

    private static AnvilCombine.Result repair(final BedrockItem input, final BedrockItem material, final AnvilCombine.Repair repair) {
        return AnvilCombine.combine(input, "minecraft:diamond_pickaxe", material, "minecraft:x", null, repair);
    }

    private static BedrockItem worn(final int id, final int damage) {
        final BedrockItem item = new BedrockItem(id);
        item.setTag(new CompoundTag());
        item.tag().putInt("Damage", damage);
        return item;
    }

}
