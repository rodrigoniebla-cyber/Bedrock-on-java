package dev.editionswitch;

import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.Modrinth;
import dev.editionswitch.core.Modrinth.Project;
import dev.editionswitch.core.Modrinth.Release;
import dev.editionswitch.core.Similar;
import dev.editionswitch.core.Updates;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.HashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.concurrent.ConcurrentHashMap;
import java.util.stream.Stream;

/** Finds and installs mods and texture packs. Everything here can take a while, so it must not run on the game's own thread. */
public final class Catalog {
    private static final int RESULTS = 40;
    private static final int CANDIDATES = 100;
    private static final List<String> SAME_PACK_FORMAT = List.of("26.4", "26.4.1");
    private static final Modrinth MODRINTH = Updater.MODRINTH;
    /** Projects that are installed, or will be when the game closes. */
    private static final Set<String> INSTALLED = ConcurrentHashMap.newKeySet();

    public enum Kind {
        MOD("mod"), PACK("resourcepack");

        private final String type;

        Kind(String type) {
            this.type = type;
        }
    }

    public enum Outcome {
        MOD_READY, BETA_READY, PACK_READY, ALREADY_THERE, NOT_AVAILABLE, INCOMPATIBLE
    }

    private Catalog() {
    }

    public static boolean isInstalled(Project project) {
        return INSTALLED.contains(project.id());
    }

    public static List<Project> search(Kind kind, String text) throws IOException, InterruptedException {
        return MODRINTH.search(kind.type, text, Set.of(), versions(kind), RESULTS);
    }

    /** @param similar whether these are like the installed ones, or simply popular because none are known */
    public record Suggestions(boolean similar, List<Project> projects) {
    }

    public static Suggestions suggestions(Kind kind, Path packs) throws IOException, InterruptedException {
        List<Project> installed = installed(kind, packs);
        return new Suggestions(!installed.isEmpty(), similar(kind, installed));
    }

    public static List<Project> similar(Kind kind, Project project) throws IOException, InterruptedException {
        return similar(kind, List.of(project));
    }

    private static List<Project> similar(Kind kind, List<Project> to) throws IOException, InterruptedException {
        List<Project> found = new ArrayList<>(MODRINTH.search(kind.type, "", Similar.categories(to), versions(kind), CANDIDATES));
        if (to.size() == 1) {
            // Also look for the same words, because categories are broad.
            found.addAll(MODRINTH.search(kind.type, to.getFirst().title(), Set.of(), versions(kind), RESULTS));
        }
        return Similar.rank(to, found).stream().limit(RESULTS).toList();
    }

    private static List<Project> installed(Kind kind, Path packs) throws IOException, InterruptedException {
        List<String> hashes = new ArrayList<>();
        if (kind == Kind.MOD) {
            for (ModJar mod : EditionSwitch.installed()) {
                hashes.add(Updates.sha512(mod.file()));
            }
        } else if (Files.isDirectory(packs)) {
            try (Stream<Path> files = Files.list(packs)) {
                for (Path file : files.filter(file -> file.toString().endsWith(".zip")).toList()) {
                    hashes.add(Updates.sha512(file));
                }
            }
        }
        List<Project> projects = MODRINTH.projectsOf(hashes);
        projects.forEach(project -> INSTALLED.add(project.id()));
        return projects;
    }

    public static synchronized Outcome install(Kind kind, Project project, Path packs) throws IOException, InterruptedException {
        Outcome outcome = kind == Kind.PACK ? installPack(project, packs) : installMod(project);
        if (outcome == Outcome.MOD_READY || outcome == Outcome.BETA_READY || outcome == Outcome.PACK_READY || outcome == Outcome.ALREADY_THERE) {
            INSTALLED.add(project.id());
        }
        return outcome;
    }

    private static Outcome installPack(Project project, Path packs) throws IOException, InterruptedException {
        Optional<Release> release = MODRINTH.latest(project.id(), "minecraft", versions(Kind.PACK), true);
        if (release.isEmpty()) {
            return Outcome.NOT_AVAILABLE;
        }
        try (InputStream content = MODRINTH.download(release.get())) {
            return Updates.addPack(packs, release.get().fileName(), project.id(), content, release.get().sha512())
                ? Outcome.PACK_READY : Outcome.ALREADY_THERE;
        }
    }

    private static Outcome installMod(Project project) throws IOException, InterruptedException {
        List<ModJar> added = new ArrayList<>();
        boolean done = false;
        boolean[] beta = {false};
        try {
            // Installed requirements are only updated if it doesn't work without that.
            for (boolean updateRequirements : new boolean[] {false, true}) {
                Set<String> skip = updateRequirements ? Set.of() : INSTALLED;
                if (!download(project.id(), skip, added, beta)) {
                    return added.isEmpty() ? Outcome.NOT_AVAILABLE : Outcome.INCOMPATIBLE;
                }
                if (added.isEmpty()) {
                    done = true;
                    return Outcome.ALREADY_THERE;
                }
                EditionSwitch.rescan();
                if (EditionSwitch.willInstall(added.getFirst().id())) {
                    done = true;
                    return beta[0] ? Outcome.BETA_READY : Outcome.MOD_READY;
                }
            }
            return Outcome.INCOMPATIBLE;
        } finally {
            if (!done) {
                EditionSwitch.updates().remove(added);
                EditionSwitch.rescan();
            }
        }
    }

    /** Downloads a mod and what it requires. The mod itself comes first in the list. Returns false if a part isn't available. */
    private static boolean download(String project, Collection<String> skip, List<ModJar> added, boolean[] beta) throws IOException, InterruptedException {
        List<ModJar> installed = EditionSwitch.installed();
        Deque<String> open = new ArrayDeque<>(List.of(project));
        Set<String> seen = new HashSet<>();
        while (!open.isEmpty()) {
            String id = open.poll();
            if (!seen.add(id) || !id.equals(project) && skip.contains(id)) {
                continue;
            }
            Optional<Release> release = MODRINTH.latest(id, "fabric", versions(Kind.MOD), true);
            if (release.isEmpty()) {
                return false;
            }
            if (id.equals(project)) {
                beta[0] = release.get().beta();
            }
            try (InputStream content = MODRINTH.download(release.get())) {
                // The player asked for this one, so it doesn't matter if it was undone before.
                ModJar mod = EditionSwitch.updates().add(null, release.get().fileName(), content, release.get().sha512(),
                    any -> false, any -> Updater.installedVersion(any, installed, EditionSwitch.settings()));
                if (mod != null) {
                    added.add(mod);
                }
            }
            open.addAll(release.get().requires());
        }
        return true;
    }

    private static List<String> versions(Kind kind) {
        String game = Updater.version("minecraft");
        return kind == Kind.PACK && SAME_PACK_FORMAT.contains(game) ? SAME_PACK_FORMAT : List.of(game);
    }
}
