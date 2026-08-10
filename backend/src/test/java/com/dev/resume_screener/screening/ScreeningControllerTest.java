package com.dev.resume_screener.screening;

import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import com.dev.resume_screener.ResumeScreenerApplication;
import java.util.List;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.test.context.ActiveProfiles;
import org.springframework.test.web.servlet.MockMvc;

@SpringBootTest(classes = ResumeScreenerApplication.class)
@AutoConfigureMockMvc
@ActiveProfiles("test")
class ScreeningControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private ScreeningService screeningService;

    @Test
    void screenEndpointShouldRequireAuthentication() throws Exception {
        mockMvc.perform(post("/api/jobs/10/screen"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void candidatesEndpointShouldRequireAuthentication() throws Exception {
        mockMvc.perform(get("/api/jobs/10/candidates"))
                .andExpect(status().is3xxRedirection());
    }

    @Test
    void screenEndpointShouldReturnBatchResponse() throws Exception {
        when(screeningService.screen(10L)).thenReturn(new ScreeningBatchResponse(
                10L,
                1,
                1,
                1,
                0,
                0,
                false,
                List.of(new ScreeningItemResponse(7L, 5L, "candidate.pdf", ScreeningItemStatus.SCREENED, 91, "Avery", "Candidate screened successfully."))));

        mockMvc.perform(post("/api/jobs/10/screen").with(user("recruiter@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.screenedCount").value(1))
                .andExpect(jsonPath("$.results[0].status").value("SCREENED"));

        verify(screeningService).screen(10L);
    }

    @Test
    void candidatesEndpointShouldReturnCandidateResponses() throws Exception {
        when(screeningService.getCandidates(10L)).thenReturn(List.of(new CandidateResponse(
                7L,
                5L,
                "candidate.pdf",
                "Avery",
                "avery@example.com",
                91,
                List.of("Java"),
                List.of("AWS"),
                "Strong fit.",
                java.time.LocalDateTime.of(2026, 7, 26, 10, 0),
                "SCREENED")));

        mockMvc.perform(get("/api/jobs/10/candidates").with(user("recruiter@example.com")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$[0].candidateName").value("Avery"))
                .andExpect(jsonPath("$[0].matchedSkills[0]").value("Java"));

        verify(screeningService).getCandidates(10L);
    }
}