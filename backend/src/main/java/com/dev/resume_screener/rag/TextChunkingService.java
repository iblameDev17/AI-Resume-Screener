package com.dev.resume_screener.rag;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.ArrayList;
import java.util.HexFormat;
import java.util.List;
import java.util.regex.Pattern;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;

@Service
public class TextChunkingService {
    private static final Pattern BLANK_LINES = Pattern.compile("(\\R\\s*){2,}");
    private final RagProperties properties;

    public TextChunkingService(RagProperties properties) {
        this.properties = properties;
    }

    public List<TextChunk> chunk(String text) {
        String normalized = normalize(text);
        if (!StringUtils.hasText(normalized)) {
            return List.of();
        }

        List<String> paragraphs = List.of(normalized.split("\\n\\n"));
        List<String> chunks = new ArrayList<>();
        StringBuilder current = new StringBuilder();
        for (String paragraph : paragraphs) {
            if (!StringUtils.hasText(paragraph)) {
                continue;
            }
            if (current.length() > 0 && current.length() + paragraph.length() + 2 > properties.chunkSize()) {
                chunks.add(current.toString().trim());
                current = new StringBuilder(overlapFrom(current.toString()));
            }
            if (paragraph.length() > properties.chunkSize()) {
                if (current.length() > 0) {
                    chunks.add(current.toString().trim());
                    current = new StringBuilder(overlapFrom(current.toString()));
                }
                splitOversized(paragraph, chunks);
            } else {
                if (current.length() > 0) {
                    current.append("\n\n");
                }
                current.append(paragraph.trim());
            }
        }
        if (StringUtils.hasText(current)) {
            chunks.add(current.toString().trim());
        }

        List<TextChunk> result = new ArrayList<>();
        for (String chunk : chunks.stream().filter(StringUtils::hasText).toList()) {
            result.add(new TextChunk(result.size(), chunk, hash(chunk)));
        }
        return result;
    }

    private void splitOversized(String text, List<String> chunks) {
        int start = 0;
        while (start < text.length()) {
            int end = Math.min(text.length(), start + properties.chunkSize());
            if (end < text.length()) {
                int space = text.lastIndexOf(' ', end);
                if (space > start + properties.chunkSize() / 2) {
                    end = space;
                }
            }
            String chunk = text.substring(start, end).trim();
            if (StringUtils.hasText(chunk)) chunks.add(chunk);
            if (end >= text.length()) break;
            int nextStart = end - properties.chunkOverlap();
            start = nextStart > start ? nextStart : end;
        }
    }

    private String overlapFrom(String text) {
        int overlap = Math.min(properties.chunkOverlap(), text.length());
        if (overlap == 0) return "";
        int start = text.length() - overlap;
        int space = text.indexOf(' ', start);
        return space > 0 ? text.substring(space + 1).trim() : text.substring(start).trim();
    }

    static String normalize(String text) {
        if (text == null) return "";
        String normalized = text.replace("\r\n", "\n").replace('\r', '\n');
        normalized = BLANK_LINES.matcher(normalized).replaceAll("\n\n");
        return normalized.replaceAll("[ \\t]+", " ").trim();
    }

    static String hash(String content) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(content.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }

    public record TextChunk(int chunkIndex, String content, String contentHash) { }
}

