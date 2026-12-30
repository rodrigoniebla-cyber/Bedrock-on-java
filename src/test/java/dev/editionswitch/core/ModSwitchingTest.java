package dev.editionswitch.core;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class ModSwitchingTest {
    @TempDir
    Path mods;
    private final Settings settings = new Settings();

    private static byte[] jar(String json, byte[] nested) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            if (nested != null) {
                zip.putNextEntry(new ZipEntry("META-INF/jars/nested.jar"));
                zip.write(nested);
            }
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(json.getBytes());
        }
        return out.toByteArray();
    }

    private void mod(String file, String id, String... depends) throws IOException {
        String deps = java.util.Arrays.stream(depends).map(d -> '"' + d + "\":\"*\"").collect(Collectors.joining(","));
        Files.write(mods.resolve(file), jar("{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"1\",\"depends\":{" + deps + "}}", null));
    }

    private void switchTo(Edition edition) throws IOException {
        Planner.Plan plan = Planner.plan(ModScanner.scan(mods), settings, edition);
        plan.turnOff().forEach(mod -> settings.turnedOff.add(mod.id()));
        assertEquals(List.of(), ModFiles.apply(plan.moves()));
    }

    private Set<String> files() throws IOException {
        try (var list = Files.list(mods)) {
            return list.map(p -> p.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
        }
    }

    @Test
    void onlyModsWithBlocksChangeSoOthersSwitchWithoutARestart() throws IOException {
        mod("vfp.jar", "viafabricplus");
        mod("vfpb.jar", "viafabricplus-bedrock", "viafabricplus");
        mod("sodium.jar", "sodium");
        for (Edition edition : Edition.values()) {
            assertTrue(Planner.plan(ModScanner.scan(mods), settings, edition).isEmpty());
        }
        mod("furniture.jar", "furniture");
        settings.contentMods.add("furniture");
        switchTo(Edition.BEDROCK);
        assertEquals(Set.of("vfp.jar", "vfpb.jar", "furniture.jar.disabled", "sodium.jar"), files());
        switchTo(Edition.JAVA);
        assertEquals(Set.of("vfp.jar", "vfpb.jar", "furniture.jar", "sodium.jar"), files());
    }

    @Test
    void theBedrockModThatOlderVersionsTurnedOffComesBack() throws IOException {
        mod("vfp.jar.disabled", "viafabricplus");
        settings.turnedOff.add("viafabricplus");
        switchTo(Edition.JAVA);
        assertEquals(Set.of("vfp.jar"), files());
        settings.rules.put("viafabricplus", Rule.BEDROCK);
        switchTo(Edition.JAVA);
        assertEquals(Set.of("vfp.jar.disabled"), files());
    }

    @Test
    void modsThatNeedATurnedOffModGoWithIt() throws IOException {
        mod("base.jar", "base");
        mod("addon.jar", "addon", "base");
        mod("addon2.jar", "addon2", "addon");
        mod("unrelated.jar", "unrelated", "not-installed-anywhere");
        settings.rules.put("base", Rule.JAVA);
        switchTo(Edition.BEDROCK);
        assertEquals(Set.of("base.jar.disabled", "addon.jar.disabled", "addon2.jar.disabled", "unrelated.jar"), files());
        switchTo(Edition.JAVA);
        assertEquals(Set.of("base.jar", "addon.jar", "addon2.jar", "unrelated.jar"), files());
    }

    @Test
    void aRequirementBundledInAnotherModStillCounts() throws IOException {
        byte[] lib = jar("{\"id\":\"lib\"}", null);
        Files.write(mods.resolve("bundle.jar"), jar("{\"id\":\"bundle\",\"jars\":[{\"file\":\"META-INF/jars/nested.jar\"}]}", lib));
        mod("lib.jar", "lib");
        mod("user.jar", "user", "lib");
        settings.rules.put("lib", Rule.JAVA);
        switchTo(Edition.BEDROCK);
        assertEquals(Set.of("bundle.jar", "lib.jar.disabled", "user.jar"), files());
    }

    @Test
    void modsThePlayerTurnedOffStayOff() throws IOException {
        mod("old.jar.disabled", "old");
        switchTo(Edition.BEDROCK);
        switchTo(Edition.JAVA);
        assertEquals(Set.of("old.jar.disabled"), files());
    }

    @Test
    void anUpdatedModIsNotDuplicatedByItsOldCopy() throws IOException {
        mod("vfp-1.jar.disabled", "viafabricplus");
        mod("vfp-2.jar", "viafabricplus");
        settings.turnedOff.add("viafabricplus");
        switchTo(Edition.BEDROCK);
        assertEquals(Set.of("vfp-1.jar.disabled", "vfp-2.jar"), files());
    }

    @Test
    void neverTurnsItselfOffAndIgnoresBrokenFiles() throws IOException {
        mod("switch.jar", Planner.OWN_ID, "base");
        mod("base.jar", "base");
        Files.writeString(mods.resolve("broken.jar"), "not a zip");
        settings.rules.put(Planner.OWN_ID, Rule.BEDROCK);
        settings.rules.put("base", Rule.BEDROCK);
        switchTo(Edition.JAVA);
        assertEquals(Set.of("switch.jar", "base.jar.disabled", "broken.jar"), files());
    }

    @Test
    void neverOverwritesAFile() throws IOException {
        mod("a.jar", "a");
        Files.writeString(mods.resolve("a.jar.disabled"), "keep me");
        settings.rules.put("a", Rule.BEDROCK);
        switchTo(Edition.JAVA);
        assertTrue(files().contains("a.jar"));
        assertEquals("keep me", Files.readString(mods.resolve("a.jar.disabled")));
    }

    @Test
    void helperProcessFinishesTheRenames() throws Exception {
        mod("a b.jar", "a");
        settings.rules.put("a", Rule.BEDROCK);
        List<ModFiles.Move> moves = Planner.plan(ModScanner.scan(mods), settings, Edition.JAVA).moves();
        // Runs the helper against a stand-in game that ends after a moment.
        Process game = new ProcessBuilder("sleep", "1").start();
        Process helper = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(),
            "-cp", Path.of(ModFiles.class.getProtectionDomain().getCodeSource().getLocation().toURI()).toString(),
            ModFiles.class.getName(), Long.toString(game.pid()),
            moves.getFirst().from().toString(), moves.getFirst().to().toString()).start();
        assertTrue(Files.exists(mods.resolve("a b.jar")), "waits for the game to close");
        assertEquals(0, helper.waitFor());
        assertFalse(game.isAlive());
        assertEquals(Set.of("a b.jar.disabled"), files());
    }

    @Test
    void settingsSurviveARestartAndDamageIsReported(@TempDir Path config) throws IOException {
        Path file = config.resolve("sub/settings.json");
        settings.edition = Edition.BEDROCK;
        settings.rules.put("a", Rule.JAVA);
        settings.save(file);
        Settings loaded = Settings.load(file);
        assertEquals(Edition.BEDROCK, loaded.edition);
        assertEquals(Rule.JAVA, loaded.rules.get("a"));
        Files.writeString(file, "{oops");
        assertThrows(IOException.class, () -> Settings.load(file));
    }
}
