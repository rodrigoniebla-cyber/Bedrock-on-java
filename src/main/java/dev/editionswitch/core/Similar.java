package dev.editionswitch.core;

import dev.editionswitch.core.Modrinth.Project;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashSet;
import java.util.List;
import java.util.Locale;
import java.util.Set;
import java.util.regex.Pattern;

/** Ranks projects by how much they have in common. */
public final class Similar {
    /** Categories that say how a project is made rather than what it does. */
    private static final Set<String> GENERAL = Set.of("fabric", "forge", "neoforge", "quilt", "liteloader", "minecraft", "library");
    private static final Set<String> COMMON_WORDS = Set.of("the", "and", "for", "with", "that", "this", "your", "you", "from", "into", "mod",
        "mods", "minecraft", "fabric", "forge", "neoforge", "adds", "add", "new", "more", "game", "pack", "texture", "textures", "resource",
        "all", "are", "can", "has", "its", "makes", "make", "when", "which", "client", "server", "side", "simple");
    private static final Pattern NOT_LETTERS = Pattern.compile("[^\\p{L}\\p{N}]+");

    private Similar() {
    }

    public static Set<String> categories(Collection<Project> projects) {
        Set<String> categories = new HashSet<>();
        projects.forEach(project -> categories.addAll(project.categories()));
        categories.removeAll(GENERAL);
        return categories;
    }

    /** Orders candidates by their closest match among the given projects, leaving those projects out. */
    public static List<Project> rank(Collection<Project> to, Collection<Project> candidates) {
        Set<String> own = new HashSet<>();
        to.forEach(project -> own.add(project.id()));
        record Scored(Project project, double score) {
        }
        return candidates.stream().filter(candidate -> !own.contains(candidate.id())).distinct()
            .map(candidate -> new Scored(candidate, to.stream().mapToDouble(project -> score(project, candidate)).max().orElse(0)))
            .sorted(Comparator.comparingDouble(Scored::score).thenComparingLong(scored -> scored.project().downloads()).reversed())
            .map(Scored::project).toList();
    }

    private static double score(Project a, Project b) {
        return overlap(categories(List.of(a)), categories(List.of(b))) + 2 * overlap(words(a), words(b));
    }

    private static double overlap(Set<String> a, Set<String> b) {
        if (a.isEmpty() || b.isEmpty()) {
            return 0;
        }
        Set<String> shared = new HashSet<>(a);
        shared.retainAll(b);
        return (double) shared.size() / (a.size() + b.size() - shared.size());
    }

    public static Set<String> words(Project project) {
        Set<String> words = new HashSet<>();
        for (String word : NOT_LETTERS.split((project.title() + " " + project.description()).toLowerCase(Locale.ROOT))) {
            if (word.length() > 2 && !COMMON_WORDS.contains(word)) {
                words.add(word);
            }
        }
        return words;
    }
}
