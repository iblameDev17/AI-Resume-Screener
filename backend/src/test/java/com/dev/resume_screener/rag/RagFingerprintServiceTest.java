package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

class RagFingerprintServiceTest {
    private final RagFingerprintService service = new RagFingerprintService();

    @Test
    void sourceHashIsDeterministicAndNormalizesWhitespace() {
        String first = service.sourceHash("Candidate: Avery\r\n\r\nJava   Spring");
        String second = service.sourceHash("Candidate: Avery\n\nJava Spring");

        assertThat(first).isEqualTo(second).hasSize(64);
    }

    @Test
    void sourceHashChangesWhenEmbeddedSourceInputsChange() {
        String base = service.sourceHash("Candidate: Avery\nResume file: a.pdf\nSource type: RESUME\n\nJava\n\nAI score: 80/100");

        assertThat(service.sourceHash("Candidate: Blake\nResume file: a.pdf\nSource type: RESUME\n\nJava\n\nAI score: 80/100")).isNotEqualTo(base);
        assertThat(service.sourceHash("Candidate: Avery\nResume file: b.pdf\nSource type: RESUME\n\nJava\n\nAI score: 80/100")).isNotEqualTo(base);
        assertThat(service.sourceHash("Candidate: Avery\nResume file: a.pdf\nSource type: RESUME\n\nPython\n\nAI score: 80/100")).isNotEqualTo(base);
        assertThat(service.sourceHash("Candidate: Avery\nResume file: a.pdf\nSource type: RESUME\n\nJava\n\nAI score: 81/100")).isNotEqualTo(base);
    }

    @Test
    void configurationHashChangesForEveryConfigInput() {
        String base = service.configurationHash("gemini-embedding-2", 768, 1200, 200);

        assertThat(service.configurationHash("other-model", 768, 1200, 200)).isNotEqualTo(base);
        assertThat(service.configurationHash("gemini-embedding-2", 1536, 1200, 200)).isNotEqualTo(base);
        assertThat(service.configurationHash("gemini-embedding-2", 768, 1000, 200)).isNotEqualTo(base);
        assertThat(service.configurationHash("gemini-embedding-2", 768, 1200, 100)).isNotEqualTo(base);
    }

    @Test
    void nullModelIsHandledConsistently() {
        assertThat(service.configurationHash(null, 768, 1200, 200))
                .isEqualTo(service.configurationHash(null, 768, 1200, 200));
    }
}
