package com.team.puzzle;

import com.team.common.error.ErrorCode;
import com.team.common.error.NotFoundException;
import com.team.common.error.ValidationException;
import com.team.external.AuthorLink;
import com.team.external.CrossSourceLinkService;
import com.team.mission.session.SessionAccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * E5-S7: διαδρομή «βιβλίο»: τίτλος → Open Library (συγγραφέας) → Wikidata (πρόσωπο και σχέσεις).
 * Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση. Τα σφάλματα των πηγών (502/503) τα
 * αντιστοιχίζει το GlobalExceptionHandler.
 */
@RestController
@RequestMapping("/api/sessions/{id}/lookup/author")
class AuthorLinkController {

    private final SessionAccessService sessionAccessService;
    private final CrossSourceLinkService links;

    AuthorLinkController(SessionAccessService sessionAccessService, CrossSourceLinkService links) {
        this.sessionAccessService = sessionAccessService;
        this.links = links;
    }

    @GetMapping
    AuthorLinkResponse authorOfBook(@PathVariable("id") long sessionId,
                                    @RequestParam(value = "title", required = false) String title) {
        // Πρώτα η πρόσβαση (404 / 403), μετά οι παράμετροι, όπως στο LookupController.
        sessionAccessService.requireMemberAccess(sessionId);
        String cleanTitle = title == null ? "" : title.strip();
        if (cleanTitle.isEmpty()) {
            throw new ValidationException("Parameter 'title' must not be blank");
        }
        if (cleanTitle.length() > LookupController.MAX_TERM_LENGTH) {
            throw new ValidationException(
                    "Parameter 'title' must be at most " + LookupController.MAX_TERM_LENGTH + " characters");
        }
        AuthorLink link = links.findAuthorOfBook(cleanTitle).orElseThrow(
                () -> new NotFoundException(ErrorCode.NOT_FOUND, "No author found for this book"));
        return AuthorLinkResponse.from(link);
    }
}