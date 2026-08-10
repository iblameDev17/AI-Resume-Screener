package com.dev.resume_screener.screening;
import java.util.List; public record ScreeningBatchResponse(Long jobId,int totalCandidates,int attemptedCount,int screenedCount,int failedCount,int skippedCount,boolean quotaReached,List<ScreeningItemResponse> results) { }
