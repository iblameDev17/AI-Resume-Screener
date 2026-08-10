package com.dev.resume_screener.rag;

import com.dev.resume_screener.exception.ResourceNotFoundException;
import com.dev.resume_screener.job.Job;
import com.dev.resume_screener.job.JobRepository;
import com.dev.resume_screener.user.CurrentUserService;
import com.dev.resume_screener.user.User;
import com.fasterxml.jackson.core.JsonProcessingException;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.time.LocalDateTime;
import java.util.Comparator;
import java.util.List;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.util.StringUtils;

@Service
@RequiredArgsConstructor
public class RagChatPersistenceService {
    private static final String DELETED_EXCERPT = "Source unavailable because the resume was deleted.";

    private final JobRepository jobRepository;
    private final CurrentUserService currentUserService;
    private final ChatSessionRepository sessionRepository;
    private final ChatMessageRepository messageRepository;
    private final RagProperties ragProperties;
    private final ObjectMapper objectMapper;

    @Transactional
    public AskContext startQuestion(Long jobId, ChatQuestionRequest request, RagIndexStatusResponse indexStatus) {
        if (request == null || !StringUtils.hasText(request.question())) {
            throw new IllegalArgumentException("Enter a question before sending.");
        }
        Job job = getOwnedJob(jobId);
        ChatSession session = request.sessionId() == null
                ? sessionRepository.save(ChatSession.builder().job(job).createdBy(currentUserService.getCurrentUser()).title(trimTitle(request.question())).build())
                : getOwnedSession(job, request.sessionId());
        String question = request.question().trim();
        ChatMessage userMessage = messageRepository.save(ChatMessage.builder()
                .session(session)
                .role(ChatRole.USER)
                .content(question)
                .build());
        List<HistoryMessage> history = messageRepository.findBySessionOrderByCreatedAtDesc(session, PageRequest.of(0, ragProperties.maxHistoryMessages()))
                .stream()
                .sorted(Comparator.comparing(ChatMessage::getCreatedAt))
                .map(message -> new HistoryMessage(message.getRole().name(), message.getContent(), message.getCreatedAt()))
                .toList();
        return new AskContext(
                new JobContext(job.getId(), job.getTitle(), job.getRequiredSkills(), job.getDescription()),
                new SessionContext(session.getId(), session.getTitle()),
                new ChatMessageResponse(userMessage.getId(), userMessage.getRole().name(), userMessage.getContent(), List.of(), userMessage.getCreatedAt()),
                history,
                question,
                indexStatus.status());
    }

    @Transactional
    public ChatQuestionResponse finishAnswer(AskContext context, String answer, List<RagSourceResponse> sources) {
        Job job = getOwnedJob(context.job().id());
        ChatSession session = getOwnedSession(job, context.session().id());
        ChatMessage assistant = messageRepository.save(ChatMessage.builder()
                .session(session)
                .role(ChatRole.ASSISTANT)
                .content(StringUtils.hasText(answer) ? answer.trim() : RagChatService.INSUFFICIENT)
                .sourcesJson(writeSources(sources))
                .build());
        session.setUpdatedAt(LocalDateTime.now());
        sessionRepository.save(session);
        return new ChatQuestionResponse(context.session().id(), context.userMessage(), toMessageResponse(assistant));
    }

    @Transactional(readOnly = true)
    public List<ChatSessionResponse> listSessions(Long jobId) {
        Job job = getOwnedJob(jobId);
        User user = currentUserService.getCurrentUser();
        return sessionRepository.findByJobAndCreatedByOrderByUpdatedAtDesc(job, user).stream().map(this::toSessionResponse).toList();
    }

    @Transactional
    public ChatSessionDetailResponse createSession(Long jobId, CreateChatSessionRequest request) {
        Job job = getOwnedJob(jobId);
        User user = currentUserService.getCurrentUser();
        String title = StringUtils.hasText(request == null ? null : request.title()) ? trimTitle(request.title()) : "New conversation";
        ChatSession session = sessionRepository.save(ChatSession.builder().job(job).createdBy(user).title(title).build());
        return new ChatSessionDetailResponse(toSessionResponse(session), List.of());
    }

