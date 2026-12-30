package dev.editionswitch.core;

import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.List;
import java.util.Objects;
import java.util.concurrent.TimeUnit;

/**
 * Turns mod files on and off by renaming them.
 *
 * <p>Windows doesn't let a running game rename the mods it has loaded. What can't be renamed on the way out is
 * handed to {@link #main}, a small separate process that waits for the game to close. It runs without the rest of this
 * mod, so this class must not mention any other class of the mod.
 */
public final class ModFiles {
    private static final int ATTEMPTS = 60;

    /** A single rename. */
    public record Move(Path from, Path to) {
    }

    private ModFiles() {
    }

    /** Renames in order and stops at the first failure. Returns the moves that are still to be done. */
    public static List<Move> apply(List<Move> moves) {
        for (int i = 0; i < moves.size(); i++) {
            Move move = moves.get(i);
            try {
                if (Files.exists(move.from()) && !Files.exists(move.to())) {
                    Files.move(move.from(), move.to());
                }
            } catch (IOException locked) {
                return moves.subList(i, moves.size());
            }
        }
        return List.of();
    }

    /** Starts a process that finishes the moves once this one has ended. */
    public static void applyAfterExit(List<Move> moves, Path helperDir) throws IOException {
        // Runs from a copy of its two classes, because this mod's own jar may be one of the files to replace.
        for (Class<?> type : List.of(ModFiles.class, Move.class)) {
            String name = type.getName().replace('.', '/') + ".class";
            Path copy = helperDir.resolve(name);
            Files.createDirectories(copy.getParent());
            try (InputStream in = Objects.requireNonNull(ModFiles.class.getClassLoader().getResourceAsStream(name), name)) {
                Files.copy(in, copy, StandardCopyOption.REPLACE_EXISTING);
            }
        }
        List<String> command = new ArrayList<>(List.of(
            Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", helperDir.toString(), ModFiles.class.getName(), Long.toString(ProcessHandle.current().pid())));
        for (Move move : moves) {
            command.add(move.from().toString());
            command.add(move.to().toString());
        }
        new ProcessBuilder(command)
            .redirectOutput(ProcessBuilder.Redirect.DISCARD)
            .redirectError(ProcessBuilder.Redirect.DISCARD)
            .start();
    }

    public static void main(String[] args) throws Exception {
        ProcessHandle.of(Long.parseLong(args[0])).ifPresent(game -> {
            try {
                game.onExit().get(2, TimeUnit.MINUTES);
            } catch (Exception stillRunning) {
                System.exit(1);
            }
        });
        List<Move> moves = new ArrayList<>();
        for (int i = 1; i + 1 < args.length; i += 2) {
            moves.add(new Move(Path.of(args[i]), Path.of(args[i + 1])));
        }
        for (int attempt = 0; attempt < ATTEMPTS && !moves.isEmpty(); attempt++) {
            moves = apply(moves);
            if (!moves.isEmpty()) {
                Thread.sleep(250);
            }
        }
        System.exit(moves.isEmpty() ? 0 : 1);
    }
}
