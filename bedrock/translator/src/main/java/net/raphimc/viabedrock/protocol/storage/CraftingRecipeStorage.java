/*
 * This file is part of ViaBedrock - https://github.com/RaphiMC/ViaBedrock
 * Copyright (C) 2023-2026 RK_01/RaphiMC and contributors
 *
 * This program is free software: you can redistribute it and/or modify
 * it under the terms of the GNU General Public License as published by
 * the Free Software Foundation, either version 3 of the License, or
 * (at your option) any later version.
 */
package net.raphimc.viabedrock.protocol.storage;

import net.raphimc.viabedrock.protocol.rewriter.item.ItemTags;
import com.viaversion.viaversion.api.connection.StoredObject;
import com.viaversion.viaversion.api.connection.UserConnection;
import com.viaversion.viaversion.api.protocol.packet.PacketWrapper;
import com.viaversion.viaversion.api.type.Type;
import com.viaversion.viaversion.api.type.Types;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import net.raphimc.viabedrock.protocol.model.BedrockItem;
import net.raphimc.viabedrock.protocol.rewriter.ItemRewriter;
import net.raphimc.viabedrock.protocol.types.BedrockTypes;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.UUID;
import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.viaversion.api.minecraft.HolderSet;
import com.viaversion.viaversion.api.type.types.version.VersionedTypes;
import com.viaversion.viaversion.protocols.v26_3to26_4.packet.ClientboundPackets26_4;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/** Tracks the shaped and shapeless recipes needed to turn Java result-slot clicks into Bedrock stack requests. */
public final class CraftingRecipeStorage extends StoredObject {

    private static final int WILDCARD_AUX_VALUE = 32767;
    /** Bedrock identifies its built-in recipes by a fixed id. */
    public static final String EXTEND_MAP = "8b36268c-1829-483c-a0f1-993b7156a8f2";
    public static final String CLONE_MAP = "442d85ed-8272-4543-a6f1-418f90ded05d";
    public static final String LOCK_MAP = "602234e4-cac1-4353-8bb7-b1ebff70024b";

    private final BedrockRecipeBook book = new BedrockRecipeBook(this);
    private final Map<Integer, Recipe> recipes = new LinkedHashMap<>();
    private Map<Integer, String> identifiers = Map.of();
    private final Map<Integer, Smithing> smithing = new LinkedHashMap<>();
    private final Map<String, Integer> multiRecipes = new HashMap<>();
    private final Map<String, String> trimPatterns = new HashMap<>();
    private final Map<String, String> trimMaterials = new HashMap<>();
    private List<Cut> cuts = List.of();

    public CraftingRecipeStorage(final UserConnection user) {
        super(user);
    }

    public BedrockRecipeBook book() {
        return this.book;
    }

    Iterable<Recipe> recipes() {
        return this.recipes.values();
    }

    public void read(final PacketWrapper wrapper) {
        final ItemRewriter items = this.user().get(ItemRewriter.class);
        this.read(wrapper, items.itemType(), items.getItems().inverse());
        this.book.sync();
        this.sendJavaStationRecipes(items);
    }

