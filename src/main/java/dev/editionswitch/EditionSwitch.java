package dev.editionswitch;

import dev.editionswitch.core.Edition;
import dev.editionswitch.core.ModFiles;
import dev.editionswitch.core.ModJar;
import dev.editionswitch.core.ModScanner;
import dev.editionswitch.core.Planner;
import dev.editionswitch.core.Settings;
import dev.editionswitch.core.Updates;
import java.io.IOException;
import java.nio.channels.FileChannel;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardCopyOption;
import java.nio.file.StandardOpenOption;
import java.util.HashSet;
import java.util.List;
import java.util.Set;
import java.util.stream.Stream;
import net.fabricmc.loader.api.FabricLoader;
import net.fabricmc.loader.api.entrypoint.PreLaunchEntrypoint;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Holds the chosen edition, and makes the mods folder match it when the game closes.
 *
 * <p>Runs before the game starts, so this class must not touch any Minecraft code.
 */
public final class EditionSwitch implements PreLaunchEntrypoint {
    public static final Logger LOGGER = LoggerFactory.getLogger("Edition Switch");
    private static final Path CONFIG = FabricLoader.getInstance().getConfigDir().resolve("edition-switch.json");
    private static final Path MODS_DIR = Path.of(System.getProperty("fabric.modsFolder",
        FabricLoader.getInstance().getGameDir().resolve("mods").toString()));
    private static final Path DATA = CONFIG.resolveSibling("edition-switch");
    private static final Updates UPDATES = new Updates(DATA, MODS_DIR, Updater.version("minecraft"));
    private static final Updater UPDATER = new Updater(UPDATES);
    private static final long LAUNCHED = System.currentTimeMillis();
    private static final boolean BEDROCK_LOADED = FabricLoader.getInstance().isModLoaded("viafabricplus")
        && EditionSwitch.class.getResource("/com/viaversion/viafabricplus/screen/impl/bedrock/BedrockWorldsScreen.class") != null;

    private static volatile Settings settings = new Settings();
    /** The mods folder with the waiting updates in it. */
    private static volatile Updates.Result overlay = new Updates.Result(List.of(), List.of());
    private static volatile List<String> readyUpdates = List.of();
    private static volatile boolean started;

    @Override
    public void onPreLaunch() {
        try {
            settings = Settings.load(CONFIG);
        } catch (IOException e) {
            LOGGER.error("Starting with fresh settings", e);
            keepDamagedSettings();
        }
        try {
            List<ModJar> installed = ModScanner.scan(MODS_DIR);
            // A mod that is active again no longer counts as turned off by us.
            installed.stream().filter(ModJar::enabled).forEach(mod -> settings.turnedOff.remove(mod.id()));
            UPDATES.clean(installed, settings);
            UPDATER.unpackBundled(installed, settings);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Couldn't prepare the Bedrock mods", e);
        }
        rescan();
        save();
        Runtime.getRuntime().addShutdownHook(new Thread(EditionSwitch::applyOnExit, "Edition Switch"));
        if (settings.autoUpdate) {
            Thread.ofPlatform().daemon().name("Edition Switch updates").start(EditionSwitch::lookForUpdates);
        }
    }

    public static Edition edition() {
        return settings.edition;
    }

    public static boolean isBedrock() {
        return settings.edition == Edition.BEDROCK;
    }

    /** Whether the mods that do the actual Bedrock connection are running right now. */
    public static boolean bedrockLoaded() {
        return BEDROCK_LOADED;
    }

    public static void setEdition(Edition edition) {
        settings.edition = edition;
        save();
    }

    public static Settings settings() {
        return settings;
    }

    public static List<ModJar> mods() {
        return overlay.mods();
    }

    public static Planner.Plan plan(Edition edition) {
        return Planner.plan(mods(), settings, edition);
    }

    /** Whether the Bedrock mod is in the mods folder and will be active in Bedrock mode. */
    public static boolean bedrockInstalled() {
        Set<String> ids = new HashSet<>();
        for (ModJar mod : mods()) {
            if (mod.enabled() || settings.turnedOff.contains(mod.id())) {
                ids.add(mod.id());
            }
        }
        return BEDROCK_LOADED || ids.contains("viafabricplus");
    }

    public static synchronized void rescan() {
        try {
            overlay = UPDATES.overlay(ModScanner.scan(MODS_DIR), settings, Updater::version);
        } catch (IOException e) {
            LOGGER.error("Couldn't read the mods folder", e);
        }
    }

    public static synchronized void save() {
        try {
            settings.save(CONFIG);
        } catch (IOException e) {
            LOGGER.error("Couldn't save settings", e);
        }
    }

