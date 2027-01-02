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

import com.viaversion.nbt.tag.ByteArrayTag;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.NumberTag;
import com.viaversion.nbt.tag.StringTag;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.CraftingRecipeStorage.ConsumedSlot;

import java.io.ByteArrayOutputStream;
import java.util.ArrayList;
import java.util.List;
import java.util.function.Function;
import java.util.function.ToIntFunction;

/**
 * The crafting grid recipes whose result depends on what the ingredients contain. Bedrock only sends an id for
 * each of them and expects the client to know the result.
 */
public final class SpecialRecipes {

    public static final String REPAIR = "00000000-0000-0000-0000-000000000001";
    public static final String FIREWORKS = "00000000-0000-0000-0000-000000000002";
    public static final String CLONE_BOOK = "d1ca6b84-338e-4f2f-9c6b-76cc8b4bd98d";
    public static final String CLONE_MAP = "85939755-ba10-4d9d-a4cc-efb7a8e943c4";
    public static final String EXTEND_MAP = "d392b075-4ba1-40ae-8789-af868d56f6ce";
    public static final String COPY_BANNER = "b5c5d105-75a2-4076-af2b-923ea2bf4bf0";
    public static final String DECORATED_POT = "685a742a-c42e-4a4e-88ea-5eb83fc98e5b";

    private static final int MAX_MAP_SCALE = 4;
    private static final List<String> DYES = List.of("black", "red", "green", "brown", "blue", "purple", "cyan", "light_gray",
        "gray", "pink", "lime", "yellow", "light_blue", "magenta", "orange", "white");
    private static final int[] DYE_COLORS = {
        0x1D1D21, 0xB02E26, 0x5E7C16, 0x835432, 0x3C44AA, 0x8932B8, 0x169C9C, 0x9D9D97,
        0x474F52, 0xF38BAA, 0x80C71F, 0xFED83D, 0x3AB3DA, 0xC74EBD, 0xF9801D, 0xF0F0F0
    };
    private static final int[] POT_SLOTS = {1, 3, 5, 7}; // back, left, right, front

    private SpecialRecipes() {
    }

    /**
     * @param names         the identifier of an item
     * @param ids           the item id of an identifier
     * @param maxDurability the durability of an identifier or 0 if the item never breaks
     * @return the result or null if the items don't fit any of these recipes
     */
    public static Result find(final BedrockItem[] grid, final int[] slots, final int width, final Function<BedrockItem, String> names,
                              final ToIntFunction<String> ids, final ToIntFunction<String> maxDurability) {
        final List<Placed> items = new ArrayList<>();
        for (int i = 0; i < grid.length; i++) {
            if (!grid[i].isEmpty()) {
                final String name = names.apply(grid[i]);
                if (name == null) {
                    return null;
                }
                items.add(new Placed(i, slots[i], grid[i], name.substring(name.indexOf(':') + 1), name));
            }
        }
        if (items.size() < 2) {
            return null;
        }
        Result result = repair(items, maxDurability);
        if (result == null) {
            result = rocket(items, ids);
        }
        if (result == null) {
            result = star(items, ids);
        }
        if (result == null) {
            result = cloneBook(items, ids);
        }
        if (result == null) {
            result = copyBanner(items);
        }
        if (result == null) {
            result = map(items, width);
        }
        if (result == null && width == 3) {
            result = pot(items, ids);
        }
        return result;
    }

    private static Result repair(final List<Placed> items, final ToIntFunction<String> maxDurability) {
        if (items.size() != 2) {
            return null;
        }
        final Placed first = items.get(0);
        final Placed second = items.get(1);
        final int durability = maxDurability.applyAsInt(first.identifier());
        if (durability <= 0 || first.item().identifier() != second.item().identifier() || first.item().amount() != 1 || second.item().amount() != 1) {
            return null;
        }
        final int left = durability - damage(first.item()) + durability - damage(second.item())
            + (first.name().endsWith("_spear") ? 0 : durability * 5 / 100); // the server gives spears no bonus
        final BedrockItem result = new BedrockItem(first.item().identifier());
        final CompoundTag tag = new CompoundTag();
        tag.putInt("Damage", Math.max(0, durability - left));
        result.setTag(tag);
        return new Result(REPAIR, result, consume(items));
    }

