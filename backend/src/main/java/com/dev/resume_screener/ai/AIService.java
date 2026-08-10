package com.dev.resume_screener.ai;
import com.dev.resume_screener.job.Job;
import com.fasterxml.jackson.databind.JsonNode;
import com.fasterxml.jackson.databind.ObjectMapper;
import java.util.*;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.util.StringUtils;
@Service @RequiredArgsConstructor public class AIService {
 private final GeminiClient client; private final ObjectMapper mapper;
 public ScreeningResult screen(Job job,String resume){try{return validate(mapper.readTree(client.generateContent(prompt(job,resume),schema()).path("candidates").path(0).path("content").path("parts").path(0).path("text").asText()));}catch(GeminiApiException e){throw e;}catch(Exception e){throw new GeminiApiException("AI returned an invalid screening result.");}}
 private ScreeningResult validate(JsonNode n){int score=n.path("score").asInt(-1);String explanation=text(n,"explanation");if(score<0||score>100||!StringUtils.hasText(explanation)||explanation.length()>2000)throw new GeminiApiException("AI returned an invalid screening result.");String email=text(n,"email");if(StringUtils.hasText(email)&&!email.matches("^[^\\s@]+@[^\\s@]+\\.[^\\s@]+$"))email=null;return new ScreeningResult(text(n,"candidateName"),email,score,skills(n.path("matchedSkills")),skills(n.path("missingSkills")),explanation.trim());}
 private String text(JsonNode n,String f){return n.path(f).isNull()?null:n.path(f).asText(null);} private List<String> skills(JsonNode n){if(!n.isArray())throw new GeminiApiException("AI returned an invalid screening result.");Map<String,String> u=new LinkedHashMap<>();n.forEach(x->{String s=x.asText("").trim();if(!s.isBlank())u.putIfAbsent(s.toLowerCase(),s);});return new ArrayList<>(u.values());}
 private String prompt(Job j,String r){return "Screen this resume only against the job. Do not invent facts or consider protected/irrelevant personal attributes. Fixed rubric: required skills 40, relevant experience 25, projects/domain 15, education/certifications 10, preferred tools 10. Name/email must be null when absent. Explain in 2-4 concise recruiter-facing sentences.\\nJOB TITLE: "+j.getTitle()+"\\nJOB DESCRIPTION: "+j.getDescription()+"\\nREQUIRED SKILLS: "+j.getRequiredSkills()+"\\nRESUME: "+r;}
 private Map<String,Object> schema(){return Map.of("type","OBJECT","properties",Map.of("candidateName",Map.of("type","STRING","nullable",true),"email",Map.of("type","STRING","nullable",true),"score",Map.of("type","INTEGER","minimum",0,"maximum",100),"matchedSkills",Map.of("type","ARRAY","items",Map.of("type","STRING")),"missingSkills",Map.of("type","ARRAY","items",Map.of("type","STRING")),"explanation",Map.of("type","STRING")),"required",List.of("candidateName","email","score","matchedSkills","missingSkills","explanation"));}
}
