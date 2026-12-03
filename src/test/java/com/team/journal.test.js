package com.team.journal;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JournalController.class)
class JournalControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JournalService journalService;

    @Test
    @WithMockUser(username = "player-1")
    void addsUnlockedEvidenceUsingAuthenticatedUser() throws Exception {
        when(journalService.addEntry("sess-1", "ev-101", "player-1"))
                .thenReturn(new JournalEntryResponse("sess-1", "ev-101", "player-1"));

        mockMvc.perform(post("/api/sessions/sess-1/journal")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "evidenceId": "ev-101",
                                  "playerId": "spoofed-player"
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.sessionId").value("sess-1"))
                .andExpect(jsonPath("$.evidenceId").value("ev-101"))
                .andExpect(jsonPath("$.addedBy").value("player-1"));

        verify(journalService).addEntry(eq("sess-1"), eq("ev-101"), eq("player-1"));
    }

    @Test
    @WithMockUser(username = "player-1")
    void rejectsLockedEvidenceWith403() throws Exception {
        when(journalService.addEntry("sess-1", "ev-locked", "player-1"))
                .thenThrow(new ForbiddenEvidenceException("Evidence is locked"));

        mockMvc.perform(post("/api/sessions/sess-1/journal")
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "evidenceId": "ev-locked"
                                }
                                """))
                .andExpect(status().isForbidden());

        verifyNoInteractions(journalService); // ή verify(journalService) ανάλογα με το πού γίνεται ο έλεγχος
    }
}