    private static Result rocket(final List<Placed> items, final ToIntFunction<String> ids) {
        int paper = 0;
        int gunpowder = 0;
        final ListTag<CompoundTag> explosions = new ListTag<>(CompoundTag.class);
        for (final Placed placed : items) {
            switch (placed.name()) {
                case "paper" -> paper++;
                case "gunpowder" -> gunpowder++;
                case "firework_star" -> explosions.add(explosion(placed.item()));
                default -> {
                    return null;
                }
            }
        }
        if (paper != 1 || gunpowder < 1 || gunpowder > 3) {
            return null;
        }
        final CompoundTag fireworks = new CompoundTag();
        fireworks.put("Explosions", explosions);
        fireworks.putByte("Flight", (byte) gunpowder);
        final CompoundTag tag = new CompoundTag();
        tag.put("Fireworks", fireworks);
        return new Result(FIREWORKS, new BedrockItem(ids.applyAsInt("minecraft:firework_rocket"), (short) 0, (byte) 3, tag), consume(items));
    }

    private static Result star(final List<Placed> items, final ToIntFunction<String> ids) {
        final ByteArrayOutputStream dyes = new ByteArrayOutputStream();
        BedrockItem star = null;
        int gunpowder = 0;
        int shape = 0;
        boolean trail = false;
        boolean flicker = false;
        for (final Placed placed : items) {
            final int dye = placed.name().endsWith("_dye") ? DYES.indexOf(placed.name().substring(0, placed.name().length() - 4)) : -1;
            if (dye != -1) {
                dyes.write(dye);
                continue;
            }
            final int itemShape = switch (placed.name()) {
                case "fire_charge" -> 1;
                case "gold_nugget" -> 2;
                case "feather" -> 4;
                default -> placed.name().endsWith("_skull") || placed.name().endsWith("_head") ? 3 : 0;
            };
            if (itemShape != 0) {
                if (shape != 0) {
                    return null;
                }
                shape = itemShape;
            } else if (placed.name().equals("gunpowder")) {
                gunpowder++;
            } else if (placed.name().equals("diamond") && !trail) {
                trail = true;
            } else if (placed.name().equals("glowstone_dust") && !flicker) {
                flicker = true;
            } else if (placed.name().equals("firework_star") && star == null) {
                star = placed.item();
            } else {
                return null;
            }
        }
        if (dyes.size() == 0) {
            return null;
        }
        if (star != null) {
            if (gunpowder != 0 || shape != 0 || trail || flicker) {
                return null;
            }
            final CompoundTag tag = star.tag() != null ? star.tag().copy() : new CompoundTag();
            final CompoundTag explosion = explosion(star);
            explosion.put("FireworkFade", new ByteArrayTag(dyes.toByteArray()));
            tag.put("FireworksItem", explosion);
            if (!tag.contains("customColor")) {
                tag.putInt("customColor", color(explosion.getByteArrayTag("FireworkColor").getValue()));
            }
            final BedrockItem result = star.copy();
            result.setAmount(1);
            result.setTag(tag);
            return new Result(FIREWORKS, result, consume(items));
        }
        if (gunpowder != 1) {
            return null;
        }
        final byte[] colors = dyes.toByteArray();
        final CompoundTag tag = new CompoundTag();
        tag.put("FireworksItem", explosion(colors, shape, trail, flicker));
        tag.putInt("customColor", color(colors));
        return new Result(FIREWORKS, new BedrockItem(ids.applyAsInt("minecraft:firework_star"), colors[0], (byte) 1, tag), consume(items));
    }

    private static Result cloneBook(final List<Placed> items, final ToIntFunction<String> ids) {
        Placed book = null;
        int copies = 0;
        for (final Placed placed : items) {
            if (placed.name().equals("written_book") && book == null) {
                book = placed;
            } else if (placed.name().equals("writable_book")) {
                copies++;
            } else {
                return null;
            }
        }
        if (book == null || copies == 0 || book.item().tag() == null) {
            return null;
        }
        final CompoundTag tag = book.item().tag().copy();
        final int generation = tag.getInt("generation", 0);
        if (generation >= 2) { // copies of copies can't be copied
            return null;
        }
        tag.putInt("generation", generation + 1);
        return new Result(CLONE_BOOK, new BedrockItem(ids.applyAsInt("minecraft:written_book"), (short) 0, (byte) copies, tag), consume(items));
    }