    /** Java needs these to know what fits into a smithing table and which buttons a stonecutter has. */
    private void sendJavaStationRecipes(final ItemRewriter items) {
        this.cuts = new ArrayList<>();
        for (Recipe recipe : this.recipes.values()) {
            if (recipe.station().equals("stonecutter") && recipe.ingredients().size() == 1 && !items.javaItem(recipe.output().copy()).isEmpty()) {
                final int[] inputs = BedrockRecipeBook.javaChoices(items, recipe.ingredients().get(0));
                if (inputs.length != 0) {
                    this.cuts.add(new Cut(recipe.networkId(), recipe.output(), inputs));
                }
            }
        }

        final PacketWrapper updateRecipes = PacketWrapper.create(ClientboundPackets26_4.UPDATE_RECIPES, this.user());
        updateRecipes.write(Types.VAR_INT, 4); // item sets
        for (int slot = 0; slot < 3; slot++) {
            final Set<Integer> accepted = new LinkedHashSet<>();
            for (Smithing recipe : this.smithing.values()) {
                for (int id : BedrockRecipeBook.javaChoices(items, recipe.ingredient(slot))) {
                    accepted.add(id);
                }
            }
            updateRecipes.write(Types.STRING, "minecraft:smithing_" + (slot == 0 ? "template" : slot == 1 ? "base" : "addition")); // name
            updateRecipes.write(Types.VAR_INT_ARRAY_PRIMITIVE, accepted.stream().mapToInt(Integer::intValue).toArray()); // items
        }
        // Java starts to eat a food that it doesn't know can be cooked. A potato then never reaches the campfire.
        final Set<Integer> campfire = new LinkedHashSet<>();
        for (Recipe recipe : this.recipes.values()) {
            if (recipe.station().equals("campfire") || recipe.station().equals("soul_campfire")) {
                for (Ingredient ingredient : recipe.ingredients()) {
                    for (int id : BedrockRecipeBook.javaChoices(items, ingredient)) {
                        campfire.add(id);
                    }
                }
            }
        }
        updateRecipes.write(Types.STRING, "minecraft:campfire_input"); // name
        updateRecipes.write(Types.VAR_INT_ARRAY_PRIMITIVE, campfire.stream().mapToInt(Integer::intValue).toArray()); // items
        updateRecipes.write(Types.VAR_INT, this.cuts.size()); // stonecutter recipes
        for (Cut cut : this.cuts) {
            updateRecipes.write(Types.HOLDER_SET, HolderSet.of(cut.javaInputs())); // ingredient
            updateRecipes.write(Types.VAR_INT, 5); // item stack template
            updateRecipes.write(VersionedTypes.V26_4.itemTemplate(), items.javaItem(cut.output().copy())); // result
        }
        updateRecipes.send(BedrockProtocol.class);
    }

