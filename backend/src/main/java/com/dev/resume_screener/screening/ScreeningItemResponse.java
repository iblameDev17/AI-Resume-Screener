package com.dev.resume_screener.screening;
public record ScreeningItemResponse(Long candidateId,Long resumeId,String fileName,ScreeningItemStatus status,Integer score,String candidateName,String message) { }