    @Transactional(readOnly = true)
    public ChatSessionDetailResponse getSession(Long jobId, Long sessionId) {
        Job job = getOwnedJob(jobId);
        ChatSession session = getOwnedSession(job, sessionId);
        return new ChatSessionDetailResponse(toSessionResponse(session), messageRepository.findBySessionOrderByCreatedAtAsc(session).stream().map(this::toMessageResponse).toList());
    }

    @Transactional
    public void deleteSession(Long jobId, Long sessionId) {
        Job job = getOwnedJob(jobId);
        ChatSession session = getOwnedSession(job, sessionId);
        sessionRepository.delete(session);
    }

    @Transactional
    public void deleteJobHistory(Job job) {
        sessionRepository.deleteAllByJob(job);
    }

    @Transactional
    public void scrubResumeSources(Long resumeId) {
        List<ChatMessage> messages = messageRepository.findAll();
        for (ChatMessage message : messages) {
            List<RagSourceResponse> sources = readSources(message.getSourcesJson());
            if (sources.isEmpty()) continue;
            boolean changed = false;
            List<RagSourceResponse> scrubbed = sources.stream().map(source -> {
                if (!resumeId.equals(source.resumeId())) return source;
                return new RagSourceResponse(source.chunkId(), source.candidateId(), source.resumeId(), source.candidateName(), source.resumeFileName(), source.sourceType(), DELETED_EXCERPT);
            }).toList();
            for (int i = 0; i < sources.size(); i++) {
                if (!java.util.Objects.equals(sources.get(i).excerpt(), scrubbed.get(i).excerpt())) {
                    changed = true;
                    break;
                }
            }
            if (changed) {
                message.setSourcesJson(writeSources(scrubbed));
                messageRepository.save(message);
            }
        }
    }

    private String writeSources(List<RagSourceResponse> sources) {
        try {
            return objectMapper.writeValueAsString(sources);
        } catch (JsonProcessingException exception) {
            return "[]";
        }
    }

    private List<RagSourceResponse> readSources(String json) {
        if (!StringUtils.hasText(json)) return List.of();
        try {
            return objectMapper.readerForListOf(RagSourceResponse.class).readValue(json);
        } catch (JsonProcessingException exception) {
            return List.of();
        }
    }

    private ChatMessageResponse toMessageResponse(ChatMessage message) {
        return new ChatMessageResponse(message.getId(), message.getRole().name(), message.getContent(), readSources(message.getSourcesJson()), message.getCreatedAt());
    }

    private ChatSessionResponse toSessionResponse(ChatSession session) {
        return new ChatSessionResponse(session.getId(), session.getJob().getId(), session.getTitle(), session.getCreatedAt(), session.getUpdatedAt());
    }

    private ChatSession getOwnedSession(Job job, Long sessionId) {
        return sessionRepository.findByIdAndJobAndCreatedBy(sessionId, job, currentUserService.getCurrentUser())
                .orElseThrow(() -> new ResourceNotFoundException("This conversation is no longer available."));
    }

    private Job getOwnedJob(Long jobId) {
        return jobRepository.findByIdAndCreatedBy(jobId, currentUserService.getCurrentUser())
                .orElseThrow(() -> new ResourceNotFoundException("The requested job could not be found."));
    }

    private String trimTitle(String title) {
        String compact = title == null ? "New conversation" : title.replaceAll("\\s+", " ").trim();
        if (!StringUtils.hasText(compact)) return "New conversation";
        return compact.length() <= 80 ? compact : compact.substring(0, 77) + "...";
    }

    public record AskContext(JobContext job, SessionContext session, ChatMessageResponse userMessage, List<HistoryMessage> history, String question, String indexStatus) { }
    public record JobContext(Long id, String title, String requiredSkills, String description) { }
    public record SessionContext(Long id, String title) { }
    public record HistoryMessage(String role, String content, LocalDateTime createdAt) { }
}

