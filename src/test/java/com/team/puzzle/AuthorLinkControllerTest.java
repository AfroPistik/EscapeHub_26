package com.team.puzzle;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertThrows;
import static org.junit.jupiter.api.Assertions.assertTrue;

import com.team.common.error.ErrorCode;
import com.team.common.error.ForbiddenException;
import com.team.common.error.NotFoundException;
import com.team.common.error.ValidationException;
import com.team.external.CrossSourceLinkService;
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

class AuthorLinkControllerTest {

    private static final long SESSION_ID = 5L;
    private static final ExternalQuery BOOK_QUERY = new ExternalQuery(ExternalQueryType.BOOK, "Frankenstein");
    private static final ExternalQuery PERSON_QUERY = new ExternalQuery(ExternalQueryType.PERSON, "Mary Shelley");
    private static final ExternalEntity BOOK = new ExternalEntity("OL450063W", "Frankenstein", "",
            Map.of("author", List.of("Mary Shelley"), "firstPublishYear", List.of("1818")));
    private static final ExternalEntity PERSON = new ExternalEntity("Q47152", "Mary Shelley", "English writer",
            Map.of("parent", List.of("William Godwin", "Mary Wollstonecraft"),
                    "spouse", List.of("Percy Bysshe Shelley")));

    private final FakeSessionAccess access = new FakeSessionAccess();
    private final MockExternalSource openLibrary = new MockExternalSource("openlibrary")
            .respondWith(BOOK_QUERY, List.of(BOOK));
    private final MockExternalSource wikidata = new MockExternalSource("wikidata")
            .respondWith(PERSON_QUERY, List.of(PERSON));
    private final AuthorLinkController controller = new AuthorLinkController(access,
            new CrossSourceLinkService(new ExternalSourceRegistry(List.of(openLibrary, wikidata))));

    @Test
    void memberGetsTheAuthorOfTheBookAndThePersonFromTheSecondSource() {
        AuthorLinkResponse response = controller.authorOfBook(SESSION_ID, "Frankenstein");

        assertEquals("OL450063W", response.bookId());
        assertEquals("Frankenstein", response.bookTitle());
        assertEquals("Mary Shelley", response.authorName());
        assertEquals("Q47152", response.personId());
        assertEquals(List.of("William Godwin", "Mary Wollstonecraft"), response.parents());
        assertEquals(List.of("Percy Bysshe Shelley"), response.spouses());
        assertEquals(List.of(SESSION_ID), access.checkedSessions);
        // Η απόδειξη της διαδρομής: ο συγγραφέας της πρώτης πηγής έγινε ερώτημα στη δεύτερη.
        assertEquals(List.of(BOOK_QUERY), openLibrary.calls());
        assertEquals(List.of(PERSON_QUERY), wikidata.calls());
    }

    @Test
    void titleIsStrippedBeforeTheLookup() {
        controller.authorOfBook(SESSION_ID, "  Frankenstein \n");

        assertEquals(List.of(BOOK_QUERY), openLibrary.calls());
    }

    @Test
    void blankTitleIsRejectedWithoutCallingAnySource() {
        assertThrows(ValidationException.class, () -> controller.authorOfBook(SESSION_ID, "  "));
        assertThrows(ValidationException.class, () -> controller.authorOfBook(SESSION_ID, null));
        assertTrue(openLibrary.calls().isEmpty());
        assertTrue(wikidata.calls().isEmpty());
    }

    @Test
    void tooLongTitleIsRejected() {
        String tooLong = "a".repeat(LookupController.MAX_TERM_LENGTH + 1);

        assertThrows(ValidationException.class, () -> controller.authorOfBook(SESSION_ID, tooLong));
        assertTrue(openLibrary.calls().isEmpty());
    }

    @Test
    void unknownBookIsNotFound() {
        assertThrows(NotFoundException.class, () -> controller.authorOfBook(SESSION_ID, "Nothing"));
    }

    @Test
    void nonMemberIsRejectedBeforeAnyLookup() {
        access.failure = new ForbiddenException(ErrorCode.NOT_A_MEMBER, "User is not a member of this team");

        assertThrows(ForbiddenException.class, () -> controller.authorOfBook(SESSION_ID, "Frankenstein"));
        assertTrue(openLibrary.calls().isEmpty());
    }

    @Test
    void sourceFailureIsPassedOn() {
        wikidata.failWith(new ExternalSourceException(ExternalSourceException.Kind.TIMEOUT, "slow"));

        ExternalSourceException error = assertThrows(ExternalSourceException.class,
                () -> controller.authorOfBook(SESSION_ID, "Frankenstein"));

        assertEquals(ExternalSourceException.Kind.TIMEOUT, error.kind());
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