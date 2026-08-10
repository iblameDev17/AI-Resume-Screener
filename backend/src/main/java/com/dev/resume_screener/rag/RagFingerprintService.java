package com.dev.resume_screener.rag;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import org.springframework.stereotype.Service;

@Service
public class RagFingerprintService {
    public static final String SOURCE_FORMAT_VERSION = "rag-source-v2";

    public String sourceHash(String sourceText) {
        return sha256(SOURCE_FORMAT_VERSION + "\n" + TextChunkingService.normalize(sourceText));
    }

    public String configurationHash(String embeddingModel, int embeddingDimensions, int chunkSize, int chunkOverlap) {
        return sha256(String.join("|",
                SOURCE_FORMAT_VERSION,
                embeddingModel == null ? "" : embeddingModel,
                Integer.toString(embeddingDimensions),
                Integer.toString(chunkSize),
                Integer.toString(chunkOverlap)));
    }

    public String sha256(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            return HexFormat.of().formatHex(digest.digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (NoSuchAlgorithmException exception) {
            throw new IllegalStateException("SHA-256 is not available.", exception);
        }
    }
}
