package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;
import org.junit.jupiter.api.Test;

class TextChunkingServiceTest {
    @Test
    void handlesNullBlankWhitespaceAndLineEndingNormalization() {
        TextChunkingService service = new TextChunkingService(new RagProperties(80, 10, 8, 0.35, 14000, 10));

        assertThat(service.chunk(null)).isEmpty();
        assertThat(service.chunk("   \t\n\r\n  ")).isEmpty();
        assertThat(TextChunkingService.normalize("First\r\n\r\n\r\nSecond\rThird"))
                .isEqualTo("First\n\nSecond\nThird");
    }

    @Test
    void chunksAreDeterministicOrderedAndHashed() {
        TextChunkingService service = new TextChunkingService(new RagProperties(80, 15, 8, 0.35, 14000, 10));
        String text = "Java Spring Boot PostgreSQL.\n\nBuilt APIs and integrations.\n\nWorked with Docker and AWS.";

        List<TextChunkingService.TextChunk> first = service.chunk(text);
        List<TextChunkingService.TextChunk> second = service.chunk(text);

        assertThat(first).isEqualTo(second);
        assertThat(first).extracting(TextChunkingService.TextChunk::chunkIndex).containsExactly(0, 1);
        assertThat(first).allSatisfy(chunk -> {
            assertThat(chunk.content()).isNotBlank();
            assertThat(chunk.contentHash()).hasSize(64);
        });
    }

    @Test
    void paragraphAwareChunkingAvoidsEmptyChunks() {
        TextChunkingService service = new TextChunkingService(new RagProperties(45, 10, 8, 0.35, 14000, 10));

        List<TextChunkingService.TextChunk> chunks = service.chunk("\n\nFirst paragraph has useful Java text.\n\n\nSecond paragraph mentions SQL.\n\n");

        assertThat(chunks).hasSizeGreaterThanOrEqualTo(2);
        assertThat(chunks).allSatisfy(chunk -> assertThat(chunk.content()).isNotBlank());
    }

    @Test
    void oversizedTextKeepsOverlapAndPrefersWordBoundaries() {
        TextChunkingService service = new TextChunkingService(new RagProperties(30, 10, 8, 0.35, 14000, 10));

        List<TextChunkingService.TextChunk> chunks = service.chunk("alpha beta gamma delta epsilon zeta eta theta iota kappa lambda");

        assertThat(chunks).hasSizeGreaterThan(1);
        assertThat(chunks.get(0).content().length()).isLessThanOrEqualTo(30);
        assertThat(chunks.get(1).content()).containsAnyOf("epsilon", "zeta", "eta", "theta");
    }

    @Test
    void singleLongWordProgressesWithoutInfiniteLoop() {
        TextChunkingService service = new TextChunkingService(new RagProperties(10, 4, 8, 0.35, 14000, 10));

        List<TextChunkingService.TextChunk> chunks = service.chunk("abcdefghijklmnopqrstuvwx");

        assertThat(chunks).extracting(TextChunkingService.TextChunk::content)
                .containsExactly("abcdefghij", "ghijklmnop", "mnopqrstuv", "stuvwx");
    }

    @Test
    void ragPropertiesRejectDangerousChunkConfiguration() {
        assertThatThrownBy(() -> new RagProperties(0, 0, 8, 0.35, 14000, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RagProperties(100, -1, 8, 0.35, 14000, 10)).isInstanceOf(IllegalArgumentException.class);
        assertThatThrownBy(() -> new RagProperties(100, 100, 8, 0.35, 14000, 10)).isInstanceOf(IllegalArgumentException.class);
    }

    @Test
    void equalNormalizedContentProducesEqualHashAndChangedContentChangesHash() {
        String first = TextChunkingService.hash(TextChunkingService.normalize("Java\r\n\r\nSpring"));
        String second = TextChunkingService.hash(TextChunkingService.normalize("Java\n\nSpring"));
        String changed = TextChunkingService.hash(TextChunkingService.normalize("Java\n\nSpring Boot"));

        assertThat(first).isEqualTo(second).hasSize(64);
        assertThat(changed).isNotEqualTo(first);
    }
}
