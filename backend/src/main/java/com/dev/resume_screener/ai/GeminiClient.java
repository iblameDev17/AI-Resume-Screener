package com.dev.resume_screener.ai;

import com.fasterxml.jackson.databind.JsonNode;
import java.time.Duration;
import java.util.Map;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.http.HttpStatusCode;
import org.springframework.stereotype.Component;
import org.springframework.util.StringUtils;
import org.springframework.web.reactive.function.client.WebClient;

@Component
@RequiredArgsConstructor
public class GeminiClient {
    private static final Logger LOG = LoggerFactory.getLogger(GeminiClient.class);
    private final GeminiProperties properties;

    public JsonNode generateContent(String prompt, Map<String, Object> schema) {
        if (!StringUtils.hasText(properties.apiKey())) {
            throw new GeminiConfigurationException();
        }

        Map<String, Object> request = Map.of(
                "contents", new Object[]{Map.of("parts", new Object[]{Map.of("text", prompt)})},
                "generationConfig", Map.of("responseMimeType", "application/json", "responseSchema", schema));

        for (int attempt = 0; attempt <= properties.maxRetries(); attempt++) {
            try {
                return WebClient.builder()
                        .baseUrl(properties.baseUrl())
                        .build()
                        .post()
                        .uri("/v1beta/models/{model}:generateContent", properties.model())
                        .header("x-goog-api-key", properties.apiKey())
                        .bodyValue(request)
                        .retrieve()
                        .onStatus(status -> status.value() == 400, response ->
                                response.bodyToMono(String.class)
                                        .defaultIfEmpty("{}")
                                        .map(body -> {
                                            LOG.error("Gemini 400 Bad Request: {}", body);
                                            return new GeminiBadRequestException();
                                        })
                                        .flatMap(reactor.core.publisher.Mono::error))
                        .onStatus(status -> status.value() == 401 || status.value() == 403, response -> reactor.core.publisher.Mono.error(new GeminiCredentialsException()))
                        .onStatus(status -> status.value() == 404, response -> reactor.core.publisher.Mono.error(new GeminiInvalidModelException()))
                        .onStatus(status -> status.value() == 429, response -> reactor.core.publisher.Mono.error(new GeminiRateLimitException()))
                        .onStatus(HttpStatusCode::is5xxServerError, response -> reactor.core.publisher.Mono.error(new GeminiTemporaryException()))
                        .onStatus(HttpStatusCode::isError, response -> reactor.core.publisher.Mono.error(new GeminiBadRequestException()))
                        .bodyToMono(JsonNode.class)
                        .block(Duration.ofSeconds(properties.timeoutSeconds()));
            } catch (GeminiRateLimitException
                     | GeminiConfigurationException
                     | GeminiBadRequestException
                     | GeminiCredentialsException
                     | GeminiInvalidModelException exception) {
                throw exception;
            } catch (GeminiTemporaryException exception) {
                retryOrThrow(attempt, exception);
            } catch (Exception exception) {
                retryOrThrow(attempt, new GeminiTemporaryException());
            }
        }

        throw new GeminiTemporaryException();
    }

    private void retryOrThrow(int attempt, GeminiTemporaryException exception) {
        if (attempt >= properties.maxRetries()) {
            throw exception;
        }
        pause(500L * (1L << attempt));
    }

    private void pause(long ms) {
        try {
            Thread.sleep(ms);
        } catch (InterruptedException exception) {
            Thread.currentThread().interrupt();
            throw new GeminiTemporaryException();
        }
    }
}
