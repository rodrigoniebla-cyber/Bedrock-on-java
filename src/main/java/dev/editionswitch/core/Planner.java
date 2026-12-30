package dev.editionswitch.core;

import java.util.ArrayList;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Predicate;

/** Works out which mod files have to be turned on or off for an edition. */
public final class Planner {
    public static final String OWN_ID = "edition_switch";
    static final Set<String> BEDROCK_MODS = Set.of("viafabricplus", "viafabricplus-bedrock", "viafabricpluspeaks");

    /** @param turnOff files to turn off, @param turnOn files to turn on */
    public record Plan(List<ModJar> turnOff, List<ModJar> turnOn) {
        public boolean isEmpty() {
            return turnOff.isEmpty() && turnOn.isEmpty();
        }

        /** Mods are turned off before others are turned on, so that conflicting mods are never active together. */
        public List<ModFiles.Move> moves() {
            List<ModFiles.Move> moves = new ArrayList<>();
            for (ModJar mod : turnOff()) {
                moves.add(new ModFiles.Move(mod.file(), mod.file().resolveSibling(mod.file().getFileName() + ModScanner.OFF_SUFFIX)));
            }
            for (ModJar mod : turnOn()) {
                String name = mod.file().getFileName().toString();
                moves.add(new ModFiles.Move(mod.file(), mod.file().resolveSibling(name.substring(0, name.length() - ModScanner.OFF_SUFFIX.length()))));
            }
            return moves;
        }
    }

    private Planner() {
    }

    public static Rule defaultRule(ModJar mod, Settings settings) {
        if (BEDROCK_MODS.contains(mod.id()) || mod.depends().stream().anyMatch(BEDROCK_MODS::contains)) {
            return Rule.BEDROCK;
        }
        return settings.contentMods.contains(mod.id()) ? Rule.JAVA : Rule.BOTH;
    }

    public static Rule rule(ModJar mod, Settings settings) {
        Rule chosen = settings.rules.get(mod.id());
        return chosen != null ? chosen : defaultRule(mod, settings);
    }

    public static Plan plan(List<ModJar> mods, Settings settings, Edition edition) {
        // One file per mod: the active one, or else the newest copy that we turned off ourselves.
        Map<String, ModJar> candidates = new LinkedHashMap<>();
        for (ModJar mod : mods) {
            if (mod.enabled() || settings.turnedOff.contains(mod.id())) {
                candidates.merge(mod.id(), mod, (a, b) ->
                    a.enabled() != b.enabled() ? (a.enabled() ? a : b) : (a.modified() >= b.modified() ? a : b));
            }
        }

        List<ModJar> wanted = new ArrayList<>(candidates.values());
        wanted.removeIf(mod -> !mod.id().equals(OWN_ID) && !rule(mod, settings).allows(edition));

        // A mod whose requirement just got turned off would stop the game from starting, so it goes too.
        Set<String> available = provided(candidates.values());
        while (wanted.removeIf(lacksRequirement(available, provided(wanted)))) {
            // Repeat until nothing else depends on a mod that is off.
        }

        Set<ModJar> keep = new HashSet<>(wanted);
        List<ModJar> off = candidates.values().stream().filter(mod -> mod.enabled() && !keep.contains(mod)).toList();
        List<ModJar> on = wanted.stream().filter(mod -> !mod.enabled()).toList();
        return new Plan(off, on);
    }

    private static Predicate<ModJar> lacksRequirement(Set<String> before, Set<String> now) {
        return mod -> !mod.id().equals(OWN_ID)
            && mod.depends().stream().anyMatch(id -> before.contains(id) && !now.contains(id));
    }

    private static Set<String> provided(Iterable<ModJar> mods) {
        Set<String> ids = new HashSet<>();
        for (ModJar mod : mods) {
            ids.addAll(mod.provided());
        }
        return ids;
    }
}