    public void readTrims(final PacketWrapper wrapper) {
        final int patterns = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < patterns; i++) {
            final String item = wrapper.read(BedrockTypes.STRING);
            this.trimPatterns.put(item, wrapper.read(BedrockTypes.STRING));
        }
        final int materials = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < materials; i++) {
            final String material = wrapper.read(BedrockTypes.STRING);
            wrapper.read(BedrockTypes.STRING); // color
            this.trimMaterials.put(wrapper.read(BedrockTypes.STRING), material);
        }
    }

    /** @return the network id or 0 if the server doesn't have the recipe */
    public int multiRecipe(final String uuid) {
        return this.multiRecipes.getOrDefault(uuid, 0);
    }

    public List<Cut> stonecutting(final int javaInput) {
        return this.cuts.stream().filter(cut -> Arrays.stream(cut.javaInputs()).anyMatch(id -> id == javaInput)).toList();
    }

    public boolean acceptsSmithing(final int slot, final BedrockItem item) {
        return this.smithing.values().stream().anyMatch(recipe -> this.matches(recipe.ingredient(slot), item));
    }

    public SmithingMatch findSmithing(final BedrockItem template, final BedrockItem base, final BedrockItem addition) {
        for (Smithing recipe : this.smithing.values()) {
            if (template.isEmpty() || base.isEmpty() || addition.isEmpty() || !this.matches(recipe.template(), template)
                || !this.matches(recipe.base(), base) || !this.matches(recipe.addition(), addition)) {
                continue;
            }
            final CompoundTag tag = base.tag() != null ? base.tag().copy() : new CompoundTag();
            final BedrockItem result;
            if (recipe.output() != null) {
                result = recipe.output().copy(); // an upgrade keeps enchantments, name and damage
            } else {
                final CompoundTag trim = new CompoundTag();
                trim.putString("Material", this.trimMaterials.getOrDefault(this.identifiers.get(addition.identifier()), ""));
                trim.putString("Pattern", this.trimPatterns.getOrDefault(this.identifiers.get(template.identifier()), ""));
                if (trim.equals(tag.get("Trim"))) {
                    return null;
                }
                tag.put("Trim", trim);
                result = base.copy();
            }
            result.setTag(tag.isEmpty() ? null : tag);
            result.setAmount(1);
            return new SmithingMatch(recipe.networkId(), result);
        }
        return null;
    }

    void read(final PacketWrapper wrapper, final Type<BedrockItem> itemType, final Map<Integer, String> identifiers) {
        // The reset flag follows all eleven lists. A recipe unlock (including Geyser's
        // single-recipe updates) must not invalidate unrelated recipes already in use.
        final List<Recipe> batch = new ArrayList<>();
        final int shapedCount = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < shapedCount; i++) {
            batch.add(this.readShaped(wrapper, itemType));
        }
        final int shapelessCount = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < shapelessCount; i++) {
            batch.add(this.readShapeless(wrapper, itemType));
        }
        final Map<Integer, Smithing> smithing = new LinkedHashMap<>();
        final Map<String, Integer> multiRecipes = new HashMap<>();
        this.readOtherRecipes(wrapper, itemType, smithing, multiRecipes, batch);
        if (wrapper.read(Types.BOOLEAN)) {
            this.recipes.clear();
            this.smithing.clear();
            this.multiRecipes.clear();
            this.book.resetChoices();
        }
        this.identifiers = identifiers;
        this.smithing.putAll(smithing);
        this.multiRecipes.putAll(multiRecipes);
        for (Recipe recipe : batch) {
            this.recipes.put(recipe.networkId(), recipe);
        }
    }

    // Decode the non-grid lists to reach cleanRecipes without treating chemistry,
    // smithing or brewing recipes as valid crafting table inputs.
    private void readOtherRecipes(final PacketWrapper wrapper, final Type<BedrockItem> itemType,
                                  final Map<Integer, Smithing> smithing, final Map<String, Integer> multiRecipes, final List<Recipe> batch) {
        final int multi = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < multi; i++) {
            final UUID uuid = new UUID(wrapper.read(BedrockTypes.LONG_LE), wrapper.read(BedrockTypes.LONG_LE));
            multiRecipes.put(uuid.toString(), wrapper.read(BedrockTypes.UNSIGNED_VAR_INT));
        }
        for (int group = 0; group < 2; group++) { // user and chemistry shapeless
            final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
            for (int i = 0; i < count; i++) {
                final Recipe recipe = this.readShapeless(wrapper, itemType);
                if (group == 0) { // for example dyeing a shulker box, which keeps what is inside
                    batch.add(recipe);
                }
            }
        }
        final int chemistry = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < chemistry; i++) {
            this.readShaped(wrapper, itemType);
        }
        this.readSmithing(wrapper, itemType, smithing, true);
        this.readSmithing(wrapper, itemType, smithing, false);
        readMixes(wrapper, 6); // potion mix: input, reagent and output with metadata
        readMixes(wrapper, 3); // container mix: three item ids
        final int reducers = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < reducers; i++) {
            wrapper.read(BedrockTypes.VAR_INT);
            readMixes(wrapper, 2); // material outputs: id and count
        }
    }

    private void readSmithing(final PacketWrapper wrapper, final Type<BedrockItem> itemType, final Map<Integer, Smithing> smithing, final boolean transform) {
        final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < count; i++) {
            wrapper.read(BedrockTypes.STRING);
            final Ingredient template = this.readIngredient(wrapper);
            final Ingredient base = this.readIngredient(wrapper);
            final Ingredient addition = this.readIngredient(wrapper);
            final BedrockItem output = transform ? wrapper.read(itemType) : null;
            wrapper.read(BedrockTypes.STRING); // station
            final int networkId = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
            smithing.put(networkId, new Smithing(networkId, template, base, addition, output));
        }
    }

    private static void readMixes(final PacketWrapper wrapper, final int fields) {
        final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        for (int i = 0; i < count; i++) {
            for (int field = 0; field < fields; field++) {
                wrapper.read(BedrockTypes.VAR_INT);
            }
        }
    }

    /** @param stations the recipe tags of the table that is used */
    public Match find(final BedrockItem output, final BedrockItem[] gridItems, final int[] gridSlots, final int gridWidth, final Set<String> stations) {
        for (Recipe recipe : this.recipes.values()) {
            if (!stations.contains(recipe.station())) {
                continue;
            }
            if (!sameItem(recipe.output(), output) || recipe.output().amount() != output.amount()) {
                continue;
            }

            final Match match = this.match(recipe, gridItems, gridSlots, gridWidth);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    public Match find(final BedrockItem[] gridItems, final int[] gridSlots, final int gridWidth, final Set<String> stations) {
        for (Recipe recipe : this.recipes.values()) {
            if (!stations.contains(recipe.station())) {
                continue;
            }
            final Match match = this.match(recipe, gridItems, gridSlots, gridWidth);
            if (match != null) {
                return match;
            }
        }
        return null;
    }

    private Match match(final Recipe recipe, final BedrockItem[] gridItems, final int[] gridSlots, final int gridWidth) {
        final List<ConsumedSlot> consumed = recipe.shaped()
            ? this.matchShaped(recipe, gridItems, gridSlots, gridWidth)
            : this.matchShapeless(recipe, gridItems, gridSlots);
        return consumed != null ? new Match(recipe.networkId(), recipe.output().copy(), recipe.extraOutputs(), consumed) : null;
    }

    private Recipe readShaped(final PacketWrapper wrapper, final Type<BedrockItem> itemType) {
        final String name = wrapper.read(BedrockTypes.STRING);
        final int width = wrapper.read(BedrockTypes.VAR_INT);
        final int height = wrapper.read(BedrockTypes.VAR_INT);
        final List<Ingredient> ingredients = this.readIngredients(wrapper);
        if (ingredients.size() != width * height) {
            throw new IllegalStateException("Invalid shaped recipe ingredient count: " + ingredients.size() + " != " + (width * height));
        }
        final List<BedrockItem> outputs = this.readOutputs(wrapper, itemType);
        wrapper.read(BedrockTypes.LONG_LE); // UUID most-significant bits
        wrapper.read(BedrockTypes.LONG_LE); // UUID least-significant bits
        final String station = wrapper.read(BedrockTypes.STRING);
        wrapper.read(BedrockTypes.VAR_INT); // priority
        final boolean assumeSymmetry = wrapper.read(Types.BOOLEAN);
        final int unlock = this.readOptionalRequirement(wrapper);
        final int networkId = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        return new Recipe(networkId, name, station, unlock, width, height, ingredients, outputs.get(0), outputs.subList(1, outputs.size()), true, assumeSymmetry);
    }

    private Recipe readShapeless(final PacketWrapper wrapper, final Type<BedrockItem> itemType) {
        final String name = wrapper.read(BedrockTypes.STRING);
        final List<Ingredient> ingredients = this.readIngredients(wrapper);
        final List<BedrockItem> outputs = this.readOutputs(wrapper, itemType);
        wrapper.read(BedrockTypes.LONG_LE); // UUID most-significant bits
        wrapper.read(BedrockTypes.LONG_LE); // UUID least-significant bits
        final String station = wrapper.read(BedrockTypes.STRING);
        wrapper.read(BedrockTypes.VAR_INT); // priority
        final int unlock = this.readOptionalRequirement(wrapper);
        final int networkId = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        return new Recipe(networkId, name, station, unlock, 0, 0, ingredients, outputs.get(0), outputs.subList(1, outputs.size()), false, false);
    }

    /** @return at least one item. Any further ones are extra results, like the empty buckets of a cake */
    private List<BedrockItem> readOutputs(final PacketWrapper wrapper, final Type<BedrockItem> itemType) {
        final int outputCount = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        final List<BedrockItem> outputs = new ArrayList<>(Math.max(1, outputCount));
        for (int i = 0; i < outputCount; i++) {
            outputs.add(wrapper.read(itemType)); // NetworkItemInstanceDescriptorData
        }
        if (outputs.isEmpty()) {
            outputs.add(BedrockItem.empty());
        }
        return outputs;
    }

    private List<Ingredient> readIngredients(final PacketWrapper wrapper) {
        final int count = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        final List<Ingredient> ingredients = new ArrayList<>(count);
        for (int i = 0; i < count; i++) {
            ingredients.add(this.readIngredient(wrapper));
        }
        return ingredients;
    }

    private Ingredient readIngredient(final PacketWrapper wrapper) {
        final int mappedType = wrapper.read(BedrockTypes.UNSIGNED_VAR_INT);
        if (mappedType == 0) {
            wrapper.read(BedrockTypes.VAR_INT); // invalid descriptor auxiliary value
            final int count = wrapper.read(BedrockTypes.VAR_INT);
            return new Ingredient(IngredientType.EMPTY, null, 0, count);
        }

        final String serializedType = wrapper.read(BedrockTypes.STRING);
        final IngredientType type;
        final String value;
        final int aux;
        switch (serializedType) {
            case "name" -> {
                type = IngredientType.ITEM;
                value = wrapper.read(BedrockTypes.STRING);
                aux = wrapper.read(BedrockTypes.VAR_INT);
            }
            case "item_tag" -> {
                type = IngredientType.TAG;
                value = wrapper.read(BedrockTypes.STRING);
                aux = wrapper.read(BedrockTypes.VAR_INT);
            }
            case "molang" -> {
                type = IngredientType.MOLANG;
                value = wrapper.read(BedrockTypes.STRING);
                wrapper.read(BedrockTypes.SHORT_LE); // MoLang version
                aux = 0;
            }
            default -> throw new IllegalStateException("Unknown recipe ingredient descriptor: " + serializedType);
        }
        return new Ingredient(type, value, aux, wrapper.read(BedrockTypes.VAR_INT));
    }

    private int readOptionalRequirement(final PacketWrapper wrapper) {
        if (!wrapper.read(Types.BOOLEAN)) {
            return -1;
        }
        final int unlock = wrapper.read(BedrockTypes.VAR_INT); // unlocking context
        if (wrapper.read(Types.BOOLEAN)) {
            this.readIngredients(wrapper);
        }
        return unlock;
    }

    private List<ConsumedSlot> matchShaped(final Recipe recipe, final BedrockItem[] gridItems, final int[] gridSlots, final int gridWidth) {
        if (recipe.width() > gridWidth || recipe.height() > gridWidth) {
            return null;
        }
        for (boolean mirrored : recipe.assumeSymmetry() ? new boolean[]{false, true} : new boolean[]{false}) {
            for (int offsetY = 0; offsetY <= gridWidth - recipe.height(); offsetY++) {
                for (int offsetX = 0; offsetX <= gridWidth - recipe.width(); offsetX++) {
                    final List<ConsumedSlot> consumed = new ArrayList<>();
                    boolean matches = true;
                    for (int gridY = 0; gridY < gridWidth && matches; gridY++) {
                        for (int gridX = 0; gridX < gridWidth; gridX++) {
                            Ingredient ingredient = Ingredient.EMPTY;
                            if (gridX >= offsetX && gridX < offsetX + recipe.width() && gridY >= offsetY && gridY < offsetY + recipe.height()) {
                                int recipeX = gridX - offsetX;
                                if (mirrored) {
                                    recipeX = recipe.width() - recipeX - 1;
                                }
                                ingredient = recipe.ingredients().get((gridY - offsetY) * recipe.width() + recipeX);
                            }
                            final int index = gridY * gridWidth + gridX;
                            if (!this.matches(ingredient, gridItems[index])) {
                                matches = false;
                                break;
                            }
                            if (ingredient.type() != IngredientType.EMPTY) {
                                consumed.add(new ConsumedSlot(gridSlots[index], ingredient.count()));
                            }
                        }
                    }
                    if (matches) {
                        return consumed;
                    }
                }
            }
        }
        return null;
    }

    private List<ConsumedSlot> matchShapeless(final Recipe recipe, final BedrockItem[] gridItems, final int[] gridSlots) {
        final List<Integer> occupied = new ArrayList<>();
        for (int i = 0; i < gridItems.length; i++) {
            if (!gridItems[i].isEmpty()) {
                occupied.add(i);
            }
        }
        final List<Ingredient> ingredients = recipe.ingredients().stream().filter(i -> i.type() != IngredientType.EMPTY).toList();
        if (occupied.size() != ingredients.size()) {
            return null;
        }

        final int[] assignedSlots = new int[ingredients.size()];
        final boolean[] used = new boolean[occupied.size()];
        if (!this.matchShapelessIngredient(0, ingredients, occupied, gridItems, used, assignedSlots)) {
            return null;
        }

        final List<ConsumedSlot> consumed = new ArrayList<>(ingredients.size());
        for (int i = 0; i < ingredients.size(); i++) {
            consumed.add(new ConsumedSlot(gridSlots[assignedSlots[i]], ingredients.get(i).count()));
        }
        return consumed;
    }

    private boolean matchShapelessIngredient(final int ingredientIndex, final List<Ingredient> ingredients, final List<Integer> occupied,
                                             final BedrockItem[] gridItems, final boolean[] used, final int[] assignedSlots) {
        if (ingredientIndex == ingredients.size()) {
            return true;
        }
        for (int i = 0; i < occupied.size(); i++) {
            if (used[i]) {
                continue;
            }
            final int gridIndex = occupied.get(i);
            if (!this.matches(ingredients.get(ingredientIndex), gridItems[gridIndex])) {
                continue;
            }
            used[i] = true;
            assignedSlots[ingredientIndex] = gridIndex;
            if (this.matchShapelessIngredient(ingredientIndex + 1, ingredients, occupied, gridItems, used, assignedSlots)) {
                return true;
            }
            used[i] = false;
        }
        return false;
    }

    boolean matches(final Ingredient ingredient, final BedrockItem item) {
        if (ingredient.type() == IngredientType.EMPTY) {
            return item.isEmpty();
        }
        if (item.isEmpty() || item.amount() < ingredient.count()) {
            return false;
        }

        final String identifier = this.identifiers.get(item.identifier());
        if (identifier == null) {
            return false;
        }
        return switch (ingredient.type()) {
            case ITEM -> ingredient.value().equals(identifier) && (ingredient.aux() == WILDCARD_AUX_VALUE || ingredient.aux() == item.data());
            case TAG -> this.tags(identifier).contains(ingredient.value());
            case MOLANG -> ItemTags.matches(ingredient.value(), this.tags(identifier));
            case EMPTY -> false;
        };
    }

    private Set<String> tags(final String identifier) {
        final ItemRewriter items = this.user() != null ? this.user().get(ItemRewriter.class) : null;
        return ItemTags.of(identifier, items != null ? items.components(identifier) : null);
    }

    private static boolean sameItem(final BedrockItem first, final BedrockItem second) {
        return !first.isEmpty() && !second.isEmpty() && first.identifier() == second.identifier() && first.data() == second.data();
    }

    enum IngredientType {
        EMPTY,
        ITEM,
        TAG,
        MOLANG
    }

    record Ingredient(IngredientType type, String value, int aux, int count) {

        private static final Ingredient EMPTY = new Ingredient(IngredientType.EMPTY, null, 0, 0);

        Ingredient {
            // Some Bedrock descriptors carry metadata in the name as well as the auxiliary field.
            if (type == IngredientType.ITEM && value.lastIndexOf(':') > value.indexOf(':')) {
                final int delimiter = value.lastIndexOf(':');
                try {
                    final int suffix = Integer.parseInt(value.substring(delimiter + 1));
                    if (suffix >= 0 && suffix <= WILDCARD_AUX_VALUE) {
                        value = value.substring(0, delimiter);
                        if (aux == WILDCARD_AUX_VALUE || aux == 0) {
                            aux = suffix;
                        }
                    }
                } catch (final NumberFormatException ignored) {
                    // Preserve non-numeric custom identifiers.
                }
            }
        }
    }

    record Recipe(int networkId, String name, String station, int unlock, int width, int height, List<Ingredient> ingredients,
                  BedrockItem output, List<BedrockItem> extraOutputs, boolean shaped, boolean assumeSymmetry) {
    }

    /** @param output the upgraded item, or null if the recipe adds a trim */
    private record Smithing(int networkId, Ingredient template, Ingredient base, Ingredient addition, BedrockItem output) {
        Ingredient ingredient(final int slot) {
            return slot == 0 ? this.template : slot == 1 ? this.base : this.addition;
        }
    }

    public record SmithingMatch(int networkId, BedrockItem result) {
    }

    public record Cut(int networkId, BedrockItem output, int[] javaInputs) {
    }

    public record ConsumedSlot(int slot, int count) {
    }

    public record Match(int networkId, BedrockItem output, List<BedrockItem> extraOutputs, List<ConsumedSlot> consumedSlots) {
    }

}
