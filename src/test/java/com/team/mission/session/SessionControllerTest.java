package com.team.mission.session;

import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.mission.api.Applied;
import com.team.mission.api.CombineEvidence;
import com.team.mission.api.InspectItem;
import com.team.mission.api.MissionState;
import com.team.mission.api.Rejected;
import com.team.mission.api.RejectionReason;
import com.team.mission.api.SubmitAnswer;
import com.team.mission.model.Status;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.http.ResponseEntity;

import java.util.List;
import java.util.Set;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertSame;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

@ExtendWith(MockitoExtension.class)
class SessionControllerTest {

    private static final long SESSION_ID = 5L;

    @Mock
    private SessionAccessService sessionAccessService;

    @Mock
    private MissionSessionQueryService queryService;

    @Mock
    private MissionProgressService progressService;

    @InjectMocks
    private SessionController controller;

    private static SessionDetailsResponse details() {
        return new SessionDetailsResponse(SESSION_ID, 1L, "villa-diodati", MissionSessionStatus.ACTIVE,
                null, null, null, null, List.of(), List.of(), List.of("p-letter"));
    }

    private static Applied applied() {
        return new Applied(new MissionState(Set.of(), Set.of(), Set.of("p-letter"), Status.ACTIVE));
    }

    @Test
    void answer_whenApplied_returns200WithTheNewState() {
        SubmitAnswer action = new SubmitAnswer("p-letter", "1816");
        SessionDetailsResponse details = details();
        when(progressService.applyAction(SESSION_ID, action)).thenReturn(applied());
        when(queryService.getDetails(SESSION_ID)).thenReturn(details);

        ResponseEntity<?> response = controller.answer(SESSION_ID, new AnswerRequest("p-letter", "1816"));

        assertEquals(200, response.getStatusCode().value());
        assertSame(details, response.getBody());
        verify(sessionAccessService).requireMemberAccess(SESSION_ID);
    }

    @Test
    void answer_whenStageLocked_returns403WithTheEngineCode_andDoesNotReadState() {
        SubmitAnswer action = new SubmitAnswer("p-final", "x");
        when(progressService.applyAction(SESSION_ID, action))
                .thenReturn(new Rejected(RejectionReason.STAGE_LOCKED, "Stage is locked"));

        ResponseEntity<?> response = controller.answer(SESSION_ID, new AnswerRequest("p-final", "x"));

        assertEquals(403, response.getStatusCode().value());
        ActionRejectedResponse body = (ActionRejectedResponse) response.getBody();
        assertEquals(RejectionReason.STAGE_LOCKED, body.code());
        assertEquals("Stage is locked", body.message());
        verify(queryService, never()).getDetails(anyLong());
    }

    @Test
    void inspect_sendsInspectItemToTheEngine() {
        InspectItem action = new InspectItem("item-desk");
        when(progressService.applyAction(SESSION_ID, action)).thenReturn(applied());
        when(queryService.getDetails(SESSION_ID)).thenReturn(details());

        ResponseEntity<?> response = controller.inspect(SESSION_ID, new InspectRequest("item-desk"));

        assertEquals(200, response.getStatusCode().value());
    }

    @Test
    void combine_whenAlreadyRevealed_returns409() {
        CombineEvidence action = new CombineEvidence(Set.of("ev-a", "ev-b"));
        when(progressService.applyAction(SESSION_ID, action))
                .thenReturn(new Rejected(RejectionReason.ALREADY_REVEALED, "Already revealed"));

        ResponseEntity<?> response = controller.combine(SESSION_ID, new CombineRequest(Set.of("ev-a", "ev-b")));

        assertEquals(409, response.getStatusCode().value());
    }

    @Test
    void action_byNonMember_isRejectedBeforeReachingTheEngine() {
        when(sessionAccessService.requireMemberAccess(SESSION_ID))
                .thenThrow(new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team"));

        assertThrows(ForbiddenException.class,
                () -> controller.answer(SESSION_ID, new AnswerRequest("p-letter", "1816")));

        verify(progressService, never()).applyAction(anyLong(), any());
    }
}