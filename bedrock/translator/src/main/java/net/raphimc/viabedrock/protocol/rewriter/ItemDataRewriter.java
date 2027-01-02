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
package net.raphimc.viabedrock.protocol.rewriter;

import net.raphimc.viabedrock.protocol.data.enums.DyeColor;
import net.raphimc.viabedrock.protocol.data.BannerPatterns;
import net.raphimc.viabedrock.protocol.data.ProtocolConstants;
import net.raphimc.viabedrock.protocol.rewriter.blockentity.DecoratedPotBlockEntityRewriter;
import com.viaversion.viaversion.api.minecraft.item.data.PotDecorations26_3;
import com.viaversion.viaversion.api.minecraft.item.StructuredItem;
import com.viaversion.viaversion.api.minecraft.item.data.Fireworks;
import com.viaversion.viaversion.api.minecraft.item.data.FireworkExplosion;
import com.viaversion.viaversion.api.minecraft.item.data.trim.ArmorTrim26_3;
import com.viaversion.viaversion.api.minecraft.item.data.WrittenBook;
import com.viaversion.viaversion.api.minecraft.item.data.WritableBook;
import com.viaversion.viaversion.api.minecraft.item.data.FilterableString;
import com.viaversion.viaversion.api.minecraft.item.data.FilterableComponent;
import com.viaversion.viaversion.api.minecraft.item.data.BannerPatternLayer;
import com.viaversion.viaversion.api.minecraft.Holder;
import java.util.List;
import java.util.ArrayList;
import com.viaversion.nbt.tag.*;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.api.minecraft.data.StructuredData;
import com.viaversion.viaversion.api.minecraft.data.StructuredDataKey;
import com.viaversion.viaversion.api.minecraft.item.Item;
import com.viaversion.viaversion.api.minecraft.item.data.Enchantments;
import net.raphimc.viabedrock.ViaBedrock;
import net.raphimc.viabedrock.api.util.RegistryUtil;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.data.enums.bedrock.generated.Enchant_Type;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.storage.MapTracker;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;
import net.raphimc.viabedrock.api.util.TextUtil;

import java.util.logging.Level;

public final class ItemDataRewriter {

    private static final int GOAT_HORN = BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:goat_horn");
    private static final int CROSSBOW = BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:crossbow");
    private static final int WHITE_BANNER = BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:white_banner");
    // In the order of Bedrock's item data
    private static final String[] HORNS = {"ponder", "sing", "seek", "feel", "admire", "call", "yearn", "dream"};
    private static final String[] OMINOUS_PATTERNS = {"mr", "bs", "cs", "bo", "ms", "hh", "mc", "bo"};
    private static final DyeColor[] OMINOUS_COLORS = {DyeColor.CYAN, DyeColor.LIGHT_GRAY, DyeColor.GRAY, DyeColor.LIGHT_GRAY,
        DyeColor.BLACK, DyeColor.LIGHT_GRAY, DyeColor.LIGHT_GRAY, DyeColor.BLACK};

