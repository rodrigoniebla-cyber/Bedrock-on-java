package net.raphimc.viabedrock.api.model.container;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import org.junit.jupiter.api.Test;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;
import java.util.stream.IntStream;

import static org.junit.jupiter.api.Assertions.assertArrayEquals;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;

final class SpecialRecipesTest {

    private final List<String> names = new ArrayList<>(List.of("minecraft:air"));

    @Test
    void combinesWornItems() {
        final SpecialRecipes.Result result = this.craft(worn("diamond_pickaxe", 1200), worn("diamond_pickaxe", 1000));
        assertEquals(SpecialRecipes.REPAIR, result.recipe());
        assertEquals(1200 + 1000 - 1561 - 78, result.output().tag().getInt("Damage"));
        assertEquals(0, this.craft(worn("diamond_pickaxe", 10), worn("diamond_pickaxe", 10)).output().tag().getInt("Damage"));
        assertNull(this.craft(worn("diamond_pickaxe", 10), worn("diamond_sword", 10)));
        assertNull(this.craft(item("stone"), item("stone")));
    }

    @Test
    void fillsRocketsWithStars() {
        final BedrockItem star = this.craft(item("gunpowder"), item("red_dye"), item("blue_dye"), item("diamond"), item("fire_charge")).output();
        assertEquals("minecraft:firework_star", this.name(star));
        final CompoundTag explosion = star.tag().getCompoundTag("FireworksItem");
        assertArrayEquals(new byte[]{1, 4}, explosion.getByteArrayTag("FireworkColor").getValue());
        assertEquals(1, explosion.getByte("FireworkType"));
        assertEquals(1, explosion.getByte("FireworkTrail"));
        assertEquals(0, explosion.getByte("FireworkFlicker"));

        final BedrockItem faded = this.craft(star, item("white_dye")).output();
        assertArrayEquals(new byte[]{15}, faded.tag().getCompoundTag("FireworksItem").getByteArrayTag("FireworkFade").getValue());
        assertEquals(0, explosion.getByteArrayTag("FireworkFade").getValue().length);

        final BedrockItem rocket = this.craft(item("paper"), item("gunpowder"), item("gunpowder"), star, faded).output();
        assertEquals(3, rocket.amount());
        assertEquals(2, rocket.tag().getCompoundTag("Fireworks").getByte("Flight"));
        assertEquals(2, rocket.tag().getCompoundTag("Fireworks").getListTag("Explosions", CompoundTag.class).size());
        assertNull(this.craft(item("gunpowder"), item("diamond")));
        assertNull(this.craft(item("gunpowder"), item("red_dye"), item("feather"), item("fire_charge")));
    }

    @Test
    void copiesBooksMapsAndBanners() {
        final BedrockItem book = item("written_book");
        book.setTag(new CompoundTag());
        final BedrockItem copies = this.craft(book, item("writable_book"), item("writable_book")).output();
        assertEquals(2, copies.amount());
        assertEquals(1, copies.tag().getInt("generation"));
        book.tag().putInt("generation", 2);
        assertNull(this.craft(book, item("writable_book")));

        assertEquals(3, this.craft(item("filled_map"), item("empty_map"), item("empty_map")).output().amount());
        final BedrockItem[] ring = new BedrockItem[9];
        Arrays.setAll(ring, i -> i == 4 ? item("filled_map") : item("paper"));
        assertEquals(SpecialRecipes.EXTEND_MAP, this.craft(ring).recipe());

        final BedrockItem banner = item("banner");
        final CompoundTag tag = new CompoundTag();
        final ListTag<CompoundTag> patterns = new ListTag<>(CompoundTag.class);
        patterns.add(new CompoundTag());
        tag.put("Patterns", patterns);
        banner.setTag(tag);
        assertEquals(tag, this.craft(item("banner"), banner).output().tag());
        assertNull(this.craft(banner, banner));
    }

    @Test
    void putsSherdsOnTheirSide() {
        final BedrockItem none = BedrockItem.empty();
        final BedrockItem pot = this.craft(none, item("angler_pottery_sherd"), none, item("brick"), none, item("skull_pottery_sherd"), none, item("brick"), none).output();
        final List<String> sherds = pot.tag().getListTag("sherds", StringTag.class).stream().map(StringTag::getValue).toList();
        assertEquals(List.of("minecraft:angler_pottery_sherd", "minecraft:brick", "minecraft:skull_pottery_sherd", "minecraft:brick"), sherds);
        assertNull(this.craft(item("brick"), item("brick"), item("brick"), item("brick")));
    }

    private SpecialRecipes.Result craft(final BedrockItem... items) {
        final BedrockItem[] grid = BedrockItem.emptyArray(9);
        System.arraycopy(items, 0, grid, 0, items.length);
        return SpecialRecipes.find(grid, IntStream.range(32, 41).toArray(), 3, this::name, this::id, name -> name.contains("diamond_") ? 1561 : 0);
    }

    private BedrockItem item(final String name) {
        return new BedrockItem(this.id("minecraft:" + name));
    }

    private BedrockItem worn(final String name, final int damage) {
        final BedrockItem item = this.item(name);
        item.setTag(new CompoundTag());
        item.tag().putInt("Damage", damage);
        return item;
    }

    private String name(final BedrockItem item) {
        return this.names.get(item.identifier());
    }

    private int id(final String name) {
        if (!this.names.contains(name)) {
            this.names.add(name);
        }
        return this.names.indexOf(name);
    }

}
