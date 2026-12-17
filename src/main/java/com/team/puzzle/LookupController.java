package com.team.puzzle;

import com.team.common.error.ValidationException;
import com.team.external.ExternalQuery;
import com.team.external.ExternalQueryType;
import com.team.external.ExternalResult;
import com.team.external.ExternalSourceException;
import com.team.external.ExternalSourceRegistry;
import com.team.mission.session.SessionAccessService;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

/**
 * E6-S2 T2: αναζήτηση του παίκτη σε εξωτερική πηγή (Wikidata, Open Library) για να λύσει
 * έναν γρίφο external-lookup. Μόνο τα μέλη της ομάδας της session έχουν πρόσβαση.
 * Η απάντηση του γρίφου δεν ελέγχεται εδώ· υποβάλλεται στο {@code /api/sessions/{id}/answers}.
 */
@RestController
@RequestMapping("/api/sessions/{id}/lookup")
class LookupController {

    static final int MAX_TERM_LENGTH = 200;

    private final SessionAccessService sessionAccessService;
    private final ExternalSourceRegistry sources;

    LookupController(SessionAccessService sessionAccessService, ExternalSourceRegistry sources) {
        this.sessionAccessService = sessionAccessService;
        this.sources = sources;
    }

    @GetMapping
    LookupResponse lookup(@PathVariable("id") long sessionId,
                          @RequestParam(value = "source", required = false) String source,
                          @RequestParam(value = "type", required = false) ExternalQueryType type,
                          @RequestParam(value = "term", required = false) String term) {
        // Πρώτα η πρόσβαση (404 / 403), μετά οι παράμετροι, όπως στα υπόλοιπα endpoints των sessions.
        sessionAccessService.requireMemberAccess(sessionId);
        if (source == null || source.isBlank()) {
            throw new ValidationException("Parameter 'source' is required");
        }
        if (type == null) {
            throw new ValidationException("Parameter 'type' is required");
        }
        String cleanTerm = term == null ? "" : term.strip();
        if (cleanTerm.isEmpty()) {
            throw new ValidationException("Parameter 'term' must not be blank");
        }
        if (cleanTerm.length() > MAX_TERM_LENGTH) {
            throw new ValidationException("Parameter 'term' must be at most " + MAX_TERM_LENGTH + " characters");
        }
        ExternalResult result;
        try {
            result = sources.get(source).lookup(new ExternalQuery(type, cleanTerm));
        } catch (ExternalSourceException e) {
            if (e.kind() == ExternalSourceException.Kind.UNKNOWN_SOURCE) {
                // Η πηγή την επιλέγει ο παίκτης, άρα είναι σφάλμα του αιτήματος και όχι του server.
                throw new ValidationException("Parameter 'source' is not a supported source");
            }
            throw e; // τα υπόλοιπα τα χειρίζεται το GlobalExceptionHandler (502 / 503)
        }
        return LookupResponse.from(result);
    }
}
