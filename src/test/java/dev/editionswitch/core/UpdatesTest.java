package dev.editionswitch.core;

import static org.junit.jupiter.api.Assertions.*;

import com.sun.net.httpserver.HttpServer;
import java.io.ByteArrayInputStream;
import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.MessageDigest;
import java.util.HexFormat;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

class UpdatesTest {
    private static final String VFP = "viafabricplus";
    private static final String ADDON = "viafabricplus-bedrock";
    @TempDir
    Path game;
    private Path mods;
    private Updates updates;
    private final Settings settings = new Settings();

    @BeforeEach
    void folders() throws IOException {
        mods = Files.createDirectories(game.resolve("mods"));
        updates = new Updates(game.resolve("data"), mods, "26.4.1");
    }

    private static String jarText(String id, String version, String depends) {
        return "{\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"depends\":{" + depends + "}}";
    }

    private static byte[] jar(String id, String version, String depends) throws IOException {
        return jar(jarText(id, version, depends));
    }

    private static byte[] jar(String metadata) throws IOException {
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry("fabric.mod.json"));
            zip.write(metadata.getBytes());
        }
        return out.toByteArray();
    }

    private static String sha512(byte[] data) throws Exception {
        return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-512").digest(data));
    }

    private boolean add(String id, String version, String depends) throws IOException {
        return updates.add(id, id + "-" + version + ".jar", new ByteArrayInputStream(jar(id, version, depends)), null,
            mod -> settings.isRejected(mod.id(), mod.version()), any -> null) != null;
    }

    private void close(Edition edition) throws IOException {
        Updates.Result result = updates.overlay(ModScanner.scan(mods), settings, id -> id.equals("minecraft") ? "26.4.1" : null);
        Planner.Plan plan = Planner.plan(result.mods(), settings, edition);
        updates.prepare(result);
        plan.turnOff().forEach(mod -> settings.turnedOff.add(mod.id()));
        result.changed(plan).forEach(id -> settings.unprovenVersions.put(id, result.version(id)));
        assertEquals(List.of(), ModFiles.apply(result.movesFor(plan)));
    }

    private Set<String> files() throws IOException {
        try (var list = Files.list(mods)) {
            return list.map(p -> p.getFileName().toString()).collect(Collectors.toCollection(TreeSet::new));
        }
    }

    @Test
    void theBedrockModIsInstalledInEitherEdition() throws IOException {
        assertTrue(add(VFP, "5.2.2", ""));
        close(Edition.JAVA);
        assertEquals(Set.of("viafabricplus-5.2.2.jar"), files());
    }

    @Test
    void modsForBedrockOnlyAppearOnceBedrockIsChosen() throws IOException {
        settings.rules.putAll(Map.of(VFP, Rule.BEDROCK, ADDON, Rule.BEDROCK));
        assertTrue(add(VFP, "5.2.2", ""));
        assertTrue(add(ADDON, "1.3.0", "\"viafabricplus\":\">=5.2.1\",\"minecraft\":\"26.4.1\""));
        close(Edition.JAVA);
        assertEquals(Set.of(), files());
        close(Edition.BEDROCK);
        assertEquals(Set.of("viafabricplus-5.2.2.jar", "viafabricplus-bedrock-1.3.0.jar"), files());
        close(Edition.JAVA);
        assertEquals(Set.of("viafabricplus-5.2.2.jar.disabled", "viafabricplus-bedrock-1.3.0.jar.disabled"), files());
    }

    @Test
    void updatesReplaceTheOldFileWhetherItIsOnOrOff() throws IOException {
        settings.rules.put(VFP, Rule.BEDROCK);
        Files.write(mods.resolve("old.jar"), jar(VFP, "5.2.1", ""));
        add(VFP, "5.2.2", "");
        close(Edition.BEDROCK);
        assertEquals(Set.of("viafabricplus-5.2.2.jar"), files());
        close(Edition.JAVA);
        add(VFP, "5.2.10", "");
        close(Edition.JAVA);
        assertEquals(Set.of("viafabricplus-5.2.10.jar.disabled"), files());
    }

    @Test
    void updatesItselfAndIgnoresOlderVersions() throws IOException {
        Files.write(mods.resolve("edition-switch-1.1.0.jar"), jar(Planner.OWN_ID, "1.1.0", ""));
        add(Planner.OWN_ID, "1.0.0", "");
        close(Edition.JAVA);
        assertEquals(Set.of("edition-switch-1.1.0.jar"), files());
        add(Planner.OWN_ID, "1.2.0", "");
        close(Edition.JAVA);
        assertEquals(Set.of("edition_switch-1.2.0.jar"), files());
    }

    @Test
    void anUpdateWaitsUntilItsRequirementsAreThere() throws IOException {
        Files.write(mods.resolve("vfp.jar"), jar(VFP, "5.2.2", ""));
        Files.write(mods.resolve("addon.jar"), jar(ADDON, "1.3.0", "\"viafabricplus\":\"<6\""));
        add(VFP, "6.0.0", "");
        close(Edition.BEDROCK);
        assertEquals(Set.of("vfp.jar", "addon.jar"), files(), "the installed addon doesn't accept 6.0.0");
        add(ADDON, "2.0.0", "\"viafabricplus\":\">=6\",\"minecraft\":\"26.4.1\"");
        close(Edition.BEDROCK);
        assertEquals(Set.of("viafabricplus-6.0.0.jar", "viafabricplus-bedrock-2.0.0.jar"), files());
        add(ADDON, "3.0.0", "\"minecraft\":\"26.5\"");
        add(VFP, "6.1.0", "");
        close(Edition.BEDROCK);
        assertEquals(Set.of("viafabricplus-6.1.0.jar", "viafabricplus-bedrock-2.0.0.jar"), files(), "the one that fits still updates");
    }

    @Test
    void aBrokenUpdateIsUndoneAndNotInstalledAgain() throws IOException {
        Files.write(mods.resolve("old.jar"), jar(VFP, "5.2.1", ""));
        add(VFP, "5.2.2", "");
        close(Edition.BEDROCK);
        assertEquals(List.of(), ModFiles.apply(updates.undo(Set.of(VFP), ModScanner.scan(mods), settings)));
        assertEquals(Set.of("old.jar"), files());
        assertFalse(add(VFP, "5.2.2", ""));
        close(Edition.BEDROCK);
        assertEquals(Set.of("old.jar"), files());
    }

    @Test
    void leavesAModThePlayerTurnedOffAlone() throws IOException {
        Files.write(mods.resolve("old.jar.disabled"), jar(VFP, "5.2.1", ""));
        add(VFP, "5.2.2", "");
        close(Edition.BEDROCK);
        assertEquals(Set.of("old.jar.disabled"), files());
    }

    @Test
    void refusesDamagedOrWrongDownloads() throws Exception {
        byte[] good = jar(VFP, "5.2.2", "");
        assertThrows(IOException.class, () -> updates.add(VFP, "a.jar", new ByteArrayInputStream(good), sha512(new byte[1]), mod -> false, any -> null));
        assertThrows(IOException.class, () -> updates.add(ADDON, "a.jar", new ByteArrayInputStream(good), sha512(good), mod -> false, any -> null));
        assertThrows(IOException.class, () -> updates.add(VFP, "a.jar", new ByteArrayInputStream(new byte[9]), null, mod -> false, any -> null));
        try (var left = Files.list(game.resolve("data/waiting"))) {
            assertEquals(0, left.count());
        }
        assertNotNull(updates.add(VFP, "../../evil.jar", new ByteArrayInputStream(good), sha512(good), mod -> false, any -> null));
        assertEquals("viafabricplus-5.2.2.jar", updates.waiting().getFirst().file().getFileName().toString());
    }

    @Test
    void picksTheNewestFullReleaseAndOnlyDownloadsFromModrinth() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String entry = "{\"version_number\":\"%s\",\"version_type\":\"%s\",\"status\":\"listed\",\"date_published\":\"2026-12-%sT00:00:00Z\","
            + "\"dependencies\":[{\"project_id\":\"lib\",\"dependency_type\":\"required\"},{\"project_id\":\"x\",\"dependency_type\":\"optional\"}],"
            + "\"files\":[{\"primary\":true,\"filename\":\"a.jar\",\"url\":\"https://example.com/a.jar\",\"hashes\":{\"sha512\":\"ab\"}}]}";
        server.createContext("/project/p/version", exchange -> {
            byte[] body = ("[" + entry.formatted("1", "release", "01") + "," + entry.formatted("3", "beta", "03") + ","
                + entry.formatted("2", "release", "02") + "]").getBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            Modrinth modrinth = new Modrinth("http://127.0.0.1:" + server.getAddress().getPort(), "test");
            Modrinth.Release release = modrinth.latest("p", "fabric", List.of("26.4.1"), false).orElseThrow();
            assertEquals("2", release.version());
            assertEquals(List.of("lib"), release.requires());
            assertEquals("2", modrinth.latest("p", "fabric", List.of("26.4.1"), true).orElseThrow().version(), "a full release goes first");
            assertThrows(IOException.class, () -> new Modrinth("https://api.modrinth.com/v2", "test").download(release));
        } finally {
            server.stop(0);
        }
    }

    @Test
    void helperRunsWithoutThisModsOwnJar() throws Exception {
        Path from = Files.writeString(mods.resolve("a.jar"), "x");
        Path helper = game.resolve("data/helper");
        // The helper waits for this very process, so only its files are checked here.
        ModFiles.applyAfterExit(List.of(new ModFiles.Move(from, mods.resolve("b.jar"))), helper);
        Process check = new ProcessBuilder(Path.of(System.getProperty("java.home"), "bin", "java").toString(), "-cp", helper.toString(),
            ModFiles.class.getName(), "999999999", from.toString(), mods.resolve("c.jar").toString()).start();
        assertEquals(0, check.waitFor());
        assertEquals(Set.of("c.jar"), files());
    }

    private void undo(String id) throws IOException {
        assertEquals(List.of(), ModFiles.apply(updates.undo(Set.of(id), ModScanner.scan(mods), settings)));
    }

    @Test
    void aNewModThatBreaksTheGameIsTakenOut() throws IOException {
        add("newmod", "1.0.0", "");
        close(Edition.JAVA);
        assertEquals(Set.of("newmod-1.0.0.jar"), files());
        undo("newmod");
        assertEquals(Set.of(), files());
    }

    @Test
    void undoingLeavesTheInstalledFileAloneIfTheUpdateNeverArrived() throws IOException {
        Files.write(mods.resolve("old.jar"), jar("a", "1.0.0", ""));
        settings.unprovenVersions.put("a", "2.0.0");
        undo("a");
        assertEquals(Set.of("old.jar"), files());
    }

    @Test
    void aModThatConflictsIsNotInstalled() throws IOException {
        Files.write(mods.resolve("old.jar"), jar("a", "1.0.0", ""));
        String conflict = jarText("b", "1.0.0", "").replace("\"depends\"", "\"breaks\":{\"a\":\"<2\"},\"depends\"");
        updates.add(null, "b.jar", new ByteArrayInputStream(jar(conflict)), null, mod -> false, any -> null);
        add("c", "1.0.0", "\"b\":\"*\"");
        close(Edition.JAVA);
        assertEquals(Set.of("old.jar"), files(), "c needs b, so it waits as well");
    }

    @Test
    void packsCantLeaveTheirFolderOrReplaceAFile() throws Exception {
        byte[] pack = {1, 2, 3};
        Path packs = game.resolve("resourcepacks");
        assertTrue(Updates.addPack(packs, "Faithful 64x [1.0].zip", "id", new ByteArrayInputStream(pack), sha512(pack)));
        assertFalse(Updates.addPack(packs, "Faithful 64x [1.0].zip", "id", new ByteArrayInputStream(pack), sha512(pack)));
        assertTrue(Updates.addPack(packs, "../../mods/x.zip", "id", new ByteArrayInputStream(pack), sha512(pack)));
        assertThrows(IOException.class, () -> Updates.addPack(packs, "b.zip", "id", new ByteArrayInputStream(pack), "00"));
        try (var list = Files.list(packs)) {
            assertEquals(Set.of("Faithful 64x [1.0].zip", "id.zip"), list.map(p -> p.getFileName().toString()).collect(Collectors.toSet()));
        }
    }

    @Test
    void similarProjectsComeFirst() {
        var map = new Modrinth.Project("1", "Xaero's Minimap", "", "Displays a map of the nearby world", 10, Set.of("fabric", "adventure", "utility"));
        var other = new Modrinth.Project("2", "World Map Viewer", "", "Displays a map of the whole world", 5, Set.of("fabric", "adventure", "utility"));
        var popular = new Modrinth.Project("3", "Sodium", "", "Faster rendering", 9999, Set.of("fabric", "optimization"));
        assertEquals(List.of(other, popular), Similar.rank(List.of(map), List.of(popular, map, other)));
        assertEquals(Set.of("adventure", "utility"), Similar.categories(List.of(map)));
    }

    @Test
    void theForkReplacesBothOldBedrockModsAndCanBeUndone() throws IOException {
        String old = "6.12.21-modrinth.1";
        settings.rules.putAll(Map.of(VFP, Rule.BEDROCK, ADDON, Rule.BEDROCK));
        for (Edition edition : Edition.values()) {
            String off = edition == Edition.JAVA ? ".disabled" : "";
            Files.write(mods.resolve("vfp.jar" + off), jar(VFP, old, ""));
            Files.write(mods.resolve("addon.jar" + off), jar(ADDON, "1.3.0", "\"viafabricplus\":\">=5.2.1\""));
            settings.turnedOff.addAll(Set.of(VFP, ADDON));
            settings.rejected.clear();
            String fork = jarText(VFP, "2026.12.30", "").replace("\"depends\"", "\"provides\":[\"viafabricpluspeaks\"],\"depends\"");
            updates.add(VFP, "peaks.jar", new ByteArrayInputStream(jar(fork)), null, mod -> false, any -> old);
            close(edition);
            assertEquals(Set.of("peaks.jar" + off), files());
            undo(VFP);
            assertEquals(Set.of("vfp.jar" + off, "addon.jar" + off), files());
            assertTrue(settings.isRejected(VFP, "2026.12.30"));
            Files.delete(mods.resolve("vfp.jar" + off));
            Files.delete(mods.resolve("addon.jar" + off));
        }
    }

    @Test
    void ownUpdatesComeFromTheReleaseFolder() throws Exception {
        HttpServer server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        String[] file = {"edition-switch-9.jar"};
        server.createContext("/d/latest.json", exchange -> {
            byte[] body = ("{\"version\":\"9.0.0\",\"minecraft\":[\"26.4\"],\"file\":\"" + file[0] + "\",\"sha512\":\"ab\"}").getBytes();
            exchange.sendResponseHeaders(200, body.length);
            exchange.getResponseBody().write(body);
            exchange.close();
        });
        server.start();
        try {
            OwnReleases releases = new OwnReleases("http://127.0.0.1:" + server.getAddress().getPort() + "/d/", "test");
            assertEquals("9.0.0", releases.latest("26.4").orElseThrow().version());
            assertTrue(releases.latest("26.5").isEmpty());
            assertThrows(IOException.class, () -> releases.download(releases.latest("26.4").orElseThrow()), "the jar isn't there");
            file[0] = "../../other/repo.jar";
            assertThrows(IOException.class, () -> releases.latest("26.4"));
        } finally {
            server.stop(0);
        }
    }
}