    // BedrockTag can be null
    public static void handleItem(final UserConnection user, final BedrockItem bedrockItem, final CompoundTag bedrockTag, final Item javaItem) {

        if (javaItem.identifier() == GOAT_HORN && bedrockItem.data() >= 0 && bedrockItem.data() < HORNS.length) {
            final int horn = registryId("minecraft:instrument", HORNS[bedrockItem.data()] + "_goat_horn");
            if (horn != -1) {
                javaItem.dataContainer().set(StructuredDataKey.INSTRUMENT26_3, Holder.of(horn));
            }
        }

        if (bedrockTag != null) {

            if (bedrockTag.get("Damage") instanceof NumberTag durability) {
                javaItem.dataContainer().set(StructuredDataKey.DAMAGE, durability.asInt());
            }

            if (javaItem.identifier() == CROSSBOW && bedrockTag.get("chargedItem") instanceof CompoundTag charged) {
                // Java only shoots a crossbow that it knows is loaded
                final ItemRewriter itemRewriter = user.get(ItemRewriter.class);
                final BedrockItem projectile = itemRewriter.bedrockItemFromTag(charged);
                if (!projectile.isEmpty()) {
                    javaItem.dataContainer().set(VersionedTypes.V26_4.structuredDataKeys().chargedProjectiles, new Item[]{itemRewriter.javaItem(projectile)});
                }
            }

            if (bedrockTag.get("map_uuid") instanceof NumberTag uuidTag) {
                javaItem.dataContainer().set(StructuredDataKey.MAP_ID, user.get(MapTracker.class).getJavaId(uuidTag.asLong()));
                user.get(MapTracker.class).requestPicture(uuidTag.asLong());
            }

            if (bedrockTag.get("Patterns") instanceof ListTag<?> patterns) {
                final List<BannerPatternLayer> layers = new ArrayList<>();
                for (Object pattern : patterns) {
                    if (pattern instanceof CompoundTag layer && layer.get("Pattern") instanceof StringTag code) {
                        final int javaId = BannerPatterns.javaId(code.getValue());
                        final DyeColor color = DyeColor.getByBedrockId(layer.getInt("Color", 0), DyeColor.BLACK);
                        if (javaId != -1) {
                            layers.add(new BannerPatternLayer(Holder.of(javaId), color.javaId()));
                        }
                    }
                }
                javaItem.dataContainer().set(StructuredDataKey.BANNER_PATTERNS, layers.toArray(new BannerPatternLayer[0]));
            }

            if (javaItem.identifier() == WHITE_BANNER && bedrockTag.get("Type") instanceof NumberTag type && type.asInt() == 1) {
                final BannerPatternLayer[] layers = new BannerPatternLayer[OMINOUS_PATTERNS.length];
                for (int i = 0; i < layers.length; i++) {
                    layers[i] = new BannerPatternLayer(Holder.of(BannerPatterns.javaId(OMINOUS_PATTERNS[i])), OMINOUS_COLORS[i].javaId());
                }
                javaItem.dataContainer().set(StructuredDataKey.BANNER_PATTERNS, layers);
                javaItem.dataContainer().set(StructuredDataKey.ITEM_NAME, TextUtil.stringToNbt(
                    user.get(ResourcePackStorage.class).getTexts().get("item.banner.illager_captain.name")));
            }

            if (bedrockTag.get("Trim") instanceof CompoundTag trim) {
                final int material = registryId("minecraft:trim_material", trim.getString("Material", ""));
                final int pattern = registryId("minecraft:trim_pattern", trim.getString("Pattern", ""));
                if (material != -1 && pattern != -1) {
                    javaItem.dataContainer().set(StructuredDataKey.TRIM26_3, new ArmorTrim26_3(Holder.of(material), Holder.of(pattern)));
                }
            }

            if (bedrockTag.get("Fireworks") instanceof CompoundTag fireworks) {
                final List<FireworkExplosion> explosions = new ArrayList<>();
                if (fireworks.get("Explosions") instanceof ListTag<?> list) {
                    for (Object explosion : list) {
                        if (explosion instanceof CompoundTag explosionTag) {
                            explosions.add(ItemVariants.explosion(explosionTag, 0));
                        }
                    }
                }
                javaItem.dataContainer().set(StructuredDataKey.FIREWORKS,
                    new Fireworks(Math.max(0, fireworks.getByte("Flight", (byte) 1)), explosions.toArray(new FireworkExplosion[0])));
            }

            if (bedrockTag.get("sherds") instanceof ListTag<?> sherds && sherds.size() == 4) {
                final Item[] sides = new Item[4]; // back, left, right, front
                for (int i = 0; i < sides.length; i++) {
                    final String sherd = DecoratedPotBlockEntityRewriter.javaSherd(sherds.get(i));
                    sides[i] = new StructuredItem(BedrockProtocol.MAPPINGS.getJavaItems().get(sherd), 1, ProtocolConstants.createStructuredDataContainer());
                }
                javaItem.dataContainer().set(VersionedTypes.V26_4.structuredDataKeys().potDecorations, new PotDecorations26_3(sides[0], sides[1], sides[2], sides[3]));
            }

            if (bedrockTag.get("pages") instanceof ListTag<?> pages) {
                handleBook(bedrockTag, pages, javaItem);
            }

            if (bedrockTag.get("ench") instanceof ListTag<?> enchantments) {

                final StructuredData<Enchantments> enchantmentsData = javaItem.dataContainer().getData(StructuredDataKey.ENCHANTMENTS1_21_5);
                final Enchantments javaEnchantments;
                if (enchantmentsData == null || enchantmentsData.isEmpty()) {
                    javaEnchantments = new Enchantments(true);
                } else {
                    javaEnchantments = enchantmentsData.value();
                }

                //TODO: Empty list gives an enchantment glint, but no entries in lore
                for (Tag enchantment : enchantments) {
                    if (enchantment instanceof CompoundTag compoundTag) {
                        //id and lvl must be a short. Else bedrock defaults to protection (id 0) and lvl 0 (TODO: implement the fallback)
                        if (compoundTag.get("id") instanceof ShortTag idTag && compoundTag.get("lvl") instanceof ShortTag levelTag) {
                            final Enchant_Type bedrockId = Enchant_Type.getByValue(idTag.asInt());
                            final int level = levelTag.asInt();

                            if (bedrockId == null) {
                                ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Unknown enchantment with id " + idTag.asInt() + " and level " + level);
                                continue;
                            }

                            final String javaEnchantmentId = BedrockProtocol.MAPPINGS.getBedrockToJavaEnchantments().get(bedrockId);

                            //Update the java item with the enchantment
                            if (javaEnchantmentId != null) {
                                final CompoundTag enchantmentsRegistry = (CompoundTag) BedrockProtocol.MAPPINGS.getJavaRegistries().get("minecraft:enchantment");
                                final CompoundTag enchantmentEntry = (CompoundTag) enchantmentsRegistry.get(javaEnchantmentId);
                                if (enchantmentEntry == null) {
                                    ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Enchantment entry is null for enchantment " + javaEnchantmentId);
                                } else {
                                    final int javaId = RegistryUtil.getRegistryIndex(enchantmentsRegistry, enchantmentEntry);
                                    javaEnchantments.add(javaId, level);
                                }
                            } else {
                                ViaBedrock.getPlatform().getLogger().log(Level.WARNING, "Unknown enchantment with id " + bedrockId + " and level " + level);
                            }
                        }
                    }
                }

                // Java's anvil only applies books whose enchantments are stored
                javaItem.dataContainer().set(javaItem.identifier() == BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:enchanted_book")
                    ? StructuredDataKey.STORED_ENCHANTMENTS1_21_5 : StructuredDataKey.ENCHANTMENTS1_21_5, javaEnchantments);
            }

        }
    }

