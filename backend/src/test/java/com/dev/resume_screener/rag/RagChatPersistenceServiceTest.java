package com.dev.resume_screener.rag;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.user.CurrentUserService;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.List;
import org.junit.jupiter.api.Test;

class RagChatPersistenceServiceTest {
    private final JobRepository jobRepository = org.mockito.Mockito.mock(JobRepository.class);
    private final CurrentUserService currentUserService = org.mockito.Mockito.mock(CurrentUserService.class);
    private final ChatSessionRepository sessionRepository = org.mockito.Mockito.mock(ChatSessionRepository.class);
    private final ChatMessageRepository messageRepository = org.mockito.Mockito.mock(ChatMessageRepository.class);
    private final ObjectMapper objectMapper = new ObjectMapper();
    private final RagChatPersistenceService service = new RagChatPersistenceService(
            jobRepository,
            currentUserService,
            sessionRepository,
            messageRepository,
            new RagProperties(1200, 200, 8, 0.35, 14000, 10),
            objectMapper);

    @Test
    void scrubResumeSourcesRemovesDeletedExcerptAndPreservesOtherSources() throws Exception {
        RagSourceResponse deleted = new RagSourceResponse(1L, 2L, 3L, "Avery", "avery.pdf", "RESUME", "private deleted excerpt");
        RagSourceResponse retained = new RagSourceResponse(4L, 5L, 6L, "Blake", "blake.pdf", "RESUME", "safe retained excerpt");
        ChatMessage message = ChatMessage.builder().sourcesJson(objectMapper.writeValueAsString(List.of(deleted, retained))).build();
        when(messageRepository.findAll()).thenReturn(List.of(message));

        service.scrubResumeSources(3L);

        List<RagSourceResponse> scrubbed = objectMapper.readerForListOf(RagSourceResponse.class).readValue(message.getSourcesJson());
        assertThat(scrubbed).hasSize(2);
        assertThat(scrubbed.get(0).excerpt()).isEqualTo("Source unavailable because the resume was deleted.");
        assertThat(scrubbed.get(1).excerpt()).isEqualTo("safe retained excerpt");
        verify(messageRepository).save(message);
    }

    @Test
    void scrubResumeSourcesIgnoresMalformedAndUnrelatedMessages() {
        ChatMessage malformed = ChatMessage.builder().sourcesJson("not-json").build();
        ChatMessage unrelated = ChatMessage.builder().sourcesJson("[]").build();
        when(messageRepository.findAll()).thenReturn(List.of(malformed, unrelated));

        service.scrubResumeSources(99L);

        verify(messageRepository, never()).save(org.mockito.Mockito.any());
    }
}
