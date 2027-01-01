package net.raphimc.viabedrock.protocol.rewriter.item;

import com.viaversion.nbt.tag.CompoundTag;
import com.viaversion.nbt.tag.ListTag;
import com.viaversion.nbt.tag.StringTag;
import net.raphimc.viabedrock.api.util.MoLangEngine;
import net.raphimc.viabedrock.protocol.BedrockProtocol;
import team.unnamed.mocha.runtime.Scope;
import team.unnamed.mocha.runtime.value.Function;
import team.unnamed.mocha.runtime.value.MutableObjectBinding;
import team.unnamed.mocha.runtime.value.Value;

import java.io.IOException;
import java.util.HashSet;
import java.util.Set;

@SuppressWarnings("UnstableApiUsage")
public final class ItemTags {

    private ItemTags() {
    }

    /** @param components what the server sent about the item or null */
    public static Set<String> of(final String identifier, final CompoundTag components) {
        final Set<String> tags = new HashSet<>(BedrockProtocol.MAPPINGS.getBedrockItemTags().getOrDefault(identifier, Set.of()));
        if (components != null) {
            if (components.get("item_properties") instanceof CompoundTag properties) {
                add(tags, properties.get("item_tags"));
            }
            if (components.get("minecraft:tags") instanceof CompoundTag component) {
                add(tags, component.get("tags"));
            }
        }
        return tags;
    }

    private static void add(final Set<String> tags, final Object list) {
        if (list instanceof ListTag<?> names) {
            for (final Object name : names) {
                if (name instanceof StringTag tag) {
                    tags.add(tag.getValue());
                }
            }
        }
    }

    /** @param expression for example q.any_tag('minecraft:planks') */
    public static boolean matches(final String expression, final Set<String> tags) {
        if (expression.length() > 4096) {
            return false;
        }
        final Function<Void> all = (context, arguments) -> {
            boolean matches = true;
            for (int i = arguments.length(); i > 0; i--) {
                matches &= tags.contains(arguments.next().eval().getAsString());
            }
            return Value.of(matches);
        };
        final Function<Void> any = (context, arguments) -> {
            boolean matches = false;
            for (int i = arguments.length(); i > 0; i--) {
                matches |= tags.contains(arguments.next().eval().getAsString());
            }
            return Value.of(matches);
        };
        final MutableObjectBinding query = new MutableObjectBinding();
        query.set("all_tags", all);
        query.set("any_tag", any);
        final Scope scope = Scope.create();
        scope.set("query", query);
        scope.set("q", query);
        try {
            return MoLangEngine.eval(scope, expression).getAsBoolean();
        } catch (final IOException | RuntimeException e) {
            return false;
        }
    }

}
