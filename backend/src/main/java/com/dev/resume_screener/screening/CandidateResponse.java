package com.dev.resume_screener.screening;
import java.time.LocalDateTime; import java.util.List;
public record CandidateResponse(Long candidateId,Long resumeId,String fileName,String candidateName,String email,Integer aiScore,List<String> matchedSkills,List<String> missingSkills,String aiExplanation,LocalDateTime screenedAt,String status) { }
