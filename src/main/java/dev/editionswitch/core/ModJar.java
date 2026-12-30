package dev.editionswitch.core;

import java.nio.file.Path;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * A mod file in the mods folder.
 *
 * @param provided every mod id this file supplies, including bundled mods
 * @param requires mod ids the main mod in this file requires, with the versions that are accepted
 * @param breaks   mod ids that can't be installed together with this one, with the versions affected
 */
public record ModJar(Path file, boolean enabled, long modified, String id, String name, String version,
                     Set<String> provided, Map<String, List<String>> requires, Map<String, List<String>> breaks) {
    public Set<String> depends() {
        return requires.keySet();
    }

    ModJar at(Path newFile, boolean nowEnabled) {
        return new ModJar(newFile, nowEnabled, modified, id, name, version, provided, requires, breaks);
    }
}
