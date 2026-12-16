package com.team.journal.internal;

import com.team.common.error.ConflictException;
import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.ValidationException;
import com.team.journal.api.EvidenceLinkResult;
import com.team.journal.api.EvidenceLinkView;
import com.team.journal.api.EvidenceNotRevealedException;
import com.team.journal.api.JournalLinkService;
import com.team.journal.api.JournalNoteView;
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
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Instant;
import java.util.List;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@WebMvcTest(JournalLinkController.class)
@AutoConfigureMockMvc(addFilters = false)
@Import(JournalExceptionHandler.class)
class JournalLinkControllerTest {

    private static final Instant NOW = Instant.parse("2026-12-01T10:00:00Z");

    @TestConfiguration
    static class Mocks {
        @Bean JournalLinkService journalLinkService() { return mock(JournalLinkService.class); }
        @Bean CurrentUserService currentUserService() { return mock(CurrentUserService.class); }
        @Bean SessionAccessService sessionAccessService() { return mock(SessionAccessService.class); }
    }

    @Autowired MockMvc mockMvc;
    @Autowired JournalLinkService linkService;
    @Autowired CurrentUserService currentUserService;
    @Autowired SessionAccessService sessionAccessService;

    @BeforeEach
    void setUp() {
        Mockito.reset(linkService, currentUserService, sessionAccessService);
        when(currentUserService.getCurrentUserId()).thenReturn(100L);
    }

    private static EvidenceLinkView linkView() {
        return new EvidenceLinkView(1L, 7L, "frankenstein", "mary-shelley", "συγγραφέας", 100L, NOW);
    }

    // ---- σημειώσεις ----

    @Test
    void postNote_returns201WithNote() throws Exception {
        when(linkService.addNote(7L, "letter-shelley", "ύποπτη υπογραφή", 100L))
                .thenReturn(new JournalNoteView(1L, 7L, "letter-shelley", 100L, "ύποπτη υπογραφή", NOW));

        mockMvc.perform(post("/api/sessions/7/journal/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"letter-shelley\",\"content\":\"ύποπτη υπογραφή\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.id").value(1))
                .andExpect(jsonPath("$.evidenceId").value("letter-shelley"))
                .andExpect(jsonPath("$.content").value("ύποπτη υπογραφή"))
                .andExpect(jsonPath("$.authorUserId").value(100));
    }

    @Test
    void postNote_withoutEvidence_isGeneralNote() throws Exception {
        when(linkService.addNote(7L, null, "γενική", 100L))
                .thenReturn(new JournalNoteView(2L, 7L, null, 100L, "γενική", NOW));

        mockMvc.perform(post("/api/sessions/7/journal/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"γενική\"}"))
                .andExpect(status().isCreated());
    }

    @Test
    void postNote_blankContent_returns400() throws Exception {
        mockMvc.perform(post("/api/sessions/7/journal/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"  \"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.code").value("VALIDATION_ERROR"));
        verify(linkService, never()).addNote(anyLong(), any(), anyString(), anyLong());
    }

    @Test
    void postNote_unrevealedEvidence_returns422() throws Exception {
        when(linkService.addNote(7L, "secret", "x", 100L))
                .thenThrow(new EvidenceNotRevealedException(7L, "secret"));

        mockMvc.perform(post("/api/sessions/7/journal/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"evidenceId\":\"secret\",\"content\":\"x\"}"))
                .andExpect(status().isUnprocessableContent())
                .andExpect(jsonPath("$.code").value("EVIDENCE_NOT_REVEALED"));
    }

    @Test
    void getNotes_returnsList() throws Exception {
        when(linkService.listNotes(7L)).thenReturn(
                List.of(new JournalNoteView(1L, 7L, null, 100L, "γενική", NOW)));

        mockMvc.perform(get("/api/sessions/7/journal/notes"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].content").value("γενική"));
    }

    // ---- συνδέσεις ----

    @Test
    void postLink_returns201WithLinkAndUnlockedStages() throws Exception {
        when(linkService.addLink(7L, "mary-shelley", "frankenstein", "συγγραφέας", 100L))
                .thenReturn(new EvidenceLinkResult(linkView(), List.of("stage-final")));

        mockMvc.perform(post("/api/sessions/7/journal/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"mary-shelley\",\"secondEvidenceId\":\"frankenstein\","
                                + "\"label\":\"συγγραφέας\"}"))
                .andExpect(status().isCreated())
                .andExpect(jsonPath("$.link.firstEvidenceId").value("frankenstein"))
                .andExpect(jsonPath("$.link.secondEvidenceId").value("mary-shelley"))
                .andExpect(jsonPath("$.newlyUnlockedStageIds[0]").value("stage-final"));
    }

    @Test
    void postLink_missingSecondEvidence_returns400() throws Exception {
        mockMvc.perform(post("/api/sessions/7/journal/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"a\"}"))
                .andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.fieldErrors.secondEvidenceId").exists());
    }

    @Test
    void postLink_toItself_returns400() throws Exception {
        when(linkService.addLink(7L, "a", "a", null, 100L))
                .thenThrow(new ValidationException("self link"));

        mockMvc.perform(post("/api/sessions/7/journal/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"a\",\"secondEvidenceId\":\"a\"}"))
                .andExpect(status().isBadRequest());
    }

    @Test
    void postLink_duplicate_returns409WithCode() throws Exception {
        when(linkService.addLink(7L, "a", "b", null, 100L))
                .thenThrow(new ConflictException(ErrorCode.EVIDENCE_ALREADY_LINKED, "duplicate"));

        mockMvc.perform(post("/api/sessions/7/journal/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"a\",\"secondEvidenceId\":\"b\"}"))
                .andExpect(status().isConflict())
                .andExpect(jsonPath("$.code").value("EVIDENCE_ALREADY_LINKED"));
    }

    @Test
    void getLinks_returnsList() throws Exception {
        when(linkService.listLinks(7L)).thenReturn(List.of(linkView()));

        mockMvc.perform(get("/api/sessions/7/journal/links"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.length()").value(1))
                .andExpect(jsonPath("$[0].label").value("συγγραφέας"));
    }

    // ---- πρόσβαση ----

    @Test
    void nonMember_getsForbidden_andServiceIsNeverCalled() throws Exception {
        doThrow(new ForbiddenException(ErrorCode.NOT_A_MEMBER, "not a member"))
                .when(sessionAccessService).requireMemberAccess(7L);

        mockMvc.perform(get("/api/sessions/7/journal/links")).andExpect(status().isForbidden());
        mockMvc.perform(get("/api/sessions/7/journal/notes")).andExpect(status().isForbidden());
        mockMvc.perform(post("/api/sessions/7/journal/links")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"firstEvidenceId\":\"a\",\"secondEvidenceId\":\"b\"}"))
                .andExpect(status().isForbidden());
        mockMvc.perform(post("/api/sessions/7/journal/notes")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"content\":\"x\"}"))
                .andExpect(status().isForbidden());

        verify(linkService, never()).addLink(anyLong(), anyString(), anyString(), isNull(), anyLong());
        verify(linkService, never()).listLinks(anyLong());
        verify(linkService, never()).listNotes(anyLong());
    }
}
