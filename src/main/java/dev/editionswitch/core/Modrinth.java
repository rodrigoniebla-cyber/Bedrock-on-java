package dev.editionswitch.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonElement;
import com.google.gson.JsonObject;
import com.google.gson.JsonParseException;
import com.google.gson.JsonParser;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.URLEncoder;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.TreeSet;

/** Looks up and downloads mods and texture packs from modrinth.com. */
public final class Modrinth {
    private static final String DOWNLOADS = "cdn.modrinth.com";
    private final String api;
    private final String gameVersion;
    private final String userAgent;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    /** @param requires ids of the projects this one can't run without */
    public record Release(String version, String fileName, URI url, String sha512, boolean beta, List<String> requires) {
    }

    public record Project(String id, String title, String author, String description, long downloads, Set<String> categories) {
    }

    public Modrinth(String api, String gameVersion, String userAgent) {
        this.api = api;
        this.gameVersion = gameVersion;
        this.userAgent = userAgent;
    }

    /** The newest full release of a mod for a game version. */
    public Optional<Release> latest(String project, String gameVersion) throws IOException, InterruptedException {
        return latest(project, "fabric", List.of(gameVersion), false);
    }

    /**
     * @param loader "fabric" for mods, "minecraft" for texture packs
     * @param orBeta whether to use a beta or alpha version if there is no full release
     */
    public Optional<Release> latest(String project, String loader, List<String> gameVersions, boolean orBeta) throws IOException, InterruptedException {
        String query = "?loaders=" + encode(array(List.of(loader)).toString()) + "&game_versions=" + encode(array(gameVersions).toString());
        JsonElement versions = request(HttpRequest.newBuilder(URI.create(api + "/project/" + encode(project) + "/version" + query)).GET());
        JsonObject newest = null;
        if (versions != null) {
            for (JsonElement version : versions.getAsJsonArray()) {
                JsonObject candidate = version.getAsJsonObject();
                boolean usable = isRelease(candidate) || orBeta && isListed(candidate);
                if (usable && (newest == null || isRelease(candidate) && !isRelease(newest)
                        || isRelease(candidate) == isRelease(newest) && published(candidate).isAfter(published(newest)))) {
                    newest = candidate;
                }
            }
        }
        return newest == null ? Optional.empty() : Optional.of(release(newest));
    }

    /** Projects matching a text and at least one of the categories, most relevant first. */
    public List<Project> search(String type, String text, Collection<String> categories, List<String> gameVersions, int limit)
            throws IOException, InterruptedException {
        JsonArray facets = new JsonArray();
        facets.add(array(List.of("project_type:" + type)));
        facets.add(array(gameVersions.stream().map(version -> "versions:" + version).toList()));
        if (type.equals("mod")) {
            facets.add(array(List.of("categories:fabric")));
        }
        if (!categories.isEmpty()) {
            facets.add(array(categories.stream().map(category -> "categories:" + category).toList()));
        }
        String query = "?limit=" + limit + "&index=" + (text.isBlank() ? "downloads" : "relevance")
            + "&query=" + encode(text) + "&facets=" + encode(facets.toString());
        JsonElement answer = request(HttpRequest.newBuilder(URI.create(api + "/search" + query)).GET());
        List<Project> projects = new ArrayList<>();
        if (answer != null) {
            for (JsonElement hit : answer.getAsJsonObject().getAsJsonArray("hits")) {
                JsonObject project = hit.getAsJsonObject();
                projects.add(project(project, project.get("project_id").getAsString(), project.get("author").getAsString()));
            }
        }
        return projects;
    }