    private static Result copyBanner(final List<Placed> items) {
        if (items.size() != 2 || items.get(0).item().identifier() != items.get(1).item().identifier()
            || items.get(0).item().data() != items.get(1).item().data() || !items.get(0).name().endsWith("banner")) {
            return null;
        }
        final boolean first = hasPatterns(items.get(0).item());
        if (first == hasPatterns(items.get(1).item())) {
            return null;
        }
        final BedrockItem result = items.get(first ? 0 : 1).item().copy();
        result.setAmount(1);
        return new Result(COPY_BANNER, result, consume(items));
    }

    private static Result map(final List<Placed> items, final int width) {
        Placed map = null;
        int copies = 0;
        int paper = 0;
        for (final Placed placed : items) {
            if (placed.name().equals("filled_map") && map == null) {
                map = placed;
            } else if (placed.name().equals("empty_map")) {
                copies++;
            } else if (placed.name().equals("paper")) {
                paper++;
            } else {
                return null;
            }
        }
        if (map == null) {
            return null;
        }
        final BedrockItem result = map.item().copy();
        if (copies > 0 && paper == 0) {
            result.setAmount(copies + 1);
            return new Result(CLONE_MAP, result, consume(items));
        }
        final int scale = map.item().tag() != null && map.item().tag().get("map_scale") instanceof NumberTag tag ? tag.asInt() : 0;
        if (width == 3 && map.index() == 4 && copies == 0 && paper == 8 && scale < MAX_MAP_SCALE) {
            result.setAmount(1); // the server gives it a new id
            return new Result(EXTEND_MAP, result, consume(items));
        }
        return null;
    }

    private static Result pot(final List<Placed> items, final ToIntFunction<String> ids) {
        if (items.size() != POT_SLOTS.length) {
            return null;
        }
        final ListTag<StringTag> sherds = new ListTag<>(StringTag.class);
        for (int i = 0; i < POT_SLOTS.length; i++) {
            final Placed placed = items.get(i);
            if (placed.index() != POT_SLOTS[i] || (!placed.name().equals("brick") && !placed.name().endsWith("_pottery_sherd"))) {
                return null;
            }
            sherds.add(new StringTag(placed.identifier()));
        }
        final CompoundTag tag = new CompoundTag();
        tag.put("sherds", sherds);
        return new Result(DECORATED_POT, new BedrockItem(ids.applyAsInt("minecraft:decorated_pot"), (short) 0, (byte) 1, tag), consume(items));
    }

    private static CompoundTag explosion(final BedrockItem star) {
        final CompoundTag explosion = star.tag() != null ? star.tag().getCompoundTag("FireworksItem") : null;
        return explosion != null ? explosion.copy() : explosion(new byte[]{(byte) Math.min(star.data(), DYES.size() - 1)}, 0, false, false);
    }

    private static CompoundTag explosion(final byte[] colors, final int shape, final boolean trail, final boolean flicker) {
        final CompoundTag explosion = new CompoundTag();
        explosion.put("FireworkColor", new ByteArrayTag(colors));
        explosion.put("FireworkFade", new ByteArrayTag(new byte[0]));
        explosion.putBoolean("FireworkFlicker", flicker);
        explosion.putBoolean("FireworkTrail", trail);
        explosion.putByte("FireworkType", (byte) shape);
        return explosion;
    }

    private static int color(final byte[] dyes) {
        int red = 0;
        int green = 0;
        int blue = 0;
        for (final byte dye : dyes) {
            final int color = DYE_COLORS[dye & 15];
            red += color >> 16;
            green += color >> 8 & 0xFF;
            blue += color & 0xFF;
        }
        final int count = Math.max(1, dyes.length);
        return 0xFF000000 | red / count << 16 | green / count << 8 | blue / count;
    }

    private static boolean hasPatterns(final BedrockItem item) {
        return item.tag() != null && item.tag().get("Patterns") instanceof ListTag<?> patterns && !patterns.isEmpty();
    }

    private static int damage(final BedrockItem item) {
        return item.tag() != null && item.tag().get("Damage") instanceof NumberTag damage ? damage.asInt() : 0;
    }

    private static List<ConsumedSlot> consume(final List<Placed> items) {
        return items.stream().map(placed -> new ConsumedSlot(placed.slot(), 1)).toList();
    }

    /** @param recipe the id that Bedrock gave the recipe */
    public record Result(String recipe, BedrockItem output, List<ConsumedSlot> consumed) {
    }

    private record Placed(int index, int slot, BedrockItem item, String name, String identifier) {
    }

}
