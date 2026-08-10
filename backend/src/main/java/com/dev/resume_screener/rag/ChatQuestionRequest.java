package com.dev.resume_screener.rag;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record ChatQuestionRequest(
        Long sessionId,
        @NotBlank(message = "Enter a question before sending.")
        @Size(max = 2000, message = "Questions must be 2000 characters or fewer.")
        String question) { }
