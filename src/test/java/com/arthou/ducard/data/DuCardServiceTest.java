package com.arthou.ducard.data;

import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;

import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.UUID;
import java.util.concurrent.TimeUnit;

import static org.junit.jupiter.api.Assertions.assertEquals;

class DuCardServiceTest {
    @Test
    void readsLobbyCardsUsingTheBackendNetworkConfiguration(@TempDir Path directory) throws Exception {
        var id = UUID.randomUUID();
        var token = "local-test-token-for-ducard-profile-reads";
        var server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/v1/ducard/" + id, exchange -> {
            try (exchange) {
                if (!("Bearer " + token).equals(exchange.getRequestHeaders().getFirst("Authorization"))) {
                    exchange.sendResponseHeaders(401, -1);
                    return;
                }
                var profile = new Profile();
                profile.uuid = id.toString();
                profile.complete = true;
                profile.fields.put("name", "Lobby card");
                var body = JsonData.JSON.toJson(new DuCardService.Record(1, profile)).getBytes(StandardCharsets.UTF_8);
                exchange.sendResponseHeaders(200, body.length);
                exchange.getResponseBody().write(body);
            }
        });
        server.start();
        try {
            var settings = directory.resolve("dusmp-network-service.properties");
            Files.writeString(settings, "endpoint=http://127.0.0.1:" + server.getAddress().getPort() + "\ntoken=" + token);
            var result = DuCardService.fromNetworkService(settings).read(id).get(5, TimeUnit.SECONDS);
            assertEquals(1, result.revision());
            assertEquals("Lobby card", result.profile().fields.get("name"));
        } finally {
            server.stop(0);
        }
    }
}
