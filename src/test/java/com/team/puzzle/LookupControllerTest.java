
package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.ValidationException;
import com.team.external.ExternalEntity;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.ExternalSourceException;
import com.team.external.ExternalSourceRegistry;
import com.team.external.MockExternalSource;
import com.team.mission.session.MissionSession;
import com.team.mission.session.SessionAccessService;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.Test;

class LookupControllerTest {

    private static final long SESSION_ID = 5L;
    private static final ExternalQuery QUERY = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");
    private static final ExternalEntity PERSON = new ExternalEntity("Q47152", "Mary Shelley", "English writer",
            Map.of("spouse", List.of("Percy Bysshe Shelley")));

    private final FakeSessionAccess access = new FakeSessionAccess();
    private final MockExternalSource wikidata = new MockExternalSource("wikidata")
            .respondWith(QUERY, List.of(PERSON));
    private final LookupController controller =
            new LookupController(access, new ExternalSourceRegistry(List.of(wikidata)));

    @Test
    void memberGetsTheMappedResults() {
        LookupResponse response = controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "Mary Shelley");

        assertEquals("wikidata", response.source());
        assertEquals("PERSON", response.type());
        assertEquals("Mary Shelley", response.term());
        assertEquals(1, response.results().size());
        LookupResponse.Item item = response.results().get(0);
        assertEquals("Q47152", item.id());
        assertEquals("Mary Shelley", item.label());
        assertEquals("English writer", item.description());
        assertEquals(List.of("Percy Bysshe Shelley"), item.properties().get("spouse"));
        assertEquals(List.of(SESSION_ID), access.checkedSessions);
        assertEquals(List.of(QUERY), wikidata.calls());
    }

    @Test
  
    void termIsStrippedBeforeTheLookup() {
        controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "  Mary Shelley \n");

        assertEquals(List.of(QUERY), wikidata.calls());
    }

    @Test
  
    void sourceNameIgnoresCase() {
        LookupResponse response = controller.lookup(SESSION_ID, "WikiData", ExternalQueryType.PERSON, "Mary Shelley");

        assertEquals(1, response.results().size());
    }

    @Test
  
    void noMatchGivesAnEmptyList() {
        LookupResponse response = controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "Nobody");

        assertTrue(response.results().isEmpty());
    }

    @Test
  
    void blankTermIsRejectedWithoutCallingTheSource() {
        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "   "));
        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, null));
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
  
    void termLongerThanTheLimitIsRejected() {
        String tooLong = "a".repeat(LookupController.MAX_TERM_LENGTH + 1);

        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, tooLong));
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void termAtTheLimitIsAccepted() {
        String atLimit = "a".repeat(LookupController.MAX_TERM_LENGTH);

        LookupResponse response = controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, atLimit);

        assertTrue(response.results().isEmpty());
        assertEquals(1, wikidata.calls().size());
    }

    @Test
  
    void unknownSourceIsReportedAsUnknownSource() {
        ExternalSourceException error = assertThrows(ExternalSourceException.class,
                () -> controller.lookup(SESSION_ID, "nowhere", ExternalQueryType.PERSON, "Mary Shelley"));

        assertEquals(ExternalSourceException.Kind.UNKNOWN_SOURCE, error.kind());
    }

    @Test
  
    void nonMemberIsRejectedBeforeAnyLookup() {
        access.failure = new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team");

        assertThrows(ForbiddenException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "Mary Shelley"));
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
  
    void sourceFailureIsPassedOn() {
        wikidata.failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "slow"));

        ExternalSourceException error = assertThrows(ExternalSourceException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", ExternalQueryType.PERSON, "Mary Shelley"));

        assertEquals(ExternalSourceException.Kind.TIMEOUT, error.kind());
    }
        @Test
    void missingSourceIsRejectedWithoutCallingTheSource() {
        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, null, ExternalQueryType.PERSON, "Mary Shelley"));
        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, "  ", ExternalQueryType.PERSON, "Mary Shelley"));
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void missingTypeIsRejectedWithoutCallingTheSource() {
        assertThrows(ValidationException.class,
                () -> controller.lookup(SESSION_ID, "wikidata", null, "Mary Shelley"));
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void accessIsCheckedBeforeTheParameters() {
        access.failure = new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team");

        assertThrows(ForbiddenException.class, () -> controller.lookup(SESSION_ID, null, null, null));
    }

    /** Ψεύτικος έλεγχος πρόσβασης: καταγράφει τις session και προαιρετικά πετάει σφάλμα. */
    
    private static final class FakeSessionAccess extends SessionAccessService {

        private final List<Long> checkedSessions = new ArrayList<>();
        private RuntimeException failure;

        FakeSessionAccess() {
            super(null, null, null);
        }

        @Override
        public MissionSession requireMemberAccess(Long sessionId) {
            checkedSessions.add(sessionId);
            if (failure != null) {
                throw failure;
            }
            return null;
          
        }
    }
  
}
