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
package net.raphimc.viabedrock.protocol.rewriter.resourcepack;

import com.viaversion.viaversion.libs.gson.JsonObject;
import com.viaversion.viaversion.api.minecraft.item.data.ItemModel;
import com.viaversion.viaversion.util.Key;
import net.raphimc.viabedrock.api.resourcepack.content.Content;
import net.raphimc.viabedrock.api.resourcepack.definition.EntityDefinitions;
import net.raphimc.viabedrock.api.util.StringUtil;
import net.raphimc.viabedrock.protocol.storage.ResourcePackStorage;

import java.awt.image.BufferedImage;
import java.util.function.Consumer;
import java.util.function.Supplier;

/** Draws the eggs of custom mobs that only have two colors. */
public class SpawnEggResourceRewriter extends ItemModelResourceRewriter {

    private static final String SUB_FOLDER = "spawn_eggs";
    // B is the main color, O the spots and the lowercase letters are their shaded versions
    private static final String[] EGG = {
        "................",
        "......BBBb......",
        ".....BBBOOb.....",
        "....BBBBOObb....",
        "....BOBBBBbb....",
        "...BOOOBBBBbb...",
        "...BBOBBBOBbb...",
        "...BBBBBOOObb...",
        "..BBOBBBBOBBob..",
        "..BOOBBBBBBoob..",
        "..BBBBOOBBBbbb..",
        "..BBBBOOOBBbbb..",
        "...BOBBOBBOob...",
        "...bbBBBBBobb...",
        "....bbbbbbbb....",
        "................"};

    public SpawnEggResourceRewriter() {
        super(SUB_FOLDER);
    }

    public static ItemModel getItemModel(final String identifier) {
        return new ItemModel(Key.of("viabedrock", SUB_FOLDER + '/' + StringUtil.makeIdentifierValueSafe(identifier)));
    }

    @Override
    public void submitTasks(final ResourcePackStorage storage, final Consumer<Supplier<Content>> submitter) {
        storage.getEntities().spawnEggs().forEach((identifier, egg) -> {
            if (!identifier.startsWith("minecraft:") && egg.texture() == null) {
                submitter.accept(() -> this.convert(identifier, egg));
            }
        });
    }

    private Content convert(final String identifier, final EntityDefinitions.SpawnEgg egg) {
        final ItemModelContent output = new ItemModelContent(identifier);
        final String texture = this.getJavaTexturePath(identifier);
        output.putPngImage("assets/viabedrock/textures/" + texture + ".png", draw(egg.baseColor(), egg.overlayColor()));
        final JsonObject textures = new JsonObject();
        textures.addProperty("layer0", "viabedrock:" + texture);
        final JsonObject model = new JsonObject();
        model.addProperty("parent", "minecraft:item/generated");
        model.add("textures", textures);
        output.putModel("egg", model);
        output.generateItemDefinition();
        return output;
    }

    static BufferedImage draw(final int base, final int overlay) {
        final BufferedImage image = new BufferedImage(16, 16, BufferedImage.TYPE_INT_ARGB);
        for (int y = 0; y < 16; y++) {
            for (int x = 0; x < 16; x++) {
                final char pixel = EGG[y].charAt(x);
                if (pixel != '.') {
                    final int color = Character.toUpperCase(pixel) == 'B' ? base : overlay;
                    image.setRGB(x, y, 0xFF000000 | (Character.isLowerCase(pixel) ? (color >> 1 & 0x7F7F7F) + (color >> 2 & 0x3F3F3F) : color));
                }
            }
        }
        return image;
    }

}
