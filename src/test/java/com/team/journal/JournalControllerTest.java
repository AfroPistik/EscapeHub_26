package com.team.journal;

import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.session.SessionAccessService; // TODO: πραγματικό package (PR #201, Squad 1)
import com.team.user.CurrentUserService; // TODO: πραγματικό package του Squad 1
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.never;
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

    @MockitoBean
    private JournalService journalService;

    @MockitoBean
    private CurrentUserService currentUserService;

    @MockitoBean
    private SessionAccessService sessionAccessService;

    @BeforeEach
    void setUp() {
        when(currentUserService.getCurrentUserId()).thenReturn(USER_ID);
        // Ο έλεγχος πρόσβασης περνά από προεπιλογή (το mock δεν πετάει εξαίρεση).
    }

    private void denyMemberAccess() {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN, "NOT_A_MEMBER"))
                .when(sessionAccessService).requireMemberAccess(SESSION_ID);
    }

    // ---------- E4-S1 ----------

    @Test
    @WithMockUser
    void addsRevealedEvidenceUsingAuthenticatedUser() throws Exception {
        when(journalService.addEntry(SESSION_ID, "ev-101", USER_ID))
                .thenReturn(new JournalEntryView(7L, SESSION_ID, "ev-101", USER_ID,
                        Instant.parse("2026-12-01T10:00:00Z")));

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"evidenceId\": \"ev-101\", \"addedByUserId\": 999 }"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(7))
                .andExpect(jsonPath("$.sessionId").value(1))
                .andExpect(jsonPath("$.evidenceId").value("ev-101"))
                .andExpect(jsonPath("$.addedByUserId").value(42))
                .andExpect(jsonPath("$.createdAt").exists());

        // Το 999 του body αγνοείται· χρησιμοποιείται ο χρήστης του CurrentUserService.
        verify(journalService).addEntry(eq(SESSION_ID), eq("ev-101"), eq(USER_ID));
    }

    @Test
    @WithMockUser
    void rejectsNotRevealedEvidenceWith403() throws Exception {
        when(journalService.addEntry(SESSION_ID, "ev-locked", USER_ID))
                .thenThrow(new ForbiddenEvidenceException("not revealed"));

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"evidenceId\": \"ev-locked\" }"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser
    void rejectsDuplicateEvidenceWith409() throws Exception {
        when(journalService.addEntry(SESSION_ID, "ev-101", USER_ID))
                .thenThrow(new DuplicateJournalEntryException("duplicate"));

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"evidenceId\": \"ev-101\" }"))
                .andExpect(status().isConflict());
    }

    @Test
    @WithMockUser
    void rejectsBlankEvidenceIdWith400() throws Exception {
        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"evidenceId\": \"  \" }"))
                .andExpect(status().isBadRequest());

        verifyNoInteractions(journalService);
    }

    @Test
    @WithMockUser
    void nonMemberCannotAddWith403() throws Exception {
        denyMemberAccess();

        mockMvc.perform(post("/api/sessions/{id}/journal", SESSION_ID)
                        .with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{ \"evidenceId\": \"ev-101\" }"))
                .andExpect(status().isForbidden());

        verify(journalService, never()).addEntry(anyLong(), anyString(), anyLong());
    }

    // ---------- E4-S2 ----------

    @Test
    @WithMockUser
    void listsEntriesForTeamMemberInServiceOrder() throws Exception {
        when(journalService.listEntries(SESSION_ID)).thenReturn(List.of(
                new JournalEntryView(1L, SESSION_ID, "ev-101", USER_ID,
                        Instant.parse("2026-12-01T10:00:00Z")),
                new JournalEntryView(2L, SESSION_ID, "ev-102", 43L,
                        Instant.parse("2026-12-01T10:05:00Z"))));

        mockMvc.perform(get("/api/sessions/{id}/journal", SESSION_ID))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].id").value(1))
                .andExpect(jsonPath("$[1].id").value(2))
                .andExpect(jsonPath("$[1].addedByUserId").value(43));
    }

    @Test
    @WithMockUser
    void rejectsNonMemberWith403() throws Exception {
        denyMemberAccess();

        mockMvc.perform(get("/api/sessions/{id}/journal", SESSION_ID))
                .andExpect(status().isForbidden());

        verifyNoInteractions(journalService);
    }

    @Test
    @WithMockUser
    void returns404WhenSessionDoesNotExist() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND, "SESSION_NOT_FOUND"))
                .when(sessionAccessService).requireMemberAccess(SESSION_ID);

        mockMvc.perform(get("/api/sessions/{id}/journal", SESSION_ID))
                .andExpect(status().isNotFound());

        verifyNoInteractions(journalService);
    }
}