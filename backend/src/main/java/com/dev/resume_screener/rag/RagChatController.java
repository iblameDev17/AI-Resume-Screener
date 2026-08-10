package com.dev.resume_screener.rag;

import jakarta.validation.Valid;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/jobs/{jobId}/chat")
@RequiredArgsConstructor
public class RagChatController {
    private final RagIndexingService indexingService;
    private final RagChatService chatService;

    @GetMapping("/index")
    public RagIndexStatusResponse getIndexStatus(@PathVariable Long jobId) {
        return indexingService.status(jobId);
    }

    @PostMapping("/index")
    public RagIndexResponse prepareIndex(@PathVariable Long jobId) {
        return indexingService.prepare(jobId);
    }

    @GetMapping("/sessions")
    public List<ChatSessionResponse> sessions(@PathVariable Long jobId) {
        return chatService.listSessions(jobId);
    }

    @PostMapping("/sessions")
    public ResponseEntity<ChatSessionDetailResponse> createSession(@PathVariable Long jobId, @RequestBody(required = false) CreateChatSessionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(chatService.createSession(jobId, request));
    }

    @GetMapping("/sessions/{sessionId}")
    public ChatSessionDetailResponse getSession(@PathVariable Long jobId, @PathVariable Long sessionId) {
        return chatService.getSession(jobId, sessionId);
    }

    @DeleteMapping("/sessions/{sessionId}")
    public ResponseEntity<Void> deleteSession(@PathVariable Long jobId, @PathVariable Long sessionId) {
        chatService.deleteSession(jobId, sessionId);
        return ResponseEntity.noContent().build();
    }

    @PostMapping("/messages")
    public ChatQuestionResponse ask(@PathVariable Long jobId, @Valid @RequestBody ChatQuestionRequest request) {
        return chatService.ask(jobId, request);
    }
}
