package com.team.journal.internal;

import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalEntryView;
import com.team.journal.api.JournalService;
import com.team.mission.session.SessionAccessService;
import com.team.user.CurrentUserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.Mockito;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.web.server.ResponseStatusException;
import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JournalController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(JournalExceptionHandler.class)
class JournalControllerTest {

    @TestConfiguration
    static class Mocks {
        @Bean JournalService journalService() { return mock(JournalService.class); }
        @Bean
        CurrentUserService currentUserService() { return mock(CurrentUserService.class); }
        @Bean
        SessionAccessService sessionAccessService() { return mock(SessionAccessService.class); }
    }

    @Autowired MockMvc mockMvc;
    @Autowired JournalService journalService;
    @Autowired CurrentUserService currentUserService;
    @Autowired SessionAccessService sessionAccessService;

    @BeforeEach
    void setUp() {
        Mockito.reset(journalService, currentUserService, sessionAccessService);
        when(currentUserService.getCurrentUserId()).thenReturn(100L);
    }

    // ---- E4-S1 ----

    @Test
    void post_revealedEvidence_returns201WithEntry() throws Exception {
        when(journalService.addEntry(7L, "letter-shelley", 100L)).thenReturn(
                new JournalEntryView(1L, 7L, "letter-shelley", 100L,
                        Instant.parse("2026-12-01T10:00:00Z")));

        mockMvc.perform(post("/api/sessions/7/journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"letter-shelley\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.evidenceId").value("letter-shelley"));
    }
    @Test
    void post_unrevealedEvidence_returns422() throws Exception {
        when(journalService.addEntry(7L, "secret-diary", 100L))
                .thenThrow(new EvidenceNotRevealedException(7L, "secret-diary"));

        mockMvc.perform(post("/api/sessions/7/journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"secret-diary\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_REVEALED"));
    }

    @Test
    void post_checksMemberAccessBeforeAdding() throws Exception {
        mockMvc.perform(post("/api/sessions/7/journal")
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"evidenceId\":\"letter-shelley\"}"));

        verify(sessionAccessService).requireMemberAccess(7L);
    }

    @Test
    void post_duplicateEvidence_returns409() throws Exception {
        when(journalService.addEntry(7L, "letter-shelley", 100L))
                .thenThrow(new ConflictException(ErrorCode.EVIDENCE_ALREADY_IN_JOURNAL, "duplicate"));

        mockMvc.perform(post("/api/sessions/7/journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"letter-shelley\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVIDENCE_ALREADY_IN_JOURNAL"));
    }

    @Test
    void post_blankEvidenceId_returns400() throws Exception {
        mockMvc.perform(post("/api/sessions/7/journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"  \"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void post_nonMember_returns403AndDoesNotAdd() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(sessionAccessService).requireMemberAccess(8L);

        mockMvc.perform(post("/api/sessions/8/journal")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"letter-shelley\"}"))
                .andExpect(status().isForbidden());

        verify(journalService, never()).addEntry(anyLong(), anyString(), anyLong());
    }

    // ---- E4-S2 ----

    @Test
    void get_member_returnsAllEntriesInServiceOrder() throws Exception {
        when(journalService.listEntries(7L)).thenReturn(List.of(
                new JournalEntryView(1L, 7L, "letter-shelley", 100L, Instant.parse("2026-12-01T10:00:00Z")),
                new JournalEntryView(2L, 7L, "book-frankenstein", 101L, Instant.parse("2026-12-01T10:05:00Z"))));

        mockMvc.perform(get("/api/sessions/7/journal"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(2))
                .andExpect(jsonPath("$[0].evidenceId").value("letter-shelley"))
                .andExpect(jsonPath("$[1].evidenceId").value("book-frankenstein"))
                .andExpect(jsonPath("$[1].addedByUserId").value(101));
    }

    @Test
    void get_nonMember_returns403AndDoesNotReadJournal() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.FORBIDDEN))
                .when(sessionAccessService).requireMemberAccess(8L);

        mockMvc.perform(get("/api/sessions/8/journal"))
                .andExpect(status().isForbidden());

        verify(journalService, never()).listEntries(anyLong());
    }

    @Test
    void get_unknownSession_returns404() throws Exception {
        doThrow(new ResponseStatusException(HttpStatus.NOT_FOUND))
                .when(sessionAccessService).requireMemberAccess(Long.valueOf(99L));

        mockMvc.perform(get("/api/sessions/99/journal"))
                .andExpect(status().isNotFound());
    }
}