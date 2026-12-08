package com.team.journal;

import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.user.CurrentUserService; // TODO: προσαρμογή στο πραγματικό package του Squad 1
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JournalController.class)
class JournalControllerTest {

    private static final long SESSION_ID = 1L;
    private static final long USER_ID = 42L;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private JournalService journalService;

    @MockBean
    private CurrentUserService currentUserService;

    @BeforeEach
    void setUp() {
        // TODO: προσαρμογή των ονομάτων μεθόδων στο πραγματικό CurrentUserService
        when(currentUserService.currentUserId()).thenReturn(USER_ID);
        when(currentUserService.isMemberOf(SESSION_ID)).thenReturn(true);
    }

    // ---------- E4-S1: POST /api/sessions/{id}/journal ----------

    @Test
    @WithMockUser
    void addsRevealedEvidenceUsingAuthenticatedUser() throws Exception {
        Instant createdAt = Instant.parse("2026-12-01T10:00:00Z");
        when(journalService.addEntry(SESSION_ID, "ev-101", USER_ID))
                .thenReturn(new JournalEntryView(7L, SESSION_ID, "ev-101", USER_ID, createdAt));

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "evidenceId": "ev-101",
                                  "addedByUserId": 999
                                }
                                """))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.sessionId").value(1))
                .andExpect(jsonPath("$.evidenceId").value("ev-101"))
                .andExpect(jsonPath("$.addedByUserId").value(42))
                .andExpect(jsonPath("$.createdAt").exists());

        // Ο χρήστης προέρχεται από το CurrentUserService, όχι από το body (999 αγνοείται).
        verify(journalService).addEntry(eq(SESSION_ID), eq("ev-101"), eq(USER_ID));
    }

    @Test
    @WithMockUser
    void rejectsNotRevealedEvidenceWith403() throws Exception {
        when(journalService.addEntry(SESSION_ID, "ev-locked", USER_ID))
                .thenThrow(new ForbiddenEvidenceException("Evidence is not revealed"));

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "evidenceId": "ev-locked"
                                }
                                """))
                .andExpect(status().isForbidden());

        // Ο έλεγχος «αποκαλύφθηκε;» γίνεται μέσα στο service, άρα το service καλείται ακριβώς μία φορά.
        verify(journalService, times(1)).addEntry(eq(SESSION_ID), eq("ev-locked"), eq(USER_ID));
    }

    // ---------- E4-S2: GET /api/sessions/{id}/journal ----------

    @Test
    @WithMockUser
    void listsEntriesForTeamMemberInServiceOrder() throws Exception {
        when(journalService.listEntries(SESSION_ID)).thenReturn(List.of(
                new JournalEntryView(1L, SESSION_ID, "ev-101", USER_ID, Instant.parse("2026-12-01T10:00:00Z")),
                new JournalEntryView(2L, SESSION_ID, "ev-102", 43L, Instant.parse("2026-12-01T10:05:00Z"))));

        mockMvc.perform(get("/api/sessions/{id}/journal", SESSION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[0].evidenceId").value("ev-101"))
                .andExpect(jsonPath("$[1].id").value(2))
                .andExpect(jsonPath("$[1].addedByUserId").value(43));
    }

    @Test
    @WithMockUser
    void rejectsNonMemberWith403() throws Exception {
        when(currentUserService.isMemberOf(SESSION_ID)).thenReturn(false);

        mockMvc.perform(get("/api/sessions/{id}/journal", SESSION_ID))
                .andExpect(status().isForbidden());

        verifyNoInteractions(journalService);
    }
}
