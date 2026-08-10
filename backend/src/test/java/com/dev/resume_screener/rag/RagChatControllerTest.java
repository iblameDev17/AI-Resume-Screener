package com.dev.resume_screener.rag;

import static org.hamcrest.Matchers.containsString;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.delete;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dev.resume_screener.exception.GlobalExceptionHandler;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.List;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.http.MediaType;
import org.springframework.validation.beanvalidation.LocalValidatorFactoryBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.setup.MockMvcBuilders;

class RagChatControllerTest {
    private RagIndexingService indexingService;
    private RagChatService chatService;
    private MockMvc mockMvc;
    private final ObjectMapper objectMapper = new ObjectMapper();

    @BeforeEach
    void setUp() {
        indexingService = org.mockito.Mockito.mock(RagIndexingService.class);
        chatService = org.mockito.Mockito.mock(RagChatService.class);
        LocalValidatorFactoryBean validator = new LocalValidatorFactoryBean();
        validator.afterPropertiesSet();
        mockMvc = MockMvcBuilders.standaloneSetup(new RagChatController(indexingService, chatService))
                .setControllerAdvice(new GlobalExceptionHandler())
                .setValidator(validator)
                .build();
    }

    @Test
    void getsIndexStatusAndPreparesIndex() throws Exception {
        when(indexingService.status(7L)).thenReturn(statusResponse("READY"));
        when(indexingService.prepare(7L)).thenReturn(new RagIndexResponse(7L, "READY", 1, 2, 0, 0, 1, 0, 0, "Ready"));

        mockMvc.perform(get("/api/jobs/7/chat/index"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("READY"));
        mockMvc.perform(post("/api/jobs/7/chat/index"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.indexedChunks").value(2));
    }

    @Test
    void managesSessionsAndMessages() throws Exception {
        ChatSessionResponse session = new ChatSessionResponse(3L, 7L, "Session", LocalDateTime.now(), LocalDateTime.now());
        ChatMessageResponse user = new ChatMessageResponse(10L, "USER", "Question?", List.of(), LocalDateTime.now());
        ChatMessageResponse assistant = new ChatMessageResponse(11L, "ASSISTANT", "Answer", List.of(), LocalDateTime.now());
        when(chatService.listSessions(7L)).thenReturn(List.of(session));
        when(chatService.createSession(eq(7L), any())).thenReturn(new ChatSessionDetailResponse(session, List.of()));
        when(chatService.getSession(7L, 3L)).thenReturn(new ChatSessionDetailResponse(session, List.of(user, assistant)));
        when(chatService.ask(eq(7L), any())).thenReturn(new ChatQuestionResponse(3L, user, assistant));

        mockMvc.perform(get("/api/jobs/7/chat/sessions"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].id").value(3));
        mockMvc.perform(post("/api/jobs/7/chat/sessions").contentType(MediaType.APPLICATION_JSON).content("{}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.session.id").value(3));
        mockMvc.perform(get("/api/jobs/7/chat/sessions/3"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.messages[0].role").value("USER"));
        mockMvc.perform(post("/api/jobs/7/chat/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChatQuestionRequest(3L, "Question?"))))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.assistantMessage.content").value("Answer"));
        mockMvc.perform(delete("/api/jobs/7/chat/sessions/3"))
                .andExpect(status().isNoContent());
        verify(chatService).deleteSession(7L, 3L);
    }

    @Test
    void rejectsBlankAndOversizedQuestions() throws Exception {
        mockMvc.perform(post("/api/jobs/7/chat/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChatQuestionRequest(null, " "))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("Enter a question")));
        mockMvc.perform(post("/api/jobs/7/chat/messages")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content(objectMapper.writeValueAsString(new ChatQuestionRequest(null, "x".repeat(2001)))))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value(containsString("2000")));
    }

    private RagIndexStatusResponse statusResponse(String status) {
        return new RagIndexStatusResponse(7L, status, 1, 1, 1, 0, 0, 2, 0, 0, "gemini-embedding-2", 768, "config", RagFingerprintService.SOURCE_FORMAT_VERSION, false, "Ready");
    }
}
