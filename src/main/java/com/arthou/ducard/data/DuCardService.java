package com.arthou.ducard.data;

import com.google.gson.JsonObject;
import java.io.IOException;
import java.net.URI;
import java.net.http.*;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Duration;
import java.util.Properties;
import java.util.UUID;
import java.util.concurrent.CompletableFuture;

/** Asynchronous client for the private Network Service endpoints. */
public final class DuCardService {
    public record Record(long revision, Profile profile) {}
    private final HttpClient client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(2)).build();
    private final URI endpoint;
    private final String token;

    public DuCardService(Path file) throws IOException {
        this(file, "service-url", "service-token");
    }

    public static DuCardService fromNetworkService(Path file) throws IOException {
        return new DuCardService(file, "endpoint", "token");
    }

    private DuCardService(Path file, String endpointKey, String tokenKey) throws IOException {
        var config = new Properties();
        try (var reader = Files.newBufferedReader(file)) {
            config.load(reader);
        }
        endpoint = URI.create(config.getProperty(endpointKey, ""));
        token = config.getProperty(tokenKey, "");
        if (endpoint.getHost() == null || !("http".equals(endpoint.getScheme()) || "https".equals(endpoint.getScheme()))
                || endpoint.getUserInfo() != null || token.length() < 32)
            throw new IOException("Invalid DuCard service configuration");
    }

    public CompletableFuture<Record> read(UUID player) {
        return request(requestFor(player).GET().build()).thenApply(body -> {
            var row = JsonData.JSON.fromJson(body, JsonObject.class);
            return new Record(row.get("revision").getAsLong(), JsonData.JSON.fromJson(row.get("profile"), Profile.class));
        });
    }

    public CompletableFuture<Record> save(long revision, Profile profile) {
        var payload = new JsonObject();
        payload.addProperty("revision", revision);
        payload.add("profile", JsonData.JSON.toJsonTree(profile));
        return request(requestFor(UUID.fromString(profile.uuid))
                .header("Content-Type", "application/json")
                .PUT(HttpRequest.BodyPublishers.ofString(payload.toString())).build())
                .thenApply(body -> new Record(JsonData.JSON.fromJson(body, JsonObject.class)
                        .get("revision").getAsLong(), profile));
    }

    private HttpRequest.Builder requestFor(UUID player) {
        return HttpRequest.newBuilder(endpoint.resolve("/v1/ducard/" + player))
                .timeout(Duration.ofSeconds(3)).header("Authorization", "Bearer " + token);
    }

    private CompletableFuture<String> request(HttpRequest request) {
        return client.sendAsync(request, HttpResponse.BodyHandlers.ofString()).thenApply(response -> {
            if (response.statusCode() != 200) throw new IllegalStateException("DuCard service request failed");
            return response.body();
        });
    }
}
