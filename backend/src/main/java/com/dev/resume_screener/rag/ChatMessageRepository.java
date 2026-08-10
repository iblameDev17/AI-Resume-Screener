package com.dev.resume_screener.rag;

import java.util.List;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;

public interface ChatMessageRepository extends JpaRepository<ChatMessage, Long> {
    List<ChatMessage> findBySessionOrderByCreatedAtAsc(ChatSession session);
    List<ChatMessage> findBySessionOrderByCreatedAtDesc(ChatSession session, Pageable pageable);
    void deleteAllBySession(ChatSession session);
}
