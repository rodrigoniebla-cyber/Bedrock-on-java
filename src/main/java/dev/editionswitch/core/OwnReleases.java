package dev.editionswitch.core;

import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import com.google.gson.JsonParser;
import com.google.gson.JsonPrimitive;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.net.http.HttpRequest;
import java.net.http.HttpResponse;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/** New versions of this mod, from the download folder of its GitHub repository. Written there by the release task. */
public final class OwnReleases {
    private final String folder;
    private final String userAgent;
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(15)).build();

    /** @param folder address of the folder, ending with a slash */
    public OwnReleases(String folder, String userAgent) {
        this.folder = folder;
        this.userAgent = userAgent;
    }

    /** The current version, if it is made for this game version. */
    public Optional<Modrinth.Release> latest(String gameVersion) throws IOException, InterruptedException {
        try (InputStream content = open("latest.json", Duration.ofSeconds(30))) {
            JsonObject json = JsonParser.parseString(new String(content.readAllBytes(), java.nio.charset.StandardCharsets.UTF_8)).getAsJsonObject();
            JsonArray games = json.getAsJsonArray("minecraft");
            if (!games.contains(new JsonPrimitive(gameVersion))) {
                return Optional.empty();
            }
            String file = json.get("file").getAsString();
            if (!file.matches("[A-Za-z0-9._-]+\\.jar")) {
                throw new IOException("Unexpected file name " + file);
            }
            return Optional.of(new Modrinth.Release(json.get("version").getAsString(), file, URI.create(folder + file),
                json.get("sha512").getAsString(), false, List.of()));
        }
    }

    public InputStream download(Modrinth.Release release) throws IOException, InterruptedException {
        return open(release.fileName(), Duration.ofMinutes(10));
    }

    private InputStream open(String file, Duration timeout) throws IOException, InterruptedException {
        HttpResponse<InputStream> response = client.send(HttpRequest.newBuilder(URI.create(folder + file))
            .header("User-Agent", userAgent).timeout(timeout).build(), HttpResponse.BodyHandlers.ofInputStream());
        if (response.statusCode() != 200) {
            response.body().close();
            throw new IOException("GitHub answered with status " + response.statusCode());
        }
        return response.body();
    }
}
