package dev.editionswitch.ui;

import dev.editionswitch.EditionSwitch;
import dev.editionswitch.core.ModJar;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.Identifier;

/** Notes which mods add blocks, items or creatures. Those can't work on a Bedrock server. */
public final class ContentMods {
    private static boolean checked;

    private ContentMods() {
    }

    public static void check() {
        if (checked) {
            return;
        }
        checked = true;
        Set<String> namespaces = new HashSet<>();
        for (var registry : List.of(BuiltInRegistries.BLOCK, BuiltInRegistries.ITEM, BuiltInRegistries.ENTITY_TYPE)) {
            for (Identifier id : registry.keySet()) {
                namespaces.add(id.getNamespace());
            }
        }
        namespaces.remove(Identifier.DEFAULT_NAMESPACE);
        boolean changed = false;
        for (ModJar mod : EditionSwitch.mods()) {
            if (mod.enabled() && mod.provided().stream().anyMatch(namespaces::contains)) {
                changed |= EditionSwitch.settings().contentMods.add(mod.id());
            }
        }
        if (changed) {
            EditionSwitch.save();
        }
    }
}
