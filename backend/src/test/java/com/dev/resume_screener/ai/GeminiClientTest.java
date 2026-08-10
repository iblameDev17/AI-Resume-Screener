package com.dev.resume_screener.ai;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.util.Map;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;

class GeminiClientTest {

    private HttpServer server;

    @AfterEach
    void tearDown() {
        if (server != null) {
            server.stop(0);
        }
    }

    @Test
    void shouldRejectMissingApiKeyBeforeCallingGemini() {
        GeminiClient client = new GeminiClient(new GeminiProperties("", "model", "http://localhost", 0, 2, 1));

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiConfigurationException.class)
                .hasMessage("AI screening is not configured.");
    }

    @Test
    void shouldNotRetryInvalidModel404() throws Exception {
        AtomicInteger calls = startServer(404);
        GeminiClient client = client(2);

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiInvalidModelException.class)
                .hasMessage("The configured AI model is unavailable.");
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldNotRetryUnauthorized401() throws Exception {
        AtomicInteger calls = startServer(401);
        GeminiClient client = client(2);

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiCredentialsException.class)
                .hasMessage("AI screening credentials are invalid or do not have access.");
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldNotRetryBadRequest400() throws Exception {
        AtomicInteger calls = startServer(400);
        GeminiClient client = client(2);

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiBadRequestException.class)
                .hasMessage("The AI screening request could not be processed.");
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldNotRetryRateLimit429() throws Exception {
        AtomicInteger calls = startServer(429);
        GeminiClient client = client(2);

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiRateLimitException.class)
                .hasMessage("The AI screening limit has been reached. Completed results were saved.");
        assertThat(calls).hasValue(1);
    }

    @Test
    void shouldRetryTemporary5xxFailuresOnlyUpToConfiguredRetries() throws Exception {
        AtomicInteger calls = startServer(503);
        GeminiClient client = client(2);

        assertThatThrownBy(() -> client.generateContent("prompt", Map.of()))
                .isInstanceOf(GeminiTemporaryException.class)
                .hasMessage("AI screening is temporarily unavailable.");
        assertThat(calls).hasValue(3);
    }

    private GeminiClient client(int maxRetries) {
        return new GeminiClient(new GeminiProperties("key", "gemini-test", baseUrl(), 0, maxRetries, 5));
    }

    private String baseUrl() {
        return "http://localhost:" + server.getAddress().getPort();
    }

    private AtomicInteger startServer(int status) throws IOException {
        AtomicInteger calls = new AtomicInteger();
        server = HttpServer.create(new InetSocketAddress(0), 0);
        server.createContext("/v1beta/models/gemini-test:generateContent", exchange -> handle(exchange, status, calls));
        server.start();
        return calls;
    }

    private void handle(HttpExchange exchange, int status, AtomicInteger calls) throws IOException {
        calls.incrementAndGet();
        byte[] body = "{}".getBytes(StandardCharsets.UTF_8);
        exchange.sendResponseHeaders(status, body.length);
        exchange.getResponseBody().write(body);
        exchange.close();
    }
}