    /** Called when the home screen is up, which means that every update that is running works. */
    public static synchronized void started() {
        if (started) {
            return;
        }
        started = true;
        try {
            for (String id : runningUnproven()) {
                settings.unproven.remove(id);
                settings.unprovenVersions.remove(id);
                UPDATES.forget(id);
            }
            save();
        } catch (IOException e) {
            LOGGER.warn("Couldn't remove the version from before an update", e);
        }
    }

    /** Text about updates that just became ready, once. */
    public static List<String> takeReadyUpdates() {
        List<String> ready = readyUpdates;
        readyUpdates = List.of();
        return ready;
    }

    /** Whether something that was just installed is running for the first time. */
    public static boolean tryingUpdates() {
        return !started && !runningUnproven().isEmpty();
    }

    static Updates updates() {
        return UPDATES;
    }

    static List<ModJar> installed() throws IOException {
        return ModScanner.scan(MODS_DIR);
    }

    /** Whether a mod that is waiting will be there after the next start. */
    static boolean willInstall(String id) {
        return overlay.moves().stream().anyMatch(move -> move.installs() && move.id().equals(id));
    }

    private static List<String> runningUnproven() {
        return settings.unproven.keySet().stream().filter(FabricLoader.getInstance()::isModLoaded).toList();
    }

    private static void lookForUpdates() {
        try {
            UPDATER.download(ModScanner.scan(MODS_DIR), settings);
            rescan();
            Updates.Result result = overlay;
            readyUpdates = result.moves().stream().filter(move -> move.installs() && !move.firstInstall())
                .flatMap(move -> result.mods().stream().filter(mod -> mod.file().equals(move.files().to())))
                .map(mod -> mod.name() + " " + mod.version()).toList();
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        } catch (IOException | RuntimeException e) {
            LOGGER.warn("Couldn't look for updates", e);
        }
    }

    private static void applyOnExit() {
        // Two copies of the game can close together, so they take turns and start from what's on disk.
        try (FileChannel lock = FileChannel.open(CONFIG.resolveSibling("edition-switch.lock"),
                StandardOpenOption.CREATE, StandardOpenOption.WRITE)) {
            lock.lock();
            settings = Settings.load(CONFIG);
            if (!started && !runningUnproven().isEmpty()) {
                undoBrokenUpdates();
                return;
            }
            rescan();
            Planner.Plan plan = plan(settings.edition);
            List<ModFiles.Move> moves = overlay.movesFor(plan);
            if (moves.isEmpty()) {
                return;
            }
            UPDATES.prepare(overlay);
            plan.turnOff().forEach(mod -> settings.turnedOff.add(mod.id()));
            for (String id : overlay.changed(plan)) {
                settings.unproven.put(id, 0);
                settings.unprovenVersions.put(id, overlay.version(id));
            }
            settings.save(CONFIG);
            move(moves);
        } catch (IOException | RuntimeException e) {
            LOGGER.error("Couldn't change mods for {}", settings.edition, e);
        }
    }

    /** The game closed before the home screen. After a crash, or the second time in a row, the updates are undone. */
    private static void undoBrokenUpdates() throws IOException {
        int failures = crashed() ? 2 : 1;
        Set<String> broken = new HashSet<>();
        for (String id : runningUnproven()) {
            if (settings.unproven.merge(id, failures, Integer::sum) >= 2) {
                broken.add(id);
            }
        }
        List<ModFiles.Move> moves = UPDATES.undo(broken, ModScanner.scan(MODS_DIR), settings);
        settings.save(CONFIG);
        if (!moves.isEmpty()) {
            LOGGER.warn("The game didn't start after an update, so it is undone: {}", broken);
            move(moves);
        }
    }

    private static boolean crashed() throws IOException {
        Path reports = FabricLoader.getInstance().getGameDir().resolve("crash-reports");
        if (!Files.isDirectory(reports)) {
            return false;
        }
        try (Stream<Path> files = Files.list(reports)) {
            return files.anyMatch(file -> file.toFile().lastModified() >= LAUNCHED);
        }
    }

    private static void move(List<ModFiles.Move> moves) throws IOException {
        List<ModFiles.Move> left = ModFiles.apply(moves);
        if (!left.isEmpty()) {
            ModFiles.applyAfterExit(left, DATA.resolve("helper"));
        }
    }

    private static void keepDamagedSettings() {
        try {
            Files.move(CONFIG, CONFIG.resolveSibling("edition-switch.json.damaged"), StandardCopyOption.REPLACE_EXISTING);
        } catch (IOException e) {
            LOGGER.error("Couldn't set the damaged settings aside", e);
        }
    }
}
