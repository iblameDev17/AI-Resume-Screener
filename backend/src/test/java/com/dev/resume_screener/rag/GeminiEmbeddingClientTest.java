package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.dev.resume_screener.ai.GeminiProperties;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.concurrent.atomic.AtomicReference;
import java.util.stream.Collectors;
import java.util.stream.IntStream;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GeminiEmbeddingClientTest {
    private HttpServer server;

    @AfterEach
    void stopServer() {
        if (server != null) server.stop(0);
    }

    @Test
    void sendsOfficialEmbedContentShapeAndParsesVector() throws IOException {
        AtomicReference<String> path = new AtomicReference<>();
        AtomicReference<String> body = new AtomicReference<>();
        startServer(200, embeddingResponse(768), path, body);
        GeminiEmbeddingClient client = new GeminiEmbeddingClient(new GeminiProperties("key", "gen", "gemini-embedding-2", 768, baseUrl(), 0, 0, 5));

        float[] vector = client.embedQuery("Who knows Java?");

        assertThat(path.get()).isEqualTo("/v1beta/models/gemini-embedding-2:embedContent");
        assertThat(body.get()).contains("content", "parts", "embedContentConfig", "outputDimensionality", "768", "Search query seeking relevant candidate evidence");
        assertThat(vector).hasSize(768);
        assertThat(vector[0]).isEqualTo(0.001f);
    }

    @Test
    void rejectsWrongDimension() throws IOException {
        startServer(200, embeddingResponse(767), new AtomicReference<>(), new AtomicReference<>());
        GeminiEmbeddingClient client = new GeminiEmbeddingClient(new GeminiProperties("key", "gen", "gemini-embedding-2", 768, baseUrl(), 0, 0, 5));

        assertThatThrownBy(() -> client.embedDocument("evidence"))
                .isInstanceOf(EmbeddingResponseException.class)
                .hasMessageContaining("dimension");
    }

    @Test
    void rejectsUnsupportedConfiguredDimensionBeforeCallingGemini() throws IOException {
        startServer(200, embeddingResponse(3), new AtomicReference<>(), new AtomicReference<>());
        GeminiEmbeddingClient client = new GeminiEmbeddingClient(new GeminiProperties("key", "gen", "gemini-embedding-2", 3, baseUrl(), 0, 0, 5));

        assertThatThrownBy(() -> client.embedDocument("evidence"))
                .isInstanceOf(EmbeddingConfigurationException.class)
                .hasMessageContaining("768");
    }

    @Test
    void mapsQuotaWithoutRetrying() throws IOException {
        startServer(429, "{}", new AtomicReference<>(), new AtomicReference<>());
        GeminiEmbeddingClient client = new GeminiEmbeddingClient(new GeminiProperties("key", "gen", "gemini-embedding-2", 768, baseUrl(), 0, 2, 5));

        assertThatThrownBy(() -> client.embedQuery("question"))
                .isInstanceOf(EmbeddingRateLimitException.class);
    }

    private void startServer(int status, String response, AtomicReference<String> path, AtomicReference<String> body) throws IOException {
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/", exchange -> {
            path.set(exchange.getRequestURI().getPath());
            body.set(new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8));
            exchange.getResponseHeaders().set("Content-Type", "application/json");
            byte[] bytes = response.getBytes(StandardCharsets.UTF_8);
            exchange.sendResponseHeaders(status, bytes.length);
            exchange.getResponseBody().write(bytes);
            exchange.close();
        });
        server.start();
    }

    private String embeddingResponse(int dimensions) {
        String values = IntStream.range(0, dimensions)
                .mapToObj(index -> index == 0 ? "0.001" : "0.0")
                .collect(Collectors.joining(","));
        return "{\"embedding\":{\"values\":[" + values + "]}}";
    }

    private String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }
}