    /**
     * @return the network id of the enchantment on the Java side or -1 if it has none
     */
    public static int javaEnchantmentId(final Enchant_Type type) {
        final CompoundTag registry = (CompoundTag) BedrockProtocol.MAPPINGS.getJavaRegistries().get("minecraft:enchantment");
        final String identifier = BedrockProtocol.MAPPINGS.getBedrockToJavaEnchantments().get(type);
        return identifier != null && registry.get(identifier) instanceof CompoundTag entry ? RegistryUtil.getRegistryIndex(registry, entry) : -1;
    }

    private static void handleBook(final CompoundTag bedrockTag, final ListTag<?> pages, final Item javaItem) {
        final List<String> texts = new ArrayList<>();
        for (Object page : pages) {
            texts.add(page instanceof CompoundTag pageTag ? pageTag.getString("text", "") : "");
        }
        if (javaItem.identifier() == BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:writable_book")) {
            javaItem.dataContainer().set(StructuredDataKey.WRITABLE_BOOK_CONTENT, new WritableBook(
                texts.stream().map(text -> new FilterableString(text, null)).toArray(FilterableString[]::new)));
        } else if (javaItem.identifier() == BedrockProtocol.MAPPINGS.getJavaItems().get("minecraft:written_book")) {
            final String title = bedrockTag.getString("title", "");
            javaItem.dataContainer().set(StructuredDataKey.WRITTEN_BOOK_CONTENT, new WrittenBook(
                new FilterableString(title.length() > 32 ? title.substring(0, 32) : title, null), bedrockTag.getString("author", ""),
                Math.max(0, Math.min(3, bedrockTag.getInt("generation", 0))),
                texts.stream().map(text -> new FilterableComponent(new StringTag(text), null)).toArray(FilterableComponent[]::new), true));
        }
    }

    private static int registryId(final String registry, final String name) {
        return List.copyOf(((CompoundTag) BedrockProtocol.MAPPINGS.getJavaRegistries().get(registry)).keySet())
            .indexOf(name.indexOf(':') == -1 ? "minecraft:" + name : name);
    }

    private ItemDataRewriter() {
    }

}