    /** The projects that files belong to. Files that aren't on Modrinth are left out. */
    public List<Project> projectsOf(Collection<String> sha512) throws IOException, InterruptedException {
        if (sha512.isEmpty()) {
            return List.of();
        }
        JsonObject body = new JsonObject();
        body.add("hashes", array(sha512));
        body.addProperty("algorithm", "sha512");
        JsonElement files = request(HttpRequest.newBuilder(URI.create(api + "/version_files"))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())));
        Set<String> ids = new TreeSet<>();
        if (files != null) {
            files.getAsJsonObject().asMap().values().forEach(version -> ids.add(version.getAsJsonObject().get("project_id").getAsString()));
        }
        List<Project> projects = new ArrayList<>();
        if (!ids.isEmpty()) {
            JsonElement answer = request(HttpRequest.newBuilder(URI.create(api + "/projects?ids=" + encode(array(ids).toString()))).GET());
            for (JsonElement project : answer == null ? new JsonArray() : answer.getAsJsonArray()) {
                projects.add(project(project.getAsJsonObject(), project.getAsJsonObject().get("id").getAsString(), ""));
            }
        }
        return projects;
    }

    private static Project project(JsonObject json, String id, String author) {
        Set<String> categories = new TreeSet<>();
        json.getAsJsonArray("categories").forEach(category -> categories.add(category.getAsString()));
        return new Project(id, json.get("title").getAsString(), author, json.get("description").getAsString(),
            json.get("downloads").getAsLong(), categories);
    }

    /** The newest release of whichever project a file belongs to. Empty if the file isn't on Modrinth. */
    public Optional<Release> latestFor(String sha512) throws IOException, InterruptedException {
        JsonObject body = new JsonObject();
        body.add("loaders", array(List.of("fabric")));
        body.add("game_versions", array(List.of(gameVersion)));
        JsonElement version = request(HttpRequest.newBuilder(URI.create(api + "/version_file/" + sha512 + "/update?algorithm=sha512"))
            .header("Content-Type", "application/json").POST(HttpRequest.BodyPublishers.ofString(body.toString())));
        return version == null || !isRelease(version.getAsJsonObject()) ? Optional.empty() : Optional.of(release(version.getAsJsonObject()));
    }

    public InputStream download(Release release) throws IOException, InterruptedException {
        boolean official = "https".equals(release.url().getScheme()) && DOWNLOADS.equals(release.url().getHost());
        if (!official && !api.startsWith("http://127.0.0.1:")) {
            throw new IOException("Unexpected download address " + release.url());
        }
        HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(release.url())
            .header("User-Agent", userAgent).timeout(Duration.ofMinutes(10)).build(), HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            response.body().close();
            throw new IOException("Download failed with status " + response.statusCode());
        }
        return response.body();
    }

    private JsonElement request(HttpRequest.Builder request) throws IOException, InterruptedException {
        HttpResponse<String> response = client.send(request.header("User-Agent", userAgent).timeout(Duration.ofSeconds(30)).build(),
            HttpResponse.BodyHandlers.ofString());
        if (response.statusCode() == 404) {
            return null;
        }
        if (response.statusCode() != 200) {
            throw new IOException("Modrinth answered with status " + response.statusCode());
        }
        try {
            return JsonParser.parseString(response.body());
        } catch (JsonParseException e) {
            throw new IOException("Modrinth sent an unreadable answer", e);
        }
    }

    private static boolean isRelease(JsonObject version) {
        return version.get("version_type").getAsString().equals("release") && isListed(version);
    }

    private static boolean isListed(JsonObject version) {
        return !version.has("status") || version.get("status").getAsString().equals("listed");
    }

    private static Instant published(JsonObject version) {
        return Instant.parse(version.get("date_published").getAsString());
    }

    private static Release release(JsonObject version) throws IOException {
        JsonObject file = null;
        for (JsonElement element : version.getAsJsonArray("files")) {
            JsonObject candidate = element.getAsJsonObject();
            if (file == null || candidate.get("primary").getAsBoolean()) {
                file = candidate;
            }
        }
        if (file == null) {
            throw new IOException("A version on Modrinth has no files");
        }
        List<String> requires = new ArrayList<>();
        if (version.has("dependencies")) {
            for (JsonElement element : version.getAsJsonArray("dependencies")) {
                JsonObject dependency = element.getAsJsonObject();
                if (dependency.get("dependency_type").getAsString().equals("required") && dependency.has("project_id")
                    && !dependency.get("project_id").isJsonNull()) {
                    requires.add(dependency.get("project_id").getAsString());
                }
            }
        }
        return new Release(version.get("version_number").getAsString(), file.get("filename").getAsString(),
            URI.create(file.get("url").getAsString()), file.getAsJsonObject("hashes").get("sha512").getAsString(), !isRelease(version), requires);
    }

    private static JsonArray array(Collection<String> values) {
        JsonArray array = new JsonArray();
        values.forEach(array::add);
        return array;
    }

    private static String encode(String value) {
        return URLEncoder.encode(value, StandardCharsets.UTF_8);
    }
}